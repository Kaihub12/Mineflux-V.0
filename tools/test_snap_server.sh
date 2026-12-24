#!/usr/bin/env bash
# Run actual NeoForge in a loopback-only new world; never run/ or personal saves.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
scratch="$(mktemp -d "$PWD/build/snap-wave-XXXXXX")"
project="$scratch/project"; world="$project/snap-wave-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/estalo/SnapWaveSmoke.java "$project/src/main/java/br/com/mineflux/mine/"
python3 tools/fixtures/estalo/prepare_snap_fixture.py "$project"
printf 'MINEFLUX_SNAP_QA_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
echo "Dedicated Snap fixture: $scratch"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
diagnose() {
  tail -180 "$scratch/server.log" >&2
  for f in "$world/logs/latest.log" "$world"/crash-reports/*.txt; do
    if [[ -f "$f" ]]; then printf '\n--- %s ---\n' "$f" >&2; tail -180 "$f" >&2; fi
  done
}
timeout 900 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runSnapWaveSmoke > "$scratch/server.log" 2>&1 || { diagnose; exit 1; }
marker='SNAP_SERVER_OK actual action8; accepted/removal; veto/zero/Mind exclusion; full bag; cancel; two synthetic participants'
if [[ ! -f "$world/PASSED" ]] || ! grep -Fx "$marker" "$world/PASSED" ||
   ! grep -Eq 'SNAP_SERVER_TOTAL_CHECKS [0-9]+' "$scratch/server.log" ||
   grep -q 'SNAP_SERVER_FAILED' "$scratch/server.log"; then
  echo "ERROR: real Snap server acceptance marker missing/invalid" >&2; diagnose; exit 1
fi
grep -E 'SNAP_SERVER_(CHECK_OK|TOTAL_CHECKS)' "$scratch/server.log"
