#!/usr/bin/env bash
# Native test, never run inside a real save/checkout. Historical inputs are closed QA fixtures.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd -P)"
BASE="$(cd "${1:?pinned MAIN source checkout}" && pwd -P)"
W40="$(cd "${2:?disposable legacy fixture v40}" && pwd -P)"
W41="$(cd "${3:?disposable legacy fixture v41}" && pwd -P)"
OUT="$(cd "${4:?fresh writable scratch directory (empty)}" && pwd -P)"
PIN=cba8affa53a6b45b5ce0c04391908144bb0f7eee
[[ -z "$(ls -A "$OUT")" ]]
distinct(){ [[ "$1" != "$2" && "$1" != "$2/"* && "$2" != "$1/"* ]]; }
for pair in "$BASE" "$W40" "$W41";do distinct "$OUT" "$pair";done
distinct "$W40" "$W41";distinct "$W40" "$BASE";distinct "$W41" "$BASE"
[[ "$(git -C "$BASE" rev-parse HEAD)" == "$PIN" ]]
[[ -z "$(git -C "$BASE" status --porcelain --untracked-files=all -- src gradle build.gradle gradle.properties settings.gradle gradlew CHANGELOG.md)" ]]
python3 "$HERE/prepare_overlay.py" "$BASE" --verify-only
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
for layout in 40 41;do
  src="$W40";[[ "$layout" == 40 ]]||src="$W41"
  for mode in control freeze;do
    run="$(mktemp -d "$OUT/nexus42-maint-XXXXXX")"
    project="$run/candidate";world="$run/nexus42-maint-world"
    mkdir "$project"
    export MINEFLUX_NEXUS42_MAINT_WORLD="$world" MINEFLUX_NEXUS42_MAINT_MODE="$mode" MINEFLUX_NEXUS42_MAINT_LAYOUT="$layout"
    export MINEFLUX_NEXUS42_MAINT_NONCE="$(python3 -c 'import uuid;print(uuid.uuid4())')"
    # Validate, lock closed source, copy and reject concurrent drift. Never use cp on an unverified save.
    python3 "$HERE/world_witness.py" copy "$src" "$world" "$layout" "$run"
    printf '%s\n%s\n%s\n' "$MINEFLUX_NEXUS42_MAINT_NONCE" "$layout" "$mode" > "$world/maint.guard"
    for f in src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md;do
      test -z "$(find "$BASE/$f" -type l -print -quit)"
      cp -a "$BASE/$f" "$project/"
    done
    printf 'NEXUS42-MAINT-QA\n' > "$project/maint-overlay.guard"
    python3 "$HERE/prepare_overlay.py" "$project"
    export MINEFLUX_NEXUS42_MAINT_PHASE=exercise
    if ! (cd "$project"; if [[ -n "${GRADLE_BIN:-}" ]];then timeout 2400 "$GRADLE_BIN" "${args[@]}" runNexus42MaintenanceSmoke;else timeout 2400 bash ./gradlew "${args[@]}" runNexus42MaintenanceSmoke;fi) > "$run/server.log" 2>&1;then
      tail -150 "$run/server.log"; exit 1
    fi
    grep -Fx "NEXUS42_MAINT_PASS layout=$layout mode=$mode nonce=$MINEFLUX_NEXUS42_MAINT_NONCE" "$world/MAINT-PASS"
    grep -F 'NEXUS42_MAINT_COUNTS' "$run/server.log"
    python3 "$HERE/world_witness.py" compare "$src" "$world" "$layout" "$run" "$mode" exercise
    export MINEFLUX_NEXUS42_MAINT_PHASE=reopen
    if ! (cd "$project"; if [[ -n "${GRADLE_BIN:-}" ]];then timeout 1800 "$GRADLE_BIN" "${args[@]}" runNexus42MaintenanceSmoke;else timeout 1800 bash ./gradlew "${args[@]}" runNexus42MaintenanceSmoke;fi) > "$run/reopen.log" 2>&1;then
      tail -150 "$run/reopen.log"; exit 1
    fi
    grep -Fx "NEXUS42_MAINT_REOPEN layout=$layout mode=$mode nonce=$MINEFLUX_NEXUS42_MAINT_NONCE" "$world/MAINT-REOPEN"
    python3 "$HERE/world_witness.py" compare "$src" "$world" "$layout" "$run" "$mode" reopen
    if [[ "$mode" == control ]];then control_run="$run";else freeze_run="$run";fi
  done
  python3 "$HERE/paired_diff.py" "$control_run" "$freeze_run" "$OUT/paired-$layout.json"
done
printf '%s\n' 'NEXUS42_MAINT_MATRIX_PASS 2 layouts x 2 isolated runs x 2 new native JVMs; scope limited to actual instrumented call paths; NO ACTIVATION'
