#!/usr/bin/env bash
# Historical 40 and 41 saves, each 0.55 -> candidate -> abrupt restart candidate.
# Real dedicated NeoForge source overlays in separate disposable copies, not a
# claim that the exact distributed JAR or graphical/human client was played.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
OLD="${MINEFLUX_NEXUS42_BASE_SHA:-}"
if [[ ! "$OLD" =~ ^[0-9a-f]{40}$ ]]; then
  echo 'MINEFLUX_NEXUS42_BASE_SHA must be exact verified official 0.55.0 source SHA' >&2; exit 2
fi
gitdir="${MINEFLUX_NEXUS42_GIT:-$ROOT}"
test "$(git -C "$gitdir" rev-parse "$OLD^{commit}")" = "$OLD"
test "$(git -C "$gitdir" rev-parse 'refs/tags/v0.55.0^{commit}')" = "$OLD"
# Refuse pretending an unchanged old source passes as a new reconstruction.
test -f "$ROOT/src/main/resources/data/mineflux/dimension/nexus_v2.json"
# mines_v2 remains a disposable pilot dimension, not a registered product requirement.
test -f "$ROOT/src/main/java/br/com/mineflux/core/NexusRaizes42.java"
fix="$ROOT/tools/fixtures/nexus42_legacy"
for f in NexusLegacySmoke.java prepare_overlay.py audit_entities.py; do test -f "$fix/$f"; done
mkdir -p "$ROOT/build"
for layout in 40 41; do
  scratch="$(mktemp -d "$ROOT/build/nexus42-legacy-$layout-XXXXXX")"
  world="$scratch/nexus-42-legacy-world"
  mkdir -p "$world" "$scratch/seed" "$scratch/candidate"
  files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
  git -C "$gitdir" archive "$OLD" "${files[@]}" | tar xf - -C "$scratch/seed"
  grep -qx 'mod_version=0.55.0' "$scratch/seed/gradle.properties"
  for f in "${files[@]}"; do cp -a "$ROOT/$f" "$scratch/candidate/"; done
  # Legacy masks cannot be silently replaced by a new generator.
  for rev in 40 41; do
    cmp "$scratch/seed/src/main/resources/mineflux/maps/nexus-v$rev.b64" "$scratch/candidate/src/main/resources/mineflux/maps/nexus-v$rev.b64"
  done
  for pr in seed candidate; do
    printf MINEFLUX_NEXUS42_LEGACY_OVERLAY > "$scratch/$pr/overlay.guard"
    python3 "$fix/prepare_overlay.py" "$scratch/$pr" "$fix/NexusLegacySmoke.java"
  done
  nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
  printf '%s\n' "$OLD" "$layout" "$nonce" > "$world/disposable.guard"
  printf 'eula=true\n' > "$world/eula.txt"
  printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'spawn-protection=0' 'max-tick-time=-1' 'level-name=world' > "$world/server.properties"
  export MINEFLUX_NEXUS42_WORLD="$world" MINEFLUX_NEXUS42_BASE="$OLD" MINEFLUX_NEXUS42_LAYOUT="$layout" MINEFLUX_NEXUS42_NONCE="$nonce"
  args=(--max-workers 2)
  if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
  for phase in seed verify reopen; do
    pr=candidate;[[ "$phase" != seed ]] || pr=seed
    (
      cd "$scratch/$pr";export MINEFLUX_NEXUS42_PHASE="$phase"
      if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 2400 "$GRADLE_BIN" "${args[@]}" runLegacyNexus42Smoke
      else timeout 2400 bash ./gradlew "${args[@]}" runLegacyNexus42Smoke;fi
    ) > "$scratch/$phase.log" 2>&1 || { tail -160 "$scratch/$phase.log"; exit 1; }
    grep -Fx "NEXUS42_LEGACY_OK layout=$layout phase=$phase old=$OLD nonce=$nonce" "$world/PASSED-$phase"
    grep -F 'NEXUS42_LEGACY_CHECK_OK' "$scratch/$phase.log"
    python3 "$fix/audit_entities.py" "$world" "$phase"
  done
  if [[ "$(cat "$world/legacy-service-mode")" != ACTIVE ]]; then
    echo "NEXUS42_LEGACY_FALLBACK_SAFE_ONLY layout=$layout; no complete compatibility acceptance"
    [[ "${MINEFLUX_NEXUS42_DIAGNOSTIC_FALLBACK:-}" == 1 ]] || exit 1
  else
    echo "NEXUS42_LEGACY_UPGRADE_OK layout=$layout exact_old=$OLD nonce=$nonce"
  fi
done
