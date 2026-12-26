#!/usr/bin/env bash
# Only fresh disposable project. No source/Git/save mutation. The old 0/1
# workflow remains independent and is not replaced by this additional fixture.
set -euo pipefail
base="$(cd "${1:-.}" && pwd)"
qa="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
draft="$(cd "${2:-$qa/..}" && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/mineflux-cf-runtime-XXXXXX")"
p="$scratch/project"; w="$p/mine-cf-qa-world"
python3 "$qa/fixtures/mine_cf_runtime/prepare_overlay.py" "$base" "$draft" "$p"
printf MINEFLUX_CF_DISPOSABLE_42 >"$w/disposable.guard"
printf 'eula=true\n' >"$w/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' >"$w/server.properties"
cd "$p"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in seed verify reopen;do
    if ! MINEFLUX_CF_QA_PHASE="$phase" timeout 1500 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runMineCFRuntimeSmoke >"$scratch/$phase.log" 2>&1;then
        tail -120 "$scratch/$phase.log";echo "Fixture failure $phase: $scratch";exit 1
    fi
    if [[ "$phase" == seed ]];then
        [[ "$(cat "$w/MINEFLUX_CF_ENTITY_SEEDED")" == MINEFLUX_CF_ENTITY_SEEDED ]]
        [[ -s "$w/world/dimensions/mineflux/mines_v2/entities/r.4.0.mca" ]]
    fi
done
marker="$w/MINEFLUX_CF_DEDICATED_OK"
[[ -f "$marker" ]] || { tail -150 "$scratch/verify.log";echo "Missing witness $scratch";exit 1; }
python3 -B "$qa/fixtures/mine_cf_runtime/verify_evidence.py" "$scratch"
cat "$marker";echo "Evidence $scratch"
