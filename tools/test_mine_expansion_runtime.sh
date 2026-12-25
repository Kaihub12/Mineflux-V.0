#!/usr/bin/env bash
# Only fresh disposable project. No source/Git/save mutation. The old 0/1
# workflow remains independent and is not replaced by this additional fixture.
set -euo pipefail
base="$(cd "${1:-.}" && pwd)"
draft="$(cd "${2:-$base}" && pwd)"
qa="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/mineflux-mg-runtime-XXXXXX")"
p="$scratch/project"; w="$p/mine-expansion-qa-world"
python3 "$qa/fixtures/mine_expansion_runtime/prepare_overlay.py" "$base" "$draft" "$p"
printf MINEFLUX_MG_DISPOSABLE_42 >"$w/disposable.guard"
printf 'eula=true\n' >"$w/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' >"$w/server.properties"
cd "$p"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in seed verify;do
    if ! MINEFLUX_MG_QA_PHASE="$phase" timeout 1500 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runMineExpansionRuntimeSmoke >"$scratch/$phase.log" 2>&1;then
        tail -120 "$scratch/$phase.log";echo "Fixture failure $phase: $scratch";exit 1
    fi
    if [[ "$phase" == seed ]];then
        [[ "$(cat "$w/MINEFLUX_MG_ENTITY_SEEDED")" == MINEFLUX_MG_ENTITY_SEEDED ]]
        [[ -s "$w/world/dimensions/mineflux/mines_v2/entities/r.4.0.mca" ]]
    fi
done
marker="$w/MINEFLUX_MG_DEDICATED_OK"
[[ -f "$marker" ]] || { tail -150 "$scratch/verify.log";echo "Missing witness $scratch";exit 1; }
grep -E '^MINEFLUX_MG_DEDICATED_OK assertions=[1-9][0-9]*$' "$marker"
[[ "$(grep -c '^mine=' "$marker")" == 6 ]]
for mine in 2 3; do
    for variant in full half empty;do grep -Fq "mine=$mine ore=$variant " "$marker";done
    grep -Fq "MG_REAL_MASK_CYCLE1_OK mine=$mine slots=3444 static_preserved=true" "$scratch/verify.log"
done
cat "$marker";echo "Evidence $scratch"
