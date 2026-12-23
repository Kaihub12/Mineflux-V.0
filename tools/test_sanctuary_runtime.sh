#!/usr/bin/env bash
# Coordinator runs this on the integrated source candidate. No production save/mod changes.
set -euo pipefail
ROOT="$(cd "${1:-.}" && pwd)"
QA="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/sanctuary-runtime-XXXXXX")"
project="$scratch/project"
mkdir -p "$project"
cp -a "$ROOT"/{src,gradle,build.gradle,settings.gradle,gradle.properties,gradlew,CHANGELOG.md} "$project/"
fixture="$QA/SanctuaryRuntimeSmoke.java"
[[ -f "$fixture" ]] || fixture="$ROOT/tools/fixtures/sanctuary/SanctuaryRuntimeSmoke.java"
cp "$fixture" "$project/src/main/java/br/com/mineflux/sanctuary/"
python3 - "$project" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
q=p/'src/main/java/br/com/mineflux/MineFlux.java'
t=q.read_text();needle='        MineEvents.register(NeoForge.EVENT_BUS);'
assert t.count(needle)==1
q.write_text(t.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.SanctuaryRuntimeSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.SanctuaryRuntimeSmoke::tick);'))
with (p/'build.gradle').open('a')as f:
 f.write('''
neoForge.runs.create("sanctuaryRuntimeSmoke") {
   server()
   gameDirectory = project.file(System.getenv("MINEFLUX_SANCTUARY_QA_WORLD"))
   programArgument "--nogui"
   jvmArgument "-Xmx3G"
}
''')
PY
runner="${GRADLE_BIN:-./gradlew}"
cd "$project"
args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
for c in ${MINEFLUX_SANCTUARY_QA_CASES:-resume conflict partialconflict orphan}; do
 case "$c" in resume|conflict|partialconflict|orphan) ;; *) exit 2;; esac
 world="$scratch/$c/sanctuary-world"
 [[ ! -e "$world" ]]
 mkdir -p "$world"
 printf 'MINEFLUX_SANCTUARY_DISPOSABLE_%s' "$c" > "$world/disposable.guard"
 printf 'eula=true\n' > "$world/eula.txt"
 printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
 phases=(seed verify)
 [[ "$c" != resume ]] || phases+=(reopen changed)
 for ph in "${phases[@]}"; do
  log="$scratch/$c/$ph.log"
  MINEFLUX_SANCTUARY_QA_CASE="$c" MINEFLUX_SANCTUARY_QA_PHASE="$ph" MINEFLUX_SANCTUARY_QA_WORLD="$world" timeout 480 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runSanctuaryRuntimeSmoke > "$log" 2>&1 || { tail -120 "$log"; exit 1; }
  if ! [[ -f "$world/PASSED-$ph" ]] || ! grep -F "SANCTUARY_QA_OK case=$c phase=$ph " "$world/PASSED-$ph"; then tail -140 "$log"; exit 1; fi
  if [[ "$c" == orphan && "$ph" == seed ]]; then
    marker="$world/world/dimensions/mineflux/sanctuary/data/mineflux_sanctuary.dat"
    [[ -f "$marker" && ! -L "$marker" ]]
    # Move only the synthetic marker to adjacent evidence; never edit a player's save.
    mv "$marker" "$scratch/$c/orphaned-reservation.dat"
  fi
 done
done
echo "Sanctuary runtime QA passed: $scratch"

