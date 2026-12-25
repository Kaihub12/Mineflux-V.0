#!/usr/bin/env bash
set -euo pipefail
mode="${MINEFLUX_ASCENSION_MODE:-lease}"
case "$mode" in lease|journey) ;; *) exit 2 ;; esac
export MINEFLUX_ASCENSION_MODE="$mode"
marker=ASCENSION_LEASE_DEDICATED_OK
[[ "$mode" != journey ]] || marker=ASCENSION_JOURNEY_DEDICATED_OK
cd "$(dirname "$0")/.."
root="$PWD"; mkdir -p build; tmp="$(mktemp -d "$root/build/ascension-lease-XXXXXX")"; p="$tmp/project"; w="$p/ascension-lease-world"
mkdir -p "$w"
cp -a src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md "$p/"
cp tools/fixtures/ascension/AscensionLeaseSmoke.java "$p/src/main/java/br/com/mineflux/ascension/"
python3 - "$p" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]); m=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=m.read_text(); lines=[l for l in s.splitlines() if 'GuardianService.register(NeoForge.EVENT_BUS);' in l]
assert len(lines)==1
m.write_text(s.replace(lines[0],lines[0]+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.ascension.AscensionLeaseSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.ascension.AscensionLeaseSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.ascension.AscensionLeaseSmoke::stop);'))
with (p/'build.gradle').open('a') as out: out.write("""
neoForge.runs.create("ascensionLeaseSmoke") {
    server()
    gameDirectory = project.file("ascension-lease-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
""")
PY
printf MINEFLUX_ASCENSION_DISPOSABLE > "$w/disposable.guard"
printf 'eula=true\n' > "$w/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$w/server.properties"
cd "$p"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
runner="${GRADLE_BIN:-./gradlew}"
if ! timeout 1200 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runAscensionLeaseSmoke > "$tmp/server.log" 2>&1; then tail -100 "$tmp/server.log"; exit 1; fi
grep -Fx "$marker" "$w/$marker"
