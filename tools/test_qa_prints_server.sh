#!/usr/bin/env bash
# Real NeoForge smoke for the NEW TESTES integration. Not retroactive for 0.53.
set -euo pipefail
cd "$(dirname "$0")/.."
for f in TestService.java; do test -f "src/main/java/br/com/mineflux/qa/$f"; done
test -f src/main/java/br/com/mineflux/core/qa/QaViews.java
mkdir -p build
scratch="$(mktemp -d "$PWD/build/qa-prints-XXXXXX")"
project="$scratch/project"; world="$project/qa-print-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/qa_prints/QaPrintSmoke.java "$project/src/main/java/br/com/mineflux/qa/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]).resolve()
assert p.name=='project' and p.parent.name.startswith('qa-prints-') and (p/'qa-print-world').is_dir()
main=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=main.read_text()
# Existing v0.53 registration anchor preserved; fixture hooks AFTER the new service.
idx=next((l for l in s.splitlines() if 'TestService.register(NeoForge.EVENT_BUS);' in l),None)
if idx is None:
 idx=next((l for l in s.splitlines() if 'MineEvents.register(NeoForge.EVENT_BUS);' in l),None)
assert idx and s.count(idx)==1, 'new TESTES root registration absent'
main.write_text(s.replace(idx,idx+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.qa.QaPrintSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.qa.QaPrintSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.qa.QaPrintSmoke::stopping);'))
with (p/'build.gradle').open('a') as f:
 f.write('''
neoForge.runs.create("qaPrintsSmoke") {
    server()
    gameDirectory = project.file("qa-print-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
printf 'MINEFLUX_QA_PRINTS_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
if ! timeout 1200 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runQaPrintsSmoke > "$scratch/server.log" 2>&1; then
  tail -160 "$scratch/server.log" >&2; exit 1
fi
marker='QA_PRINTS_OK generated hub; real permission, state, angles, collision, isolation'
if ! [[ -f "$world/PASSED" ]] || ! grep -Fxq "$marker" "$world/PASSED" || grep -q QA_PRINT_FAILED "$scratch/server.log"; then
  tail -160 "$scratch/server.log" >&2; exit 1
fi
grep -F QA_PRINT_CHECK_OK "$scratch/server.log"
echo "$marker"
