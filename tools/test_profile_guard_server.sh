#!/usr/bin/env bash
# Real NeoForge dedicated runtime, synthetic actors and intercepted admission decision; never production saves.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
scratch=$(mktemp -d "$PWD/build/profile-guard-XXXXXX")
project="$scratch/project"; world="$project/profile-guard-world"
mkdir -p "$world"; cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$project/"
cp tools/fixtures/profile_guard/ProfileGuardSmoke.java "$project/src/main/java/br/com/mineflux/player/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]); main=p/'src/main/java/br/com/mineflux/MineFlux.java'; s=main.read_text()
needle='        HubEvents.register(NeoForge.EVENT_BUS);'
assert s.count(needle)==1 and p.parent.name.startswith('profile-guard-')
main.write_text(s.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.player.ProfileGuardSmoke::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.player.ProfileGuardSmoke::tick);'))
with (p/'build.gradle').open('a') as f:
 f.write('''\nneoForge.runs.create("profileGuardSmoke") {
    server()
    gameDirectory = project.file("profile-guard-world")
    programArgument "--nogui"
    jvmArgument "-Xmx2G"
}\n''')
PY
printf DISPOSABLE_PROFILE_GUARD > "$world/fixture.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'generate-structures=false' 'level-type=minecraft:flat' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
cd "$project"; args=(--no-daemon --max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
if [[ "${MINEFLUX_QA_OFFLINE:-0}" == 1 ]]; then args+=(--offline); fi
if ! timeout 1200 "${GRADLE_BIN:-./gradlew}" "${args[@]}" runProfileGuardSmoke > "$scratch/server.log" 2>&1; then tail -80 "$scratch/server.log" >&2; exit 1; fi
if ! grep -Eq '^PROFILE_GUARD_DEDICATED_OK [1-9][0-9]*$' "$world/PASSED"; then tail -100 "$scratch/server.log"; exit 1; fi
grep PROFILE_GUARD_ASSERT "$scratch/server.log"; cat "$world/PASSED"
