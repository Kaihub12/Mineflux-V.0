#!/usr/bin/env bash
# Dedicated guardian encounter and restart gate. Compiled only in a temporary project.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
mkdir -p build
scratch="$(mktemp -d "$PWD/build/guardian-lifecycle-XXXXXX")"
project="$scratch/project"; world="$project/guardian-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/guardian/GuardianLifecycleSmoke.java tools/fixtures/guardian/GuardianWorldAudit.java "$project/src/main/java/br/com/mineflux/guardian/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
main=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=main.read_text()
lines=[l for l in s.splitlines() if 'GuardianService.register(NeoForge.EVENT_BUS);' in l]
assert len(lines)==1, 'production guardian registration must be present'
line=lines[0]
main.write_text(s.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.guardian.GuardianLifecycleSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.guardian.GuardianLifecycleSmoke::tick);'))
with (p/'build.gradle').open('a') as f:
 f.write('''
neoForge.runs.create("guardianLifecycleSmoke") {
    server()
    gameDirectory = project.file("guardian-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
printf 'MINEFLUX_GUARDIAN_DISPOSABLE' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Guardian dedicated lifecycle/restart fixture: $scratch"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in 1 2; do
    marker='GUARDIAN_LIFECYCLE_OK six guardians, twelve styles and replay/lifecycle'
    [[ "$phase" == 1 ]] || marker='GUARDIAN_REOPEN_OK no persisted guardian and preserved seals'
    if ! MINEFLUX_GUARDIAN_PHASE="$phase" timeout 2400 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runGuardianLifecycleSmoke > "$scratch/server-$phase.log" 2>&1; then
        tail -160 "$scratch/server-$phase.log" >&2; exit 1
    fi
    if ! [[ -f "$world/PASSED-$phase" ]] || ! grep -Fx "$marker" "$world/PASSED-$phase"; then
        echo "ERROR: Guardian lifecycle fixture missing/invalid marker phase $phase" >&2
        tail -160 "$scratch/server-$phase.log" >&2
        if [[ -f "$world/logs/latest.log" ]]; then tail -160 "$world/logs/latest.log" >&2; fi
        for report in "$world"/crash-reports/*.txt; do if [[ -f "$report" ]]; then head -120 "$report" >&2; fi; done
        exit 1
    fi
    grep -F 'GUARDIAN_CHECK_OK' "$scratch/server-$phase.log"
done
echo "Guardian lifecycle and restart gate passed: $scratch"
