"""Add only disposable QA witnesses to the previous release's complete Snap fixture and candidate copy."""
from pathlib import Path
import shutil
import sys

def once(file,anchor,new):
    text=file.read_text()
    if text.count(anchor)!=1: raise ValueError("historical fixture anchor mismatch: "+str(file)+" "+anchor[:60])
    file.write_text(text.replace(anchor,new))

def prepare(seed,upgrade,qa):
    seed,upgrade,qa=[p.resolve(strict=True) for p in (seed,upgrade,qa)]
    scratch=upgrade.parent
    world=seed/'snap-wave-world'
    if upgrade.name!='upgrade' or seed.parent.parent!=scratch or seed.name!='project' or seed.parent.name!='snap-wave-historical' or not scratch.name.startswith('snap-direct-054-055-') or (world/'disposable.guard').read_text()!='MINEFLUX_SNAP_QA_ONLY' or not (world/'direct-upgrade.guard').is_file():
        raise ValueError('refuse non-disposable upgrade')
    for root in (seed,upgrade):
        pkg=root/'src/main/java/br/com/mineflux/mine'
        for name in ('SnapUpgradeWitness.java','SnapUpgradeWorlds.java'):
            target=pkg/name
            if target.exists(): raise ValueError('duplicate overlay')
            shutil.copyfile(qa/name,target)
    sp=seed/'src/main/java/br/com/mineflux'
    fixture=sp/'mine/SnapWaveSmoke.java'
    anchor='            armed=false;deny=null;InfinityService.forget(actor);InfinityService.forget(peer);'
    once(fixture,anchor,anchor+'\n            SnapUpgradeSeed.capture(server,actor,peer,center,nearFull.keySet());')
    anchor='        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapWaveSmoke::run);'
    once(sp/'MineFlux.java',anchor,'        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapUpgradeSeed::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapUpgradeSeed::tick);')
    shutil.copyfile(qa/'SnapUpgradeSeed.java',sp/'mine/SnapUpgradeSeed.java')
    up=upgrade/'src/main/java/br/com/mineflux'
    anchor='        MineEvents.register(NeoForge.EVENT_BUS);'
    once(up/'MineFlux.java',anchor,anchor+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapUpgradeCandidate::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapUpgradeCandidate::tick);')
    shutil.copyfile(qa/'SnapUpgradeCandidate.java',up/'mine/SnapUpgradeCandidate.java')
    # Keep startup/tick hooks after managed worlds' registrations to mirror prior QA.
    # Seed listener was registered at MineEvents, before Sanctuary/Trial registration:
    # wait for READY on subsequent ticks (READY is an explicit runtime check).
    with (upgrade/'build.gradle').open('a') as f:
        f.write("""
neoForge.runs.create("snapDirectUpgrade") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_SNAP_DIRECT_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
""")
if __name__=='__main__': prepare(*(Path(p) for p in sys.argv[1:]))
