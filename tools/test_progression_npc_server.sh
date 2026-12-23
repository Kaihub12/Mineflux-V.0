#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dir=build/npc-repair-smoke
[[ ! -e "$dir" && ! -L "$dir" ]] || { echo "Refusing existing fixture: $dir"; exit 1; }
mkdir -p "$dir"
printf 'MINEFLUX_NPC_REPAIR_DISPOSABLE' > "$dir/mineflux-npc-repair-test.guard"
printf 'eula=true\n' > "$dir/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$dir/server.properties"
runner=("${GRADLE_BIN:-./gradlew}")
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then runner+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for phase in seed verify reopen; do
  MINEFLUX_NPC_REPAIR_PHASE="$phase" timeout 540 "${runner[@]}" --max-workers 2 runNpcRepairServer >"$dir/$phase.log" 2>&1 || { tail -100 "$dir/$phase.log"; exit 1; }
  grep -Fx "NPC_REPAIR_OK $phase" "$dir/npc-$phase.ok"
done
