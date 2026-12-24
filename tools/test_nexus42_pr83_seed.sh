#!/usr/bin/env bash
# REVIEWED UNRELEASED PR source only. No tag substitution or historical compatibility claim.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
PIN=0f2f593e5c99920244ee2a6b547196b684d25924
[[ "$(git -C "$ROOT" rev-parse "$PIN^{commit}")" == "$PIN" ]]
git -C "$ROOT" merge-base --is-ancestor "$PIN" HEAD
fix="$ROOT/tools/fixtures/nexus42_legacy";mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/nexus42-legacy-41-pr83-seed-XXXXXX")";seed="$scratch/seed";world="$scratch/nexus-42-legacy-world";mkdir "$seed" "$world"
git -C "$ROOT" archive "$PIN" src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md | tar xf - -C "$seed"
grep -qx 'mod_version=0.55.0' "$seed/gradle.properties"
printf MINEFLUX_NEXUS42_LEGACY_OVERLAY > "$seed/overlay.guard"
python3 "$fix/prepare_overlay.py" "$seed" "$fix/NexusLegacySmoke.java"
nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf '%s\n41\n%s\n' "$PIN" "$nonce" > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'spawn-protection=0' 'max-tick-time=-1' 'level-name=world' > "$world/server.properties"
export MINEFLUX_NEXUS42_WORLD="$world" MINEFLUX_NEXUS42_BASE="$PIN" MINEFLUX_NEXUS42_LAYOUT=41 MINEFLUX_NEXUS42_NONCE="$nonce" MINEFLUX_NEXUS42_PHASE=seed
args=(--max-workers 2);if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
(cd "$seed"; if [[ -n "${GRADLE_BIN:-}" ]];then timeout 2400 "$GRADLE_BIN" "${args[@]}" runLegacyNexus42Smoke;else timeout 2400 bash ./gradlew "${args[@]}" runLegacyNexus42Smoke;fi) > "$scratch/seed.log" 2>&1 || { tail -160 "$scratch/seed.log";exit 1; }
grep -Fx "NEXUS42_LEGACY_OK layout=41 phase=seed old=$PIN nonce=$nonce" "$world/PASSED-seed"
python3 "$fix/audit_entities.py" "$world" seed
printf '%s\n' "$PIN" > "$world/REVIEWED_PR83_SEED_ONLY"
echo "NEXUS42_PR83_SEED_ONLY_PATH=$world"
