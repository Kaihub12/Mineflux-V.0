#!/usr/bin/env python3
"""Add only an isolated QA witness to the *historical* fixture, never to product sources."""
import argparse
import shutil
from pathlib import Path

def once(source, anchor, replacement):
    if source.count(anchor) != 1:
        raise ValueError("historical fixture contract missing/ambiguous: " + anchor[:80])
    return source.replace(anchor, replacement)

def transform(source):
    # Preserve actual historical authorization, gameplay actions, accepted medals and assertions.
    a=source
    a=once(a,'&&("1".equals(phase)||"2".equals(phase))&&!Files.exists(Path.of("PASSED-"+phase)),',
             '&&Set.of("1","2","3").contains(phase)&&!Files.exists(Path.of("PASSED-"+phase)),')
    if a.count('"2".equals(phase)')!=2:raise ValueError("historical replay branch count changed")
    a=a.replace('"2".equals(phase)','!"1".equals(phase)')
    a=once(a,'            sanctuary=server.getLevel(SanctuaryWorld.LEVEL);trial=server.getLevel(TrialWorld.DIMENSION);',
             '            DirectTrialUpgradeWitness.start(server,phase);\n            sanctuary=server.getLevel(SanctuaryWorld.LEVEL);trial=server.getLevel(TrialWorld.DIMENSION);')
    a=once(a,'            if(!SanctuaryWorld.isReady(sanctuary))\n                check(!TrialWorld.ensureScheduled(server),',
             '            DirectTrialUpgradeWitness.sanctuaryScheduled(sanctuary);\n            if(!SanctuaryWorld.isReady(sanctuary))\n                check(!TrialWorld.ensureScheduled(server),')
    a=once(a,'            if(!SanctuaryWorld.isReady(sanctuary))return;',
             '            DirectTrialUpgradeWitness.monitorSanctuary(sanctuary);\n            if(!SanctuaryWorld.isReady(sanctuary))return;')
    a=once(a,'                trialScheduled=true;','                trialScheduled=true;\n                DirectTrialUpgradeWitness.trialScheduled(server);')
    a=once(a,'            if(!TrialWorld.isReady(server))return;',
             '            DirectTrialUpgradeWitness.tick(sanctuary,trial);\n            if(!TrialWorld.isReady(server))return;\n            DirectTrialUpgradeWitness.ready(server,sanctuary,trial);')
    anchor='                NbtIo.writeCompressed(owner.saveWithoutId(new CompoundTag()),Path.of("fixture-owner.nbt"));'
    a=once(a,anchor,'                DirectTrialUpgradeWitness.capturePlayer("owner",owner,3);\n                DirectTrialUpgradeWitness.capturePlayer("peer",peer,0);\n                DirectTrialUpgradeWitness.captureLocation("owner",owner);\n                DirectTrialUpgradeWitness.captureLocation("peer",peer);\n'+anchor)
    for who,level,n in [('owner','trial',1),('peer','sanctuary',2)]:
        oldline=f'                    {who}=restore({level},{n},NbtIo.readCompressed(Path.of("fixture-{who}.nbt"),NbtAccounter.create(1024L*1024)));'
        newlines=f'                    var {who}Record=DirectTrialUpgradeWitness.readActor("{who}");\n'+\
                 f'                    {who}=restore(DirectTrialUpgradeWitness.savedLevel(server,{who}Record),{n},{who}Record);\n'+\
                 f'                    DirectTrialUpgradeWitness.restoredLocation("{who}",{who});'
        if who=='peer':
            newlines+='\n                    DirectTrialUpgradeWitness.playerMatches("owner",owner,3);\n                    DirectTrialUpgradeWitness.playerMatches("peer",peer,0);'
        a=once(a,oldline,newlines)
    a=once(a,'                check(owner.serverLevel()==sanctuary&&!inTrial(peer),"safe interrupted return after JVM restart");',
             '                check(owner.serverLevel()==sanctuary&&peer.serverLevel()==sanctuary,"3".equals(phase)?"candidate actual safe world reopened":"safe interrupted return after JVM restart");')
    # The historical station() moves the owner. Snapshot BEFORE that QA-only pose so the
    # third JVM proves the genuine production-selected return, not the testing bench.
    a=once(a,'                station(owner);view(owner);\n                finish("PASSED-2",REOPEN);return;',
             '                if("2".equals(phase)){\n'+
             '                    DirectTrialUpgradeWitness.captureLocation("owner",owner);\n'+
             '                    DirectTrialUpgradeWitness.captureLocation("peer",peer);\n'+
             '                    NbtIo.writeCompressed(owner.saveWithoutId(new CompoundTag()),Path.of("fixture-owner-054.nbt"));\n'+
             '                    NbtIo.writeCompressed(peer.saveWithoutId(new CompoundTag()),Path.of("fixture-peer-054.nbt"));\n'+
             '                    DirectTrialUpgradeWitness.captureCandidatePlayer("owner",owner,3);\n'+
             '                    DirectTrialUpgradeWitness.captureCandidatePlayer("peer",peer,0);\n'+
             '                }\n'+
             '                station(owner);view(owner);\n'+
             '                DirectTrialUpgradeWitness.playerMatches("owner",owner,3);\n'+
             '                DirectTrialUpgradeWitness.playerMatches("peer",peer,0);\n'+
             '                finish("PASSED-"+phase,"3".equals(phase)?"INFINITY_TRIAL_CANDIDATE_REOPEN_OK same actual safe world and proofs":REOPEN);return;')
    a=once(a,'        check(server.saveEverything(false,true,true),"save world");',
             '        check(server.saveEverything(false,true,true),"save world");\n        DirectTrialUpgradeWitness.finish(server,sanctuary,trial);')
    return a

def prepare(old,project,witness):
    project=project.resolve(strict=True)
    guard=project/'overlay.guard'
    if project.name not in {'seed','upgrade'} or not project.parent.name.startswith('trial-direct-053-054-') or not guard.is_file() or guard.is_symlink() or guard.read_text()!='MINEFLUX_DIRECT_053_054_OVERLAY':
        raise ValueError('not a guarded disposable project')
    pkg=project/'src/main/java/br/com/mineflux/trial'
    if not pkg.is_dir():raise ValueError('candidate Trial source missing')
    generated=pkg/'TrialLifecycleSmoke.java'
    extra=pkg/'DirectTrialUpgradeWitness.java'
    if generated.exists() or extra.exists():raise ValueError('fixture overlay already exists')
    source=transform(old.read_text())
    main=project/'src/main/java/br/com/mineflux/MineFlux.java'
    s=main.read_text()
    lines=[l for l in s.splitlines() if 'TrialService.register(NeoForge.EVENT_BUS);' in l]
    if len(lines)!=1:raise ValueError('production Trial registration must be unique')
    line=lines[0]
    updated=once(s,line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.TrialLifecycleSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.TrialLifecycleSmoke::tick);')
    # Write only after all anchor validation. Project is a unique disposable copy.
    generated.write_text(source)
    shutil.copyfile(witness,extra)
    main.write_text(updated)
    with (project/'build.gradle').open('a') as f:
        f.write('''\nneoForge.runs.create("directTrialVersionUpgrade") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_TRIAL_DIRECT_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}\n''')
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('historical',type=Path);p.add_argument('scratch_project',type=Path);p.add_argument('witness',type=Path)
    args=p.parse_args();prepare(args.historical,args.scratch_project,args.witness)
