#!/usr/bin/env bash
# Official pinned 0.53 -> candidate 0.54 -> same 0.54 world restart. No user world.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
OLD="${MINEFLUX_053_SHA:-}"
if [[ ! "$OLD" =~ ^[0-9a-f]{40}$ ]]; then
    echo 'MINEFLUX_053_SHA must be the full official 0.53.0 commit SHA, verified by the caller after merge/release; no implicit main or candidate fallback.' >&2
    exit 2
fi
grep -Eqx 'mod_version=0\.(54\.0|55\.[01])' "$ROOT/gradle.properties"
FIXTURE="$ROOT/tools/fixtures/trial_direct_upgrade"
test -f "$FIXTURE/DirectTrialUpgradeWitness.java"
test -f "$FIXTURE/prepare_overlay.py"
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/trial-direct-053-054-XXXXXX")"
world="$scratch/infinity-trial-world"
mkdir -p "$world" "$scratch/seed" "$scratch/upgrade"
gitdir="${MINEFLUX_053_GIT:-$ROOT}"
if ! git -C "$gitdir" cat-file -e "$OLD^{commit}" 2>/dev/null; then
    if [[ -n "${MINEFLUX_053_GIT:-}" ]]; then echo "Exact old object unavailable in MINEFLUX_053_GIT" >&2; exit 1; fi
    git init -q "$scratch/history"; gitdir="$scratch/history"
    git -C "$gitdir" fetch --no-tags --depth=1 https://github.com/Kaihub12/Mineflux-V.0.git "$OLD"
fi
[[ "$(git -C "$gitdir" rev-parse "$OLD^{commit}")" == "$OLD" ]]
files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
git -C "$gitdir" archive "$OLD" "${files[@]}" tools/fixtures/infinitytrial/TrialLifecycleSmoke.java | tar xf - -C "$scratch/seed"
for f in "${files[@]}"; do cp -a "$ROOT/$f" "$scratch/upgrade/"; done
grep -qx 'mod_version=0.53.0' "$scratch/seed/gradle.properties"
# 0.54 Estalo must not silently redesign the two approved managed worlds.
for district in sanctuary trial; do
    diff -qr "$scratch/seed/src/main/resources/data/mineflux/$district" "$scratch/upgrade/src/main/resources/data/mineflux/$district"
done
historical="$scratch/seed/tools/fixtures/infinitytrial/TrialLifecycleSmoke.java"
sha256sum "$historical" > "$scratch/historical-oracle.sha256"
for rev in seed upgrade; do
    printf 'MINEFLUX_DIRECT_053_054_OVERLAY' > "$scratch/$rev/overlay.guard"
    python3 "$FIXTURE/prepare_overlay.py" "$historical" "$scratch/$rev" "$FIXTURE/DirectTrialUpgradeWitness.java"
done
nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf 'MINEFLUX_INFINITY_TRIAL_DISPOSABLE' > "$world/disposable.guard"
printf '%s\n' "$OLD" "$nonce" > "$world/direct-upgrade.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' 'level-name=world' > "$world/server.properties"
export MINEFLUX_TRIAL_DIRECT_WORLD="$world" MINEFLUX_TRIAL_DIRECT_OLD="$OLD" MINEFLUX_TRIAL_DIRECT_NONCE="$nonce"
echo "Direct migration: immutable old $OLD, candidate $(grep -Ex 'mod_version=0\.(54\.0|55\.[01])' "$scratch/upgrade/gradle.properties"), ephemeral world $world"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for phase in 1 2 3; do
    pr="$scratch/upgrade"; [[ "$phase" != 1 ]] || pr="$scratch/seed"
    marker='INFINITY_TRIAL_LIFECYCLE_OK two routes and replay/lifecycle'
    [[ "$phase" == 1 ]] || marker='INFINITY_TRIAL_REOPEN_OK preserved proofs and safe interrupted return'
    [[ "$phase" != 3 ]] || marker='INFINITY_TRIAL_CANDIDATE_REOPEN_OK same actual safe world and proofs'
    (
        cd "$pr"
        export MINEFLUX_INFINITY_TRIAL_PHASE="$phase"
        if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 2400 "$GRADLE_BIN" "${args[@]}" runDirectTrialVersionUpgrade
        else timeout 2400 bash ./gradlew "${args[@]}" runDirectTrialVersionUpgrade; fi
    ) > "$scratch/phase-$phase.log" 2>&1 || { tail -160 "$scratch/phase-$phase.log"; exit 1; }
    grep -Fx "$marker" "$world/PASSED-$phase"
    grep -Fx "TRIAL_DIRECT_053_054_OK phase=$phase old=$OLD nonce=$nonce" "$world/DIRECT-PASSED-$phase"
    grep -F 'TRIAL_DIRECT_CHECK_OK' "$scratch/phase-$phase.log"
done
echo "TRIAL_MIGRATION_053_054_DIRECT_OK old=$OLD nonce=$nonce world=$world"
