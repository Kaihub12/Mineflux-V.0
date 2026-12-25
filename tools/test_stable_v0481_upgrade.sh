#!/usr/bin/env bash
# Exact last stable updater baseline -> merged 0.55 -> reopen. Only disposable worlds.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
OLD=4ab26068fe6efcd722e144c211ce0fc35ba908d1
gitdir="${MINEFLUX_0481_GIT:-$ROOT}"
grep -Eq '^mod_version=0\.55\.(0|1)$' "$ROOT/gradle.properties"
[[ "$(git -C "$gitdir" rev-parse --verify 'refs/tags/v0.48.1^{commit}' 2>/dev/null)" == "$OLD" ]] || { echo 'The verified historical stable v0.48.1 tag must match the pinned commit' >&2; exit 2; }
[[ "$(git -C "$gitdir" rev-parse --verify "$OLD^{commit}")" == "$OLD" ]]
if [[ "$gitdir" == "$ROOT" || "${GITHUB_ACTIONS:-}" == true ]]; then
    git -C "$ROOT" merge-base --is-ancestor "$OLD" HEAD
fi
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/stable-direct-0481-055-XXXXXX")"
world="$scratch/stable-upgrade-world"; mkdir -p "$world" "$scratch/seed" "$scratch/upgrade"
files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
git -C "$gitdir" archive "$OLD" "${files[@]}" | tar xf - -C "$scratch/seed"
for f in "${files[@]}"; do cp -a "$ROOT/$f" "$scratch/upgrade/"; done
grep -qx 'mod_version=0.48.1' "$scratch/seed/gradle.properties"
nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf '%s\n' "$OLD" "$nonce" > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' 'level-name=world' > "$world/server.properties"
for rev in seed upgrade; do
    printf 'MINEFLUX_STABLE_0481_055_OVERLAY' > "$scratch/$rev/overlay.guard"
    python3 "$ROOT/tools/fixtures/stable_upgrade/prepare.py" "$scratch/$rev" "$ROOT/tools/fixtures/stable_upgrade/StableUpgradeSmoke.java"
done
export MINEFLUX_STABLE_UPGRADE_WORLD="$world" MINEFLUX_STABLE_UPGRADE_NONCE="$nonce"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for phase in seed upgrade reopen; do
    pr="$scratch/upgrade"; [[ "$phase" != seed ]] || pr="$scratch/seed"
    (
        cd "$pr"
        export MINEFLUX_STABLE_UPGRADE_PHASE="$phase"
        if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 1200 "$GRADLE_BIN" "${args[@]}" runStableVersionUpgrade
        else timeout 1200 bash ./gradlew "${args[@]}" runStableVersionUpgrade; fi
    ) > "$scratch/$phase.log" 2>&1 || { tail -180 "$scratch/$phase.log"; exit 1; }
    grep -Fx "STABLE_UPGRADE_0481_055_OK phase=$phase old=$OLD nonce=$nonce" "$world/PASSED-$phase"
    grep -F 'STABLE_UPGRADE_CHECK_OK' "$scratch/$phase.log"
done
echo "STABLE_MIGRATION_0481_055_OK old=$OLD nonce=$nonce world=$world"
