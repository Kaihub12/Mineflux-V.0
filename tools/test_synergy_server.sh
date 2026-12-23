#!/usr/bin/env bash
# Exercise the real mod on a loopback-only, newly-created world. Never loads run/, saves/, or user settings.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
scratch="$(mktemp -d "$PWD/build/synergy-XXXXXX")"
project="$scratch/project"; world="$project/synergy-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/synergy/SynergySmoke.java "$project/src/main/java/br/com/mineflux/mine/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
project=Path(sys.argv[1]); path=project/'src/main/java/br/com/mineflux/MineFlux.java'; text=path.read_text()
line='        MineEvents.register(NeoForge.EVENT_BUS);'
assert text.count(line)==1
path.write_text(text.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SynergySmoke::run);'))
with (project/'build.gradle').open('a') as f:
    f.write('''\nneoForge.runs.create("synergySmoke") {
        server()
        gameDirectory = project.file("synergy-world")
        programArgument "--nogui"
        jvmArgument "-Xmx2G"
    }\n''')
PY
printf 'MINEFLUX_SYNERGY_QA_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Dedicated synergy fixture: $scratch"
cd "$project"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
diagnose() {
  cat "$scratch/server.log" >&2
  for f in "$world"/logs/latest.log "$world"/crash-reports/*.txt; do
    if [[ -f "$f" ]]; then printf '\n--- %s ---\n' "$f" >&2; cat "$f" >&2; fi
  done
}
timeout 900 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runSynergySmoke > "$scratch/server.log" 2>&1 || { diagnose; exit 1; }
if [[ ! -f "$world/PASSED" ]] || ! grep -Fx "SYNERGY_OK four integrated handlers; two synthetic participants; no client acknowledgement" "$world/PASSED"; then
  echo "ERROR: missing or invalid synergy acceptance marker" >&2; diagnose; exit 1
fi
grep -E 'SYNERGY_(CHECK_OK|TOTAL_CHECKS)' "$scratch/server.log"
