#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
runner=("${GRADLE_BIN:-./gradlew}"); if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then runner+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for c in ${MINEFLUX_QA_CASES:-legacy unknown malformed fresh known}; do
  case "$c" in legacy|unknown|malformed|fresh|known) ;; *) exit 2;; esac
  dir="build/hub-recovery-$c"
  [[ ! -e "$dir" ]] || { echo "Refusando reutilizar bancada existente: $dir"; exit 1; }
  mkdir -p "$dir"
  printf 'MINEFLUX_DISPOSABLE_%s' "$c" > "$dir/mineflux-recovery-test.guard"
  printf 'eula=true\n' > "$dir/eula.txt"
  printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$dir/server.properties"
  for phase in seed verify reopen; do
    MINEFLUX_HUB_RECOVERY_CASE="$c" MINEFLUX_HUB_RECOVERY_PHASE="$phase" timeout 360 "${runner[@]}" --max-workers 2 runHubRecoveryServer > "$dir/$phase.log" 2>&1 || { tail -85 "$dir/$phase.log"; exit 1; }
    grep -F "HUB_RECOVERY_OK case=$c phase=$phase" "$dir/recovery-$phase.ok"
    if [[ "$c" == unknown || "$c" == legacy || "$c" == malformed ]]; then python3 tools/verify_hub_fixture_entities.py "$dir"; fi
    if [[ "$c" == unknown && -e "$dir/world/dimensions/mineflux/hub/data/mineflux_hub.dat" ]]; then echo "Unknown layout metadata unexpectedly created"; exit 1; fi
  done
done
