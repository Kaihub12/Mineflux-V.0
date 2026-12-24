#!/usr/bin/env python3
from pathlib import Path
import argparse,shutil
p=argparse.ArgumentParser();p.add_argument('project',type=Path);p.add_argument('witness',type=Path);a=p.parse_args()
r=a.project.resolve(strict=True); guard=r/'stage-overlay.guard'
if r.name!='candidate' or not r.parent.name.startswith('nexus42-stage-') or not guard.is_file() or guard.is_symlink() or guard.read_text()!='MINEFLUX_NEXUS42_STAGE_QA':raise SystemExit('unsafe scratch adapter destination')
world=r.parent/'nexus42-stage-world'
if not world.is_dir() or world.is_symlink():raise SystemExit('missing disposable clone')
base=r/'src/main/java/br/com/mineflux';main=base/'MineFlux.java';dst=base/'hub/NexusStagingSmoke.java'
if dst.exists() or not dst.parent.is_dir() or not a.witness.is_file():raise SystemExit('fixture already present or source missing')
src=main.read_text();
if "Nexus42StagingRuntime.register" not in src:raise SystemExit("production QA-gated staging registration missing")
lines=[s for s in src.splitlines() if 'TrialService.register(NeoForge.EVENT_BUS);' in s]
if len(lines)!=1 or src.count(lines[0])!=1:raise SystemExit('entrypoint drift')
shutil.copyfile(a.witness,dst); main.write_text(src.replace(lines[0],lines[0]+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.NexusStagingSmoke::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.NexusStagingSmoke::tick);'))
with (r/'build.gradle').open('a') as f:
 f.write('''\nneoForge.runs.create("nexus42StagingSmoke") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_NEXUS42_STAGE_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
    jvmArgument "-Dmineflux.nexus42.staging.qa=true"
}
''')
print('NEXUS42_STAGE_OVERLAY_PREPARED')
