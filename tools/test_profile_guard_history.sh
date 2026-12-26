#!/usr/bin/env bash
# Actual old writer/codec from exact tag source, then candidate on same copied world. No original user saves.
set -euo pipefail
cd "$(dirname "$0")/.."; root="$PWD"; mkdir -p build
scratch=$(mktemp -d "$root/build/profile-history-XXXXXX"); paths=(src gradle gradlew gradle.properties build.gradle settings.gradle CHANGELOG.md)
args=(--no-daemon --max-workers 2); [[ "${MINEFLUX_QA_OFFLINE:-0}" != 1 ]] || args+=(--offline)
prep(){
  local project="$1"; cp src/test/java/br/com/mineflux/player/ProfileEndgameFixture.java tools/fixtures/profile_guard/ProfileHistorySmoke.java "$project/src/main/java/br/com/mineflux/player/"
  python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
main=p/'src/main/java/br/com/mineflux/MineFlux.java';text=main.read_text();needle='        HubEvents.register(NeoForge.EVENT_BUS);';assert text.count(needle)==1
main.write_text(text.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.player.ProfileHistorySmoke::start);'))
with (p/'build.gradle').open('a') as f:
 f.write('''\nneoForge.runs.create("historicalProfile") { server(); gameDirectory = project.file("historical-guard-world"); programArgument "--nogui"; jvmArgument "-Xmx2G" }\n''')
PY
}
boot(){ local project="$1" stage="$2" sha="$3" world="$1/historical-guard-world"
  printf '%s\n%s\n' "$stage" "$sha" > "$world/historic.fixture"
  (cd "$project" && timeout 1200 "${GRADLE_BIN:-./gradlew}" "${args[@]}" runHistoricalProfile) > "$scratch/$sha-$stage.log" 2>&1 || { tail -65 "$scratch/$sha-$stage.log"; return 1; }
  grep -qx "$sha $stage" "$world/PASS-$stage" || { tail -85 "$scratch/$sha-$stage.log"; return 1; }
  printf 'HISTORIC_PROFILE_OK %s %s\n' "$sha" "$stage"
}
for pair in v0.48.1:4ab26068fe6efcd722e144c211ce0fc35ba908d1 v0.55.0:2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29 v0.55.1:1d2ca5a8d9ed93bb4997da77f9715ba7fe0226d9; do
  tag=${pair%:*}; ref=${pair#*:}; test "$(git rev-parse "$tag^{commit}")" = "$ref"
  old="$scratch/$tag"; next="$scratch/$tag-candidate"; mkdir "$old" "$next"
  if [[ -n "${MF_PROFILE_SOURCE_CACHE:-}" ]]; then
    python3 - "$ref" "$old" "$MF_PROFILE_SOURCE_CACHE/$ref.tar.gz" "${paths[@]}" <<'PY'
import sys,tarfile,hashlib,subprocess
from pathlib import Path
ref,out,archive,*paths=sys.argv[1:]; raw=subprocess.check_output(['git','ls-tree','-r','-z',ref,'--',*paths])
expected={path.decode():(mode.decode(),digest.decode()) for row in raw.split(b'\x00') if row for header,path in [row.split(b'\t',1)] for mode,typ,digest in [header.split()] if typ==b'blob'}
with tarfile.open(archive) as tar:
 for item in tar:
  if not item.isfile():continue
  name=item.name; name=name.split('/',1)[-1] if name.startswith('Mineflux-V.0-') else name
  if name not in expected:continue
  mode,blob=expected.pop(name); data=tar.extractfile(item).read()
  assert hashlib.sha1(f'blob {len(data)}\0'.encode()+data).hexdigest()==blob,name
  target=Path(out,name);target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data);target.chmod(0o755 if mode=='100755' else 0o644)
assert not expected, list(expected)[:8]
PY
  else
    git archive "$ref" "${paths[@]}" | tar -x -C "$old"
  fi
  cp -a "${paths[@]}" "$next"; prep "$old"; prep "$next"
  w="$old/historical-guard-world";mkdir "$w";printf 'eula=true\n' > "$w/eula.txt"
  printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$w/server.properties"
  boot "$old" seed "$ref"
  cp -a "$w" "$next/historical-guard-world"; boot "$next" candidate "$ref"; boot "$next" reopen "$ref"
done
