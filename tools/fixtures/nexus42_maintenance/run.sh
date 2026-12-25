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
# The existing workflow has an exact historical staging worktree. Import only the pinned oracle bytes.
STAGE="$(git -C "$W40" rev-parse --show-toplevel)"
[[ "$(git -C "$W41" rev-parse --show-toplevel)" == "$STAGE" && "$(git -C "$STAGE" rev-parse HEAD)" == bade9a55c2094cd6e631218a58c297f440b3e143 ]]
export MINEFLUX_MAINT_ORACLE="$STAGE/tools/fixtures/nexus42_stage/anvil_oracle.py"
[[ "$(sha256sum < "$MINEFLUX_MAINT_ORACLE" | cut -d' ' -f1)" == 0cc93f8cbdeee467db2b6d0df8c616223a641060d0127cc635a3aa0023bc3f6d ]]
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
    active_nonce="$MINEFLUX_NEXUS42_MAINT_NONCE"
    idle="$(mktemp -d "$OUT/nexus42-maint-idle-XXXXXX")"; idle_world="$idle/nexus42-maint-world"
    idle_nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
    [[ "$idle_nonce" != "$active_nonce" ]]
    python3 "$HERE/world_witness.py" copy "$src" "$idle_world" "$layout" "$idle"
    printf '%s\n%s\n%s\n' "$idle_nonce" "$layout" passive > "$idle_world/maint.guard"
    for f in src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md;do
      test -z "$(find "$BASE/$f" -type l -print -quit)"
      cp -a "$BASE/$f" "$project/"
    done
    printf 'NEXUS42-MAINT-QA\n' > "$project/maint-overlay.guard"
    python3 "$HERE/prepare_overlay.py" "$project"
    for phase in exercise reopen;do
      log=server.log; cap=2400; marker=MAINT-PASS; label=NEXUS42_MAINT_PASS
      if [[ "$phase" == reopen ]];then log=reopen.log; cap=1800; marker=MAINT-REOPEN; label=NEXUS42_MAINT_REOPEN; fi
      for side in probe idle;do
        if [[ "$side" == probe ]];then
          r="$run";w="$world";m="$mode";n="$active_nonce";ph="$phase"
        else
          r="$idle";w="$idle_world";m=passive;n="$idle_nonce";ph="idle-$phase"
          # One independent no-command JVM reproduces the exact observed window of the immediately preceding tested JVM.
          # Write once. The oracle binds both independent UUIDs, layout, history, phase, start/end and persisted clocks.
          (set -o noclobber; printf '%s\n%s\n%s\n%s\n' "$n" "$phase" "$active_nonce" "$(sed -n '5p' "$world/MAINT-CLOCK-$phase")" > "$w/MAINT-GOAL-$phase")
        fi
        export MINEFLUX_NEXUS42_MAINT_WORLD="$w" MINEFLUX_NEXUS42_MAINT_MODE="$m" MINEFLUX_NEXUS42_MAINT_NONCE="$n" MINEFLUX_NEXUS42_MAINT_PHASE="$ph"
        if ! (cd "$project"; if [[ -n "${GRADLE_BIN:-}" ]];then timeout "$cap" "$GRADLE_BIN" "${args[@]}" runNexus42MaintenanceSmoke;else timeout "$cap" bash ./gradlew "${args[@]}" runNexus42MaintenanceSmoke;fi) > "$r/$log" 2>&1;then
          tail -150 "$r/$log"; exit 1
        fi
        grep -Fx "$label layout=$layout mode=$m nonce=$n" "$w/$marker"
        if [[ "$side/$phase" == probe/exercise ]];then grep -F 'NEXUS42_MAINT_COUNTS' "$r/$log";fi
        python3 "$HERE/world_witness.py" record "$src" "$w" "$layout" "$r" "$m" "$phase"
      done
      python3 "$HERE/world_witness.py" compare "$src" "$world" "$layout" "$run" "$mode" "$phase" "$idle"
    done
    if [[ "$mode" == control ]];then control_run="$run";else freeze_run="$run";fi
  done
  python3 "$HERE/paired_diff.py" "$control_run" "$freeze_run" "$OUT/paired-$layout.json"
done
printf '%s\n' 'NEXUS42_MAINT_MATRIX_PASS 2 layouts x 2 modes x 2 phases, each paired with an independent passive native JVM (16 total); scope limited to actual instrumented call paths; NO ACTIVATION'
