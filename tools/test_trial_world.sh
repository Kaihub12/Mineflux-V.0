#!/usr/bin/env bash
# Real NeoForge fresh, partial, reopened and foreign data checks. Always scratch worlds.
set -euo pipefail
ROOT="$(cd "${1:-.}" && pwd)"
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/trial-world-XXXXXX")"
project="$scratch/project"
mkdir -p "$project"
cp -a "$ROOT"/{src,gradle,build.gradle,settings.gradle,gradle.properties,gradlew,CHANGELOG.md} "$project/"
cp "$ROOT"/tools/fixtures/trial/{TrialWorldAudit,TrialWorldSmoke}.java "$project/src/main/java/br/com/mineflux/trial/world/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]);f=p/'src/main/java/br/com/mineflux/MineFlux.java';s=f.read_text()
needle='        br.com.mineflux.trial.world.TrialWorld.register(NeoForge.EVENT_BUS);'
assert s.count(needle)==1,'production world registration is required'
f.write_text(s.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.world.TrialWorldSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.trial.world.TrialWorldSmoke::tick);'))
with (p/'build.gradle').open('a') as g:
    g.write('''
neoForge.runs.create("trialWorldSmoke") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_TRIAL_WORLD_DIR"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
runner="${GRADLE_BIN:-./gradlew}"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for c in ${MINEFLUX_TRIAL_WORLD_CASES:-resume conflict partialconflict orphan}; do
    case "$c" in resume|conflict|partialconflict|orphan) ;; *) exit 2;; esac
    world="$scratch/$c/trial-world"
    [[ ! -e "$world" ]]
    mkdir -p "$world"
    printf 'MINEFLUX_TRIAL_DISPOSABLE_%s' "$c" > "$world/disposable.guard"
    printf 'eula=true\n' > "$world/eula.txt"
    printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
    phases=(seed verify)
    [[ "$c" != resume ]] || phases+=(reopen changed)
    for ph in "${phases[@]}"; do
        log="$scratch/$c/$ph.log"
        MINEFLUX_TRIAL_WORLD_CASE="$c" MINEFLUX_TRIAL_WORLD_PHASE="$ph" MINEFLUX_TRIAL_WORLD_DIR="$world" timeout 480 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runTrialWorldSmoke > "$log" 2>&1 || { tail -150 "$log"; exit 1; }
        if ! [[ -f "$world/PASSED-$ph" ]] || ! grep -F "TRIAL_WORLD_QA_OK case=$c phase=$ph " "$world/PASSED-$ph"; then tail -160 "$log"; exit 1; fi
        if [[ "$c" == orphan && "$ph" == seed ]]; then
            marker="$world/world/dimensions/mineflux/infinity_trial/data/mineflux_trial.dat"
            [[ -f "$marker" && ! -L "$marker" ]]
            mv "$marker" "$scratch/$c/orphaned-reservation.dat"
        fi
    done
done
echo "Trial world real-server QA passed: $scratch"
