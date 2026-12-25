#!/usr/bin/env bash
# Actual pinned 0.52 -> 0.53/0.54 -> same candidate world after restart, never personal world.
set -euo pipefail
ROOT="$(cd "${1:-.}" && pwd)"
OLD=904d8ff7122ee0b62f7a868dc2150222c8a5df53
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/trial-upgrade-XXXXXX")"
world="$scratch/trial-upgrade-world"
mkdir -p "$world" "$scratch/seed" "$scratch/upgrade"
gitdir="${MINEFLUX_052_GIT:-$ROOT}"
if ! git -C "$gitdir" cat-file -e "$OLD^{commit}" 2>/dev/null; then
    if [[ -n "${MINEFLUX_052_GIT:-}" ]]; then echo "Pinned 0.52 object not available in MINEFLUX_052_GIT" >&2; exit 1; fi
    git init -q "$scratch/history"; gitdir="$scratch/history"
    git -C "$gitdir" fetch --no-tags --depth=1 https://github.com/Kaihub12/Mineflux-V.0.git "$OLD"
fi
[[ "$(git -C "$gitdir" rev-parse "$OLD^{commit}")" == "$OLD" ]]
files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
git -C "$gitdir" archive "$OLD" "${files[@]}" tools/fixtures/sanctuary/SanctuaryRuntimeSmoke.java | tar xf - -C "$scratch/seed"
for f in "${files[@]}"; do cp -a "$ROOT/$f" "$scratch/upgrade/"; done
grep -qx 'mod_version=0.52.0' "$scratch/seed/gradle.properties"
grep -Eqx 'mod_version=(0\.5[345]\.0|0\.55\.1)' "$scratch/upgrade/gradle.properties"
# Independent old-proof compatibility guard: the three old branches must still be present and byte-identical.
python3 - "$scratch/seed" "$scratch/upgrade" <<'PY'
from pathlib import Path
import sys
p='src/main/java/br/com/mineflux/mine/InfinityService.java'
a,b=[(Path(x)/p).read_text() for x in sys.argv[1:]]
def block(s, marker):
    start=s.index(marker); i=s.index('{',start); depth=1; j=i+1
    while depth:
        depth+=(s[j]=='{')-(s[j]=='}'); j+=1
    return s[start:j]
for marker in ('static void tick(ServerPlayer p)', 'if(action==9)', 'if(r.mine()==7 && stage(counts)==6 && d.getInt("trial")>0'):
    if block(a,marker)!=block(b,marker):raise ValueError('historical proof behavior changed: '+marker)
print('TRIAL_OLD_FLOW_SOURCE_OK exact original action9, expiration, accepted collection and prestige branches')
PY
printf 'MINEFLUX_TRIAL_052_053' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
for rev in seed upgrade; do
    pr="$scratch/$rev"
    # Old independent oracle, not candidate's potentially edited plan-reader.
    cp "$scratch/seed/tools/fixtures/sanctuary/SanctuaryRuntimeSmoke.java" "$pr/src/main/java/br/com/mineflux/sanctuary/"
    cp "$ROOT/tools/fixtures/trial_upgrade/TrialUpgradeSmoke.java" "$pr/src/main/java/br/com/mineflux/sanctuary/"
    if [[ "$rev" == upgrade ]]; then cp "$ROOT/tools/fixtures/trial_upgrade/TrialUpgradeHooks.java" "$pr/src/main/java/br/com/mineflux/sanctuary/"; fi
    python3 - "$pr" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]);f=p/'src/main/java/br/com/mineflux/MineFlux.java';s=f.read_text()
anchor='        br.com.mineflux.sanctuary.SanctuaryWorld.register(NeoForge.EVENT_BUS);'
if s.count(anchor)!=1: raise ValueError('test bootstrap hook missing')
f.write_text(s.replace(anchor,anchor+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.TrialUpgradeSmoke::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.TrialUpgradeSmoke::tick);'))
with (p/'build.gradle').open('a') as out:
    out.write('''
neoForge.runs.create("trialVersionUpgrade") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_TRIAL_UPGRADE_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
done
for ph in seed upgrade reopen; do
    pr="$scratch/upgrade"; [[ "$ph" != seed ]] || pr="$scratch/seed"
    args=(--max-workers 2)
    if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
    (
        cd "$pr"
        export MINEFLUX_TRIAL_UPGRADE_WORLD="$world" MINEFLUX_TRIAL_UPGRADE_PHASE="$ph"
        if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 660 "$GRADLE_BIN" "${args[@]}" runTrialVersionUpgrade
        else timeout 660 bash ./gradlew "${args[@]}" runTrialVersionUpgrade; fi
    ) > "$scratch/$ph.log" 2>&1 || { tail -160 "$scratch/$ph.log"; exit 1; }
    grep -qF "TRIAL_UPGRADE_OK $ph nonce=" "$world/passed-$ph" || { tail -160 "$scratch/$ph.log"; exit 1; }
done
echo "TRIAL_MIGRATION_052_053_OK old=$OLD world=$world"
