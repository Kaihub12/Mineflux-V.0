#!/usr/bin/env python3
"""Install a QA-only event entrypoint in a unique scratch server copy."""
from pathlib import Path
import argparse,shutil

def prepare(project:Path,witness:Path):
    p=project.resolve(strict=True)
    guard=p/'overlay.guard'
    if p.name not in ('seed','candidate') or not p.parent.name.startswith('nexus42-legacy-') or not guard.is_file() or guard.is_symlink() or guard.read_text()!='MINEFLUX_NEXUS42_LEGACY_OVERLAY':
        raise ValueError('not a new disposable QA overlay')
    world=p.parent/'nexus-42-legacy-world'
    if not world.is_dir() or world.is_symlink():raise ValueError('missing isolated world')
    java=p/'src/main/java/br/com/mineflux'
    main=java/'MineFlux.java';dst=java/'hub/NexusLegacySmoke.java'
    if dst.exists():raise ValueError('already instrumented')
    source=main.read_text()
    anchor=[l for l in source.splitlines() if 'TrialService.register(NeoForge.EVENT_BUS);' in l]
    if len(anchor)!=1 or source.count(anchor[0])!=1:raise ValueError('historical runtime event anchor changed')
    line=anchor[0];updated=source.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.NexusLegacySmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.NexusLegacySmoke::tick);')
    # Validate all paths before editing only the disposable copy.
    if not dst.parent.is_dir() or not witness.is_file():raise ValueError('missing Java QA source')
    shutil.copyfile(witness,dst)
    main.write_text(updated)
    cfg='''\nneoForge.runs.create("legacyNexus42Smoke") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_NEXUS42_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
'''
    if p.name=='candidate':cfg=cfg.replace('jvmArgument "-Xmx3G"','jvmArgument "-Xmx3G"\n    jvmArgument "-Dmineflux.nexus42.staging.qa=true"')
    with (p/'build.gradle').open('a') as f:f.write(cfg)
    print('NEXUS42_OVERLAY_PREPARED',p.name)
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('project',type=Path);p.add_argument('witness',type=Path);a=p.parse_args();prepare(a.project,a.witness)
