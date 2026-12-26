#!/usr/bin/env bash
# All dimension and listener injection is in a NEW disposable project only.
set -euo pipefail
root="$(cd "${1:-.}" && pwd)"
here="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/mineflux-pilot-runtime-XXXXXX")"
p="$scratch/project"; w="$p/mine-pilot-qa-world"
mkdir -p "$p" "$w"
cp -a "$root"/{src,gradle,build.gradle,settings.gradle,gradle.properties,gradlew,CHANGELOG.md} "$p/"
mkdir -p "$p/src/main/java/br/com/mineflux"/{mine/rebuild,core/mapdraft}
cp "$here/src/main/java/br/com/mineflux/mine/rebuild/"*.java "$p/src/main/java/br/com/mineflux/mine/rebuild/"
cp "$here/src/main/java/br/com/mineflux/core/mapdraft/MinePilotLayout.java" "$p/src/main/java/br/com/mineflux/core/mapdraft/"
cp "$here/tools/fixtures/mine_pilots/MinePilotRuntimeSmoke.java" "$p/src/main/java/br/com/mineflux/mine/rebuild/"
python3 - "$p" <<'PY'
from pathlib import Path
import json,sys
p=Path(sys.argv[1])
d=p/'src/main/resources/data/mineflux/dimension/mines_v2.json'
assert not d.exists(), "fixture requires unregistered dimension base"
d.write_text(json.dumps({"type":"mineflux:hub","generator":{"type":"minecraft:flat","settings":{"biome":"minecraft:the_void","layers":[],"structure_overrides":[],"features":False,"lakes":False}}}))
m=p/'src/main/java/br/com/mineflux/MineFlux.java';s=m.read_text();needle='GuardianService.register(NeoForge.EVENT_BUS);'
assert s.count(needle)==1
m.write_text(s.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MinePilotRuntimeSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MinePilotRuntimeSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MinePilotRuntimeSmoke::stop);'))
with (p/'build.gradle').open('a') as f:f.write('''
neoForge.runs.create("minePilotRuntimeSmoke") {
    server()
    gameDirectory = project.file("mine-pilot-qa-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
printf MINEFLUX_PILOTS_DISPOSABLE_42 >"$w/disposable.guard"
printf 'eula=true\n' >"$w/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' >"$w/server.properties"
cd "$p"; args=(--max-workers 2)
if [[ -n "${MINEFLUX_QA_INIT:-}" ]];then args+=(-I "$MINEFLUX_QA_INIT" --offline);fi
runner="${GRADLE_BIN:-./gradlew}"
for phase in seed verify;do
    if ! MINEFLUX_PILOT_QA_PHASE="$phase" timeout 1500 bash -c 'if [[ -x "$1" ]]; then exec "$@"; else exec bash "$@"; fi' _ "$runner" "${args[@]}" runMinePilotRuntimeSmoke >"$scratch/$phase.log" 2>&1;then
        tail -120 "$scratch/$phase.log";echo "Fixture failure $phase: $scratch";exit 1
    fi
    if [[ "$phase" == seed ]];then
        [[ "$(cat "$w/MINEFLUX_PILOT_ENTITY_SEEDED")" == MINEFLUX_PILOT_ENTITY_SEEDED ]]
        # Actor x=2078,z=30 -> chunk 129,1 -> entity region 4,0.
        [[ -s "$w/world/dimensions/mineflux/mines_v2/entities/r.4.0.mca" ]]
    fi
done
marker="$w/MINEFLUX_MINE_PILOTS_DEDICATED_OK"
[[ -f "$marker" ]] || { tail -150 "$scratch/verify.log";echo "Missing witness $scratch";exit 1; }
grep -E '^MINEFLUX_MINE_PILOTS_DEDICATED_OK assertions=[1-9][0-9]*$' "$marker"
[[ "$(grep -c '^mine=' "$marker")" == 6 ]]
cat "$marker";echo "Evidence $scratch"
