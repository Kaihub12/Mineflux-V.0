#!/usr/bin/env bash
# Dedicated Infinity Trial route/lifecycle and restart gate. Compiled only in a temporary project.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
mkdir -p build
scratch="$(mktemp -d "$PWD/build/infinity-trial-lifecycle-XXXXXX")"
project="$scratch/project"; world="$project/infinity-trial-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/infinitytrial/TrialLifecycleSmoke.java "$project/src/main/java/br/com/mineflux/trial/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
main=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=main.read_text()
lines=[l for l in s.splitlines() if 'TrialService.register(NeoForge.EVENT_BUS);' in l]
assert len(lines)==1, 'production Infinity Trial registration must be present'
line=lines[0]
main.write_text(s.replace(line,line+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.TrialLifecycleSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.TrialLifecycleSmoke::tick);'))
with (p/'build.gradle').open('a') as f:
 f.write('''
neoForge.runs.create("infinityTrialLifecycleSmoke") {
    server()
    gameDirectory = project.file("infinity-trial-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
printf 'MINEFLUX_INFINITY_TRIAL_DISPOSABLE' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Infinity Trial dedicated lifecycle/restart fixture: $scratch"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in 1 2; do
    marker='INFINITY_TRIAL_LIFECYCLE_OK two routes and replay/lifecycle'
    [[ "$phase" == 1 ]] || marker='INFINITY_TRIAL_REOPEN_OK preserved proofs and safe interrupted return'
    if ! MINEFLUX_INFINITY_TRIAL_PHASE="$phase" timeout 2400 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runInfinityTrialLifecycleSmoke > "$scratch/server-$phase.log" 2>&1; then
        tail -160 "$scratch/server-$phase.log" >&2; exit 1
    fi
    if ! [[ -f "$world/PASSED-$phase" ]] || ! grep -Fx "$marker" "$world/PASSED-$phase"; then
        echo "ERROR: Infinity Trial lifecycle fixture missing/invalid marker phase $phase" >&2
        tail -160 "$scratch/server-$phase.log" >&2
        if [[ -f "$world/logs/latest.log" ]]; then tail -160 "$world/logs/latest.log" >&2; fi
        for report in "$world"/crash-reports/*.txt; do if [[ -f "$report" ]]; then head -120 "$report" >&2; fi; done
        exit 1
    fi
    grep -F 'INFINITY_TRIAL_CHECK_OK' "$scratch/server-$phase.log"
done
echo "Infinity Trial lifecycle and restart gate passed: $scratch"
