#!/usr/bin/env bash
# Exercise real adapters in a cloned *disposable* successfully reopened old 40/41 fixture.
# This is NOT the production authority/migration/backup gate.
set -euo pipefail
ROOT="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
SRC="$(cd "${2:?pass successful disposable legacy fixture world path}" && pwd)"
[[ "$SRC" == */nexus42-legacy-*/nexus-42-legacy-world && -f "$SRC/disposable.guard" && -f "$SRC/PASSED-seed" ]]
python3 - "$SRC" <<'PY'
import pathlib,sys,uuid,re,os
p=pathlib.Path(sys.argv[1]);s=(p/'disposable.guard').read_text().splitlines();assert len(s)==3 and re.fullmatch('[0-9a-f]{40}',s[0]) and s[1] in ('40','41');uuid.UUID(s[2]);
if os.environ.get('MINEFLUX_NEXUS42_PR83_SEED')=='1':
    assert s[0]=='0f2f593e5c99920244ee2a6b547196b684d25924' and s[1]=='41'
    assert (p/'REVIEWED_PR83_SEED_ONLY').read_text()==s[0]+'\n' and not (p/'PASSED-verify').exists() and not (p/'PASSED-reopen').exists()
    phases=('seed',);print('PR83_UNRELEASED_SEED_ONLY; NO HISTORICAL RELEASE COMPATIBILITY CLAIM')
else:
    assert (p/'legacy-service-mode').read_text()=='ACTIVE'
    phases=('seed','verify','reopen')
for phase in phases:assert (p/f'PASSED-{phase}').read_text()==f'NEXUS42_LEGACY_OK layout={s[1]} phase={phase} old={s[0]} nonce={s[2]}\n'
assert not any(f.is_symlink() for f in p.rglob('*'))
PY
for f in \
 src/main/java/br/com/mineflux/hub/rebuild/Nexus42GeometryAdapter.java \
 src/main/java/br/com/mineflux/core/world/DiscoveryMigrationLedger.java; do test -f "$ROOT/$f"; done
fix="$ROOT/tools/fixtures/nexus42_adapters";mkdir -p "$ROOT/build";scratch="$(mktemp -d "$ROOT/build/nexus42-adapters-XXXXXX")";project="$scratch/candidate";world="$scratch/nexus42-adapters-world";mkdir -p "$project"
cp -a "$SRC" "$world"
for f in src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md; do cp -a "$ROOT/$f" "$project/"; done
printf MINEFLUX_NEXUS42_ADAPTER_ONLY > "$project/adapter-overlay.guard"
python3 "$fix/prepare_overlay.py" "$project" "$fix/NexusAdaptersSmoke.java"
export MINEFLUX_NEXUS42_ADAPTER_WORLD="$world" MINEFLUX_NEXUS42_ADAPTER_NONCE="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf '%s\n' "$MINEFLUX_NEXUS42_ADAPTER_NONCE" > "$world/adapter.guard"
args=(--max-workers 2);if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
for phase in write resume reopen; do
  (cd "$project"; export MINEFLUX_NEXUS42_ADAPTER_PHASE="$phase"
   if [[ -n "${GRADLE_BIN:-}" ]];then timeout 2400 "$GRADLE_BIN" "${args[@]}" runNexus42AdaptersSmoke;else timeout 2400 bash ./gradlew "${args[@]}" runNexus42AdaptersSmoke;fi) > "$scratch/$phase.log" 2>&1 || { tail -120 "$scratch/$phase.log";exit 1; }
  grep -Fx "NEXUS42_ADAPTER_OK phase=$phase nonce=$MINEFLUX_NEXUS42_ADAPTER_NONCE" "$world/ADAPTER-$phase"
  grep -Fc NEXUS42_ADAPTER_CHECK_OK "$scratch/$phase.log"
done
printf 'NEXUS42_ADAPTER_ONLY_PASS path=%s; production opt-in NOT tested\n' "$scratch"
