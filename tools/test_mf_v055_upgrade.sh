#!/usr/bin/env bash
# Actual published 0.55.0 JAR -> candidate 0.55.1 JAR -> reopen, same disposable world.
# A distinct test-only mod is compiled; no MineFlux source overlay or JAR rebuild.
set -euo pipefail
root="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
cd "$root"
old=2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29
oldhash=1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010
oldsumhash=703303cadef819cd9ad7c9f04443313c6cedd005283d063ee88cc60d24b55290
oldsize=10338080
repo=Kaihub12/Mineflux-V.0
head="$(git rev-parse HEAD)"
[[ "$head" =~ ^[0-9a-f]{40}$ && "$head" != "$old" ]]
test "$(cat tools/qa_055_release_sha)" = "$old"
test "$head" = "$GITHUB_SHA"
grep -qx 'mod_version=0.55.1' gradle.properties
grep -qx 'neo_version=21.1.244' gradle.properties
test "$(git rev-parse 'refs/tags/v0.55.0^{commit}')" = "$old"
git merge-base --is-ancestor "$old" "$head"
mkdir -p build
scratch="$(mktemp -d "$root/build/direct0551-XXXXXX")"
assets="$scratch/prior"; p="$scratch/fixture"; s="$scratch/direct0551-server"
mkdir "$assets" "$p" "$s"
gate="$root/tools/release_0551_gate.py"
# Verify actual normal release, local and remote tag, bytes and exact 0.55.0 metadata.
gh api "repos/$repo/releases/tags/v0.55.0" > "$scratch/prior-release.json"
gh api "repos/$repo/git/ref/tags/v0.55.0" > "$scratch/prior-tag.json"
jq -e --arg old "$old" '.object.type=="commit" and .object.sha==$old' "$scratch/prior-tag.json" >/dev/null
gh release download v0.55.0 --repo "$repo" --pattern mineflux-0.55.0.jar --pattern mineflux-0.55.0.jar.sha256 --dir "$assets"
oldjar="$assets/mineflux-0.55.0.jar"
test "$(stat -c %s "$oldjar")" = "$oldsize"
printf '%s  %s\n' "$oldhash" "$oldjar" "$oldsumhash" "$oldjar.sha256" | sha256sum -c -
test "$(python3 "$gate" release "$scratch/prior-release.json" 0.55.0 "$old" "$assets")" = "$oldhash"
nextjar="$root/build/libs/mineflux-0.55.1.jar"
test -f "$nextjar"
test "$(find "$root/build/libs" -maxdepth 1 -type f -name '*.jar' | wc -l)" = 1
nextsha="$(PYTHONPATH="$root/tools" python3 -B - "$nextjar" "$head" "$root" <<'PY'
from pathlib import Path
from release_0551_gate import validate_jar
import sys
print(validate_jar(Path(sys.argv[1]),"0.55.1",sys.argv[2],Path(sys.argv[3])))
PY
)"
printf '%s  %s\n' "$nextsha" "$nextjar" > "$scratch/ci-candidate.sha256"
sha256sum -c "$scratch/ci-candidate.sha256"
# Compile only the fixture source with ModDevGradle against the actual old binary.
# No copy of MineFlux source into the fixture; separate mod ID and JAR required.
cp -a gradle settings.gradle gradlew "$p/"
mkdir -p "$p/src/main/java/br/com/mineflux/migration0551" "$p/src/main/resources/META-INF"
cp tools/fixtures/direct0551/Direct0551Smoke.java "$p/src/main/java/br/com/mineflux/migration0551/"
cp tools/fixtures/direct0551/neoforge.mods.toml "$p/src/main/resources/META-INF/"
cp tools/fixtures/direct0551/build.gradle "$p/"
export MINEFLUX_DIRECT0551_COMPILE_JAR="$oldjar"
(cd "$p" && timeout 1800 bash ./gradlew --max-workers 2 clean jar --stacktrace) > "$scratch/fixture-build.log" 2>&1 || { tail -180 "$scratch/fixture-build.log"; exit 1; }
fixture="$p/build/libs/mineflux-direct0551-fixture-1.0.jar"
test -f "$fixture"
python3 -B - "$fixture" <<'PY'
import sys,tomllib,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
 assert z.testzip() is None
 m=tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
 assert [x["modId"] for x in m["mods"]]==["mineflux_directqa"]
 classes=[n for n in z.namelist() if n.endswith(".class")]
 assert "br/com/mineflux/migration0551/Direct0551Smoke.class" in classes
 assert classes and all(n.startswith("br/com/mineflux/migration0551/") for n in classes)
PY
# Official NeoForge installer version and expected SHA fixed from the official
# NeoForge Maven release, with the digest retrieved 25 Dec 2026.
installer_url=https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.244/neoforge-21.1.244-installer.jar
installer="$scratch/neoforge-21.1.244-installer.jar"
curl --fail --location --retry 2 --max-time 180 "$installer_url" -o "$installer"
printf '%s  %s\n' ac7bea8f5c8a1d64f8787d177cc890e3b9abf67ede800f999fe05386d46fcaa8 "$installer" | sha256sum -c -
(cd "$s"; timeout 1800 java -jar "$installer" --installServer) > "$scratch/install.log" 2>&1 || { tail -180 "$scratch/install.log";exit 1; }
unix="$s/libraries/net/neoforged/neoforge/21.1.244/unix_args.txt"
test -f "$unix"
mkdir -p "$s/mods"
test -z "$(find "$s/mods" -mindepth 1 -print -quit)"
cp "$fixture" "$s/mods/"
test ! -e "$s/world"
nonce="$(python3 -c 'import uuid;print(uuid.uuid4())')"
printf '%s\n' "$old" "$head" "$oldhash" "$nextsha" "$nonce" > "$s/disposable.guard"
printf 'eula=true\n' > "$s/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' 'level-name=world' > "$s/server.properties"
export MINEFLUX_DIRECT0551_RUN="$s" MINEFLUX_DIRECT0551_HEAD="$head" MINEFLUX_DIRECT0551_JAR_SHA="$nextsha" MINEFLUX_DIRECT0551_NONCE="$nonce"
expected_marker() { printf 'DIRECT0551_OK phase=%s old=%s candidate=%s oldJar=%s candidateJar=%s nonce=%s' "$1" "$old" "$head" "$oldhash" "$nextsha" "$nonce"; }
cp "$oldjar" "$s/mods/mineflux-0.55.0.jar"
for ph in seed upgrade reopen; do
  if [[ "$ph" == upgrade ]]; then
    test -f "$s/mods/mineflux-0.55.0.jar"
    mv "$s/mods/mineflux-0.55.0.jar" "$scratch/previous-verified.jar"
    cp "$nextjar" "$s/mods/mineflux-0.55.1.jar"
  fi
  if [[ "$ph" == seed ]]; then expected="$oldhash";loaded="$s/mods/mineflux-0.55.0.jar"
  else expected="$nextsha";loaded="$s/mods/mineflux-0.55.1.jar";fi
  test "$(find "$s/mods" -maxdepth 1 -type f -name '*.jar' | wc -l)" = 2
  printf '%s  %s\n' "$expected" "$loaded" | sha256sum -c -
  test ! -e "$s/PASSED-$ph"
  (cd "$s"; export MINEFLUX_DIRECT0551_PHASE="$ph"; timeout 1800 java -Xms512M -Xmx3G @"$unix" --nogui) > "$scratch/$ph.log" 2>&1 || { tail -200 "$scratch/$ph.log"; exit 1; }
  grep -Fx "$(expected_marker "$ph")" "$s/PASSED-$ph"
  grep -F "$(expected_marker "$ph")" "$scratch/$ph.log"
  grep -F 'DIRECT0551_CHECK_OK' "$scratch/$ph.log"
  if grep -Eq 'DIRECT0551_(START_)?FAILED|Exception in server tick loop' "$scratch/$ph.log";then exit 1;fi
  printf '%s  %s\n' "$expected" "$loaded" | sha256sum -c -
  sha256sum -c "$scratch/ci-candidate.sha256"
  mkdir "$scratch/logs-$ph"; cp -a "$s/logs/." "$scratch/logs-$ph/"
done
printf '%s\n' "$old" "$head" "$oldhash" "$nextsha" "$nonce" > "$scratch/verified-migration.txt"
printf 'DIRECT0551_MIGRATION_OK old=%s candidate=%s candidateJar=%s nonce=%s\n' "$old" "$head" "$nextsha" "$nonce"
