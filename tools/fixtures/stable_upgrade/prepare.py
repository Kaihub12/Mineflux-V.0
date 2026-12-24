"""Only add the same QA fixture to the real historical checkout and candidate disposable copy."""
from pathlib import Path
import shutil
import sys

def prepare(project,fixture):
    project=project.resolve(strict=True)
    if project.name not in ('seed','upgrade') or not project.parent.name.startswith('stable-direct-0481-055-') or (project/'overlay.guard').read_text()!='MINEFLUX_STABLE_0481_055_OVERLAY':
        raise ValueError('not a guarded disposable copy')
    main=project/'src/main/java/br/com/mineflux/MineFlux.java'
    destination=main.parent/'mine/StableUpgradeSmoke.java'
    s=main.read_text();anchor='        MineEvents.register(NeoForge.EVENT_BUS);'
    if s.count(anchor)!=1 or destination.exists():raise ValueError('fixture anchor missing/ambiguous or already prepared')
    shutil.copyfile(fixture,destination)
    main.write_text(s.replace(anchor,anchor+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.StableUpgradeSmoke::run);'))
    with (project/'build.gradle').open('a') as f:
        f.write("""
neoForge.runs.create("stableVersionUpgrade") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_STABLE_UPGRADE_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
""")
if __name__=='__main__':prepare(Path(sys.argv[1]),Path(sys.argv[2]))
