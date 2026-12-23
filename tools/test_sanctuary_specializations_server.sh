#!/usr/bin/env bash
# The fixture is compiled in a temporary project only; never distributed in MineFlux JAR.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
mkdir -p build
scratch="$(mktemp -d "$PWD/build/sanctuary-specializations-XXXXXX")"
project="$scratch/project"; world="$project/sanctuary-specialization-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/sanctuary/SanctuarySpecializationSmoke.java "$project/src/main/java/br/com/mineflux/mine/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]); main=p/'src/main/java/br/com/mineflux/MineFlux.java';s=main.read_text()
line='        MineEvents.register(NeoForge.EVENT_BUS);'
assert s.count(line)==1
main.write_text(s.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SanctuarySpecializationSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SanctuarySpecializationSmoke::tick);'))
with (p/'build.gradle').open('a')as f:
 f.write('''
neoForge.runs.create("sanctuarySpecializationsSmoke") {
    server()
    gameDirectory = project.file("sanctuary-specialization-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
printf 'MINEFLUX_SANCTUARY_SPECIALIZATIONS_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Sanctuary specializations dedicated fixture: $scratch"
cd "$project"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
timeout 900 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runSanctuarySpecializationsSmoke > "$scratch/server.log" 2>&1 || { tail -100 "$scratch/server.log" >&2; exit 1; }
if ! [[ -f "$world/PASSED" ]] || ! grep -Fx 'SANCTUARY_SPECIALIZATIONS_OK 12 mastery branches and authoritative station/arena gate' "$world/PASSED"; then
 echo "ERROR: dedicated fixture missing or invalid marker" >&2
 tail -160 "$scratch/server.log" >&2
 if [[ -f "$world/logs/latest.log" ]]; then tail -160 "$world/logs/latest.log" >&2; fi
 for report in "$world"/crash-reports/*.txt; do if [[ -f "$report" ]]; then head -120 "$report" >&2; fi; done
 exit 1
fi
grep -F 'SANCTUARY_SPEC_CHECK_OK' "$scratch/server.log"
echo "Sanctuary specializations gate passed: $scratch"
