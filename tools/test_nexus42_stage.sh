#!/usr/bin/env bash
# Actual QA-only staging runtime, console permission, offline backup, interrupted
# partial sector, actual HOLD on foreign chest, completion and read-only reopen.
# Does NOT activate the reconstructed Nexus or validate any live new services.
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
backend="$ROOT/src/main/java/br/com/mineflux"; test -f "$backend/hub/rebuild/Nexus42StagingRuntime.java";test -f "$backend/core/world/Nexus42Backup.java"
grep -Fq 'Nexus42StagingRuntime.register' "$backend/MineFlux.java" || { echo 'BLOCKED: runtime registration absent; do not fake' >&2;exit 2; }
fix="$ROOT/tools/fixtures/nexus42_stage";mkdir -p "$ROOT/build";scratch="$(mktemp -d "$ROOT/build/nexus42-stage-XXXXXX")";project="$scratch/candidate";world="$scratch/nexus42-stage-world";mkdir "$project";cp -a "$SRC" "$world"
for f in src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md;do cp -a "$ROOT/$f" "$project/";done
printf MINEFLUX_NEXUS42_STAGE_QA > "$project/stage-overlay.guard"
python3 "$fix/prepare_overlay.py" "$project" "$fix/NexusStagingSmoke.java"
export MINEFLUX_NEXUS42_STAGE_NONCE="$(python3 -c 'import uuid;print(uuid.uuid4())')";printf '%s\n' "$MINEFLUX_NEXUS42_STAGE_NONCE" > "$world/stage.guard"
python3 "$fix/legacy_hashes.py" "$world" seed
args=(--max-workers 2);if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
run_server(){ local ph="$1" w="$2" log="$3"
 (cd "$project";export MINEFLUX_NEXUS42_STAGE_PHASE="$ph" MINEFLUX_NEXUS42_STAGE_WORLD="$w"
  if [[ -n "${GRADLE_BIN:-}" ]];then timeout 7200 "$GRADLE_BIN" "${args[@]}" runNexus42StagingSmoke;else timeout 7200 bash ./gradlew "${args[@]}" runNexus42StagingSmoke;fi) > "$log" 2>&1 || { tail -160 "$log";exit 1; }
 grep -Fx "NEXUS42_STAGE_OK phase=$ph nonce=$MINEFLUX_NEXUS42_STAGE_NONCE" "$w/STAGE-$ph"
 grep -Fc NEXUS42_STAGE_CHECK_OK "$log"
}
run(){ local ph="$1" w="$2" log="$3"
 run_server "$ph" "$w" "$log"
 python3 "$fix/legacy_hashes.py" "$w" compare "$ph"
 python3 "$fix/legacy_hashes.py" "$w" verify-backup "$consent"
}
# Clone the same original closed fixture before either candidate JVM. The control
# starts no migration command, but waits the exact denied tick count and saves/halt identically.
control="$(mktemp -d "$ROOT/build/nexus42-stage-control-XXXXXX")";cp -a "$world" "$control/nexus42-stage-world"
run_server denied "$world" "$scratch/denied.log"
cp "$world/STAGE-TICKS-denied" "$control/nexus42-stage-world/CONTROL_TARGET_TICKS"
run_server control "$control/nexus42-stage-world" "$control/control.log"
test "$(cat "$world/STAGE-TICKS-denied")" = "$(cat "$control/nexus42-stage-world/STAGE-TICKS-control")"
# Always emit BOTH semantic diffs even if one is substantive/unclassified; do not rebaseline.
status=0
python3 "$fix/legacy_hashes.py" "$control/nexus42-stage-world" compare control || status=1
python3 "$fix/legacy_hashes.py" "$world" compare denied "$control/nexus42-stage-world/stage-legacy-diff-control.json" || status=1
[[ "$status" == 0 ]] || { echo 'Legacy preservation gate failed; compare matched-control and denied semantic diagnostics' >&2;exit 1; }
grep -Fq 'MineFlux Nexus42 HOLD:' "$scratch/denied.log" # actual runtime rejected missing backup, not merely an unfinished job
# Genuine offline CLI. Same Java 21 source as candidate, no mock backup flags.
java_bin="${JAVA_BIN:-java}"
"$java_bin" "$backend/core/world/Nexus42Backup.java" create "$world/world" > "$scratch/backup-create.log"
"$java_bin" "$backend/core/world/Nexus42Backup.java" verify "$world/world" > "$scratch/backup-verify.log"
cmp "$scratch/backup-create.log" "$scratch/backup-verify.log"
read -r tag world_id consent MINEFLUX_NEXUS42_STAGE_BACKUP nfiles nbytes < "$scratch/backup-create.log"
[[ "$tag" == BACKUP_VERIFIED && "$MINEFLUX_NEXUS42_STAGE_BACKUP" =~ ^[0-9a-f]{64}$ && "$nfiles" -gt 10 && "$nbytes" -gt 0 ]]
export MINEFLUX_NEXUS42_STAGE_BACKUP
python3 "$fix/legacy_hashes.py" "$world" backup "$consent"
# Negative verified-copy test: tamper only a clone's backup snapshot, never the original.
bad="$(mktemp -d "$ROOT/build/nexus42-stage-bad-backup-XXXXXX")";cp -a "$world" "$bad/nexus42-stage-world"
backup_copy="$bad/nexus42-stage-world/.mineflux-nexus42-backups/world-$consent/level.dat"
test -f "$backup_copy";printf 'qa-tampered-copy' >> "$backup_copy"
if "$java_bin" "$backend/core/world/Nexus42Backup.java" verify "$bad/nexus42-stage-world/world" > "$bad/tampered-cli.log" 2>&1;then echo 'tampered backup accepted' >&2;exit 1;fi
run tampered "$bad/nexus42-stage-world" "$bad/tampered.log"
grep -Fq 'MineFlux Nexus42 HOLD:' "$bad/tampered.log"
run partial "$world" "$scratch/partial.log"
grep -Fq 'console/empty server and one staging job only' "$scratch/partial.log" # actual busy rejection
# Clone the real partial checkpoint and backup, isolated negative fixture; do not change original.
foreign="$(mktemp -d "$ROOT/build/nexus42-stage-foreign-XXXXXX")";cp -a "$world" "$foreign/nexus42-stage-world"
# Backup lives next to world's actual save folder (not project folder), so cp above copies it.
run foreign "$foreign/nexus42-stage-world" "$foreign/foreign.log"
run resume "$world" "$scratch/resume.log"
run reopen "$world" "$scratch/reopen.log"
printf 'NEXUS42_STAGING_RUNTIME_PASS path=%s; GEOMETRY READY is inactive, no activation/gameplay proof\n' "$scratch"
