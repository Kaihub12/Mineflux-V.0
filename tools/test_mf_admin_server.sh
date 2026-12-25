#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
test -f src/main/java/br/com/mineflux/mine/AdminService.java
test -f src/main/java/br/com/mineflux/net/AdminNet.java
mkdir -p build
scratch="$(mktemp -d "$PWD/build/mf-admin-XXXXXX")"
project="$scratch/project"; world="$project/mf-admin-world"
mkdir -p "$world"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/mf_admin/MfAdminSmoke.java "$project/src/main/java/br/com/mineflux/mine/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]).resolve()
assert p.name=='project' and p.parent.name.startswith('mf-admin-') and (p/'mf-admin-world').is_dir()
main=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=main.read_text()
idx=next((l for l in s.splitlines() if 'AdminService.register(NeoForge.EVENT_BUS);' in l),None)
if idx is None:
 idx=next((l for l in s.splitlines() if 'MineEvents.register(NeoForge.EVENT_BUS);' in l),None)
assert idx and s.count(idx)==1
main.write_text(s.replace(idx,idx+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.MfAdminSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.MfAdminSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.MfAdminSmoke::stopping);'))
with (p/'build.gradle').open('a') as f:
 f.write('''
neoForge.runs.create("mfAdminSmoke") {
    server()
    gameDirectory = project.file("mf-admin-world")
    programArgument "--nogui"
    jvmArgument "-Xmx2G"
}
''')
PY
printf 'MINEFLUX_ADMIN_QA_ONLY' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
if ! timeout 900 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runMfAdminSmoke > "$scratch/server.log" 2>&1; then
  tail -160 "$scratch/server.log" >&2; exit 1
fi
marker='MF_ADMIN_OK Brigadier parity, exact bounds, authorization, confirmation, replay, expiry'
if ! [[ -f "$world/PASSED" ]] || ! grep -Fxq "$marker" "$world/PASSED" || grep -q MF_ADMIN_FAILED "$scratch/server.log"; then
  tail -160 "$scratch/server.log" >&2; exit 1
fi
grep -F MF_ADMIN_CHECK_OK "$scratch/server.log"
echo "$marker"
