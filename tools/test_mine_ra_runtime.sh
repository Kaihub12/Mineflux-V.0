#!/usr/bin/env bash
# Only fresh disposable project. No source/Git/save mutation. The old 0/1
# workflow remains independent and is not replaced by this additional fixture.
set -euo pipefail
base="$(cd "${1:-.}" && pwd)"
qa="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
draft="$(cd "${2:-$qa/fixtures/mine_ra_runtime/pure}" && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/mineflux-ra-runtime-XXXXXX")"
p="$scratch/project"; w="$p/mine-depths-qa-world"
python3 "$qa/fixtures/mine_ra_runtime/prepare_overlay.py" "$base" "$draft" "$p"
printf MINEFLUX_RA_DISPOSABLE_42 >"$w/disposable.guard"
printf 'eula=true\n' >"$w/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' >"$w/server.properties"
cd "$p"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in seed verify reopen;do
    if ! MINEFLUX_RA_QA_PHASE="$phase" timeout 1500 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runMineDepthsRuntimeSmoke >"$scratch/$phase.log" 2>&1;then
        tail -120 "$scratch/$phase.log";echo "Fixture failure $phase: $scratch";exit 1
    fi
    if [[ "$phase" == seed ]];then
        [[ "$(cat "$w/MINEFLUX_RA_ENTITY_SEEDED")" == MINEFLUX_RA_ENTITY_SEEDED ]]
        [[ -s "$w/world/dimensions/mineflux/mines_v2/entities/r.4.0.mca" ]]
    fi
done
marker="$w/MINEFLUX_RA_DEDICATED_OK"
[[ -f "$marker" ]] || { tail -150 "$scratch/verify.log";echo "Missing witness $scratch";exit 1; }
grep -E '^MINEFLUX_RA_DEDICATED_OK assertions=[1-9][0-9]*$' "$marker"
[[ "$(grep -c '^mine=' "$marker")" == 6 ]]
for mine in 4 5; do
    for variant in full half empty;do grep -Fq "mine=$mine ore=$variant " "$marker";done
    grep -Fq "RA_REAL_MASK_CYCLE1_OK mine=$mine slots=3444 static_preserved=true" "$scratch/verify.log"
done
[[ -s "$w/MINEFLUX_RA_REOPEN_OK" ]]
for mine in 4 5; do
    grep -Fq "RA_READONLY_REOPEN_OK mine=$mine slots=3444" "$scratch/reopen.log"
    for state in full half empty; do grep -Fq "RA_HISTORICAL_PIT_PROBE mine=$mine ore=$state " "$scratch/verify.log"; done
done
cat "$marker";echo "Evidence $scratch"
