#!/usr/bin/env bash
# Exercise the real mod on a loopback-only, newly-created world. Never loads run/, saves/, or user settings.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
scratch="$(mktemp -d "$PWD/build/gem-mastery-XXXXXX")"
project="$scratch/project"; world="$project/gem-mastery-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/mastery/GemMasterySmoke.java "$project/src/main/java/br/com/mineflux/mine/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
project=Path(sys.argv[1]); path=project/'src/main/java/br/com/mineflux/MineFlux.java'; text=path.read_text()
line='        MineEvents.register(NeoForge.EVENT_BUS);'
assert text.count(line)==1
path.write_text(text.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.GemMasterySmoke::run);'))
with (project/'build.gradle').open('a') as f:
    f.write('''\nneoForge.runs.create("gemMasterySmoke") {
        server()
        gameDirectory = project.file("gem-mastery-world")
        programArgument "--nogui"
        jvmArgument "-Xmx2G"
    }\n''')
PY
printf 'MINEFLUX_GEM_QA_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Dedicated mastery fixture: $scratch"
cd "$project"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
timeout 720 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runGemMasterySmoke > "$scratch/server.log" 2>&1 || { tail -80 "$scratch/server.log"; exit 1; }
# A dedicated server can stop after an event exception without propagating a nonzero
# Gradle exit. Require the actual fixture marker and always surface the failure.
if ! [[ -f "$world/PASSED" ]] || ! grep -Fx "GEM_MASTERY_OK six server techniques; two synthetic participants" "$world/PASSED"; then
    echo "ERROR: missing or invalid mastery acceptance marker" >&2
    tail -160 "$scratch/server.log" >&2
    if [[ -f "$world/logs/latest.log" ]]; then tail -160 "$world/logs/latest.log" >&2; fi
    for report in "$world"/crash-reports/*.txt; do
        if [[ -f "$report" ]]; then head -100 "$report" >&2; fi
    done
    exit 1
fi
