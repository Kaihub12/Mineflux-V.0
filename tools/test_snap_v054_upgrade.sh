#!/usr/bin/env bash
# Pinned internally verified 0.54 -> candidate 0.55 -> same 0.55 restart. Disposable worlds only.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
pin="$ROOT/tools/qa_054_release_sha"
[[ -f "$pin" ]] || { echo 'Missing verified tools/qa_054_release_sha; no fallback' >&2; exit 2; }
OLD="$(cat "$pin")"
[[ "$OLD" =~ ^[0-9a-f]{40}$ ]] || { echo 'Full verified internal 0.54 commit required' >&2; exit 2; }
grep -Eq '^mod_version=0\.55\.(0|1)$' "$ROOT/gradle.properties"
gitdir="${MINEFLUX_054_GIT:-$ROOT}"
# The 0.54 gate is an internal verified checkpoint, never a public release.
# CI fetch-depth: 0 must include this exact QA tag. Never infer a pin from main.
TAG='refs/tags/qa/mineflux-0.54.0-verified^{commit}'
[[ "$(git -C "$gitdir" rev-parse --verify "$TAG" 2>/dev/null)" == "$OLD" ]] || { echo 'Verified internal 0.54 tag missing or pin differs' >&2; exit 2; }
[[ "$(git -C "$gitdir" rev-parse --verify "$OLD^{commit}")" == "$OLD" ]]
# The official CI checkout must actually descend from the verified checkpoint.
# An external historical checkout remains supported for offline archive-only testing.
if [[ "$gitdir" == "$ROOT" || "${GITHUB_ACTIONS:-}" == true ]]; then
    git -C "$ROOT" merge-base --is-ancestor "$OLD" HEAD || { echo '0.55 checkout is not descended from the verified 0.54 checkpoint' >&2; exit 2; }
fi
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/snap-direct-054-055-XXXXXX")"
seed="$scratch/snap-wave-historical/project"; upgrade="$scratch/upgrade"
world="$seed/snap-wave-world"
mkdir -p "$seed" "$upgrade" "$world"
files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
git -C "$gitdir" archive "$OLD" "${files[@]}" tools/fixtures/estalo/SnapWaveSmoke.java tools/fixtures/estalo/prepare_snap_fixture.py | tar xf - -C "$seed"
for f in "${files[@]}"; do cp -a "$ROOT/$f" "$upgrade/"; done
grep -qx 'mod_version=0.54.0' "$seed/gradle.properties"
for d in sanctuary trial; do
    diff -qr "$seed/src/main/resources/data/mineflux/$d" "$upgrade/src/main/resources/data/mineflux/$d"
done
nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf '%s\n' "$OLD" "$nonce" > "$world/direct-upgrade.guard"
printf 'MINEFLUX_SNAP_QA_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' 'level-name=world' > "$world/server.properties"
sha256sum "$seed/tools/fixtures/estalo/SnapWaveSmoke.java" "$seed/tools/fixtures/estalo/prepare_snap_fixture.py" > "$scratch/historical-oracle.sha256"
# Use the previous RELEASE's own fixture/overlay, preserving every original assertion.
cp "$seed/tools/fixtures/estalo/SnapWaveSmoke.java" "$seed/src/main/java/br/com/mineflux/mine/"
python3 "$seed/tools/fixtures/estalo/prepare_snap_fixture.py" "$seed"
python3 "$ROOT/tools/fixtures/snap_direct_upgrade/prepare.py" "$seed" "$upgrade" "$ROOT/tools/fixtures/snap_direct_upgrade"
export MINEFLUX_SNAP_DIRECT_WORLD="$world" MINEFLUX_SNAP_DIRECT_OLD="$OLD" MINEFLUX_SNAP_DIRECT_NONCE="$nonce"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for phase in 1 2 3; do
    pr="$upgrade"; task=runSnapDirectUpgrade
    if [[ "$phase" == 1 ]]; then pr="$seed"; task=runSnapWaveSmoke; fi
    (
        cd "$pr"
        export MINEFLUX_SNAP_DIRECT_PHASE="$phase"
        if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 1800 "$GRADLE_BIN" "${args[@]}" "$task"
        else timeout 1800 bash ./gradlew "${args[@]}" "$task"; fi
    ) > "$scratch/phase-$phase.log" 2>&1 || { tail -180 "$scratch/phase-$phase.log"; exit 1; }
    grep -Fx "SNAP_DIRECT_054_055_OK phase=$phase old=$OLD nonce=$nonce" "$world/DIRECT-PASSED-$phase"
    grep -F 'SNAP_DIRECT_CHECK_OK' "$scratch/phase-$phase.log"
    if [[ "$phase" == 1 ]]; then
        grep -Fx 'SNAP_SERVER_OK actual action8; accepted/removal; veto/zero/Mind exclusion; full bag; cancel; two synthetic participants' "$world/PASSED"
        grep -E 'SNAP_SERVER_TOTAL_CHECKS [0-9]+' "$scratch/phase-1.log"
        if grep -q 'SNAP_SERVER_FAILED' "$scratch/phase-1.log"; then exit 1; fi
    fi
done
echo "SNAP_MIGRATION_054_055_DIRECT_OK old=$OLD nonce=$nonce world=$world"
