#!/usr/bin/env bash
# Boot an authentic 0.51 checkout, then the candidate on the SAME temporary disk world.
# Requires git + Gradle/JDK21. Set MINEFLUX_051_GIT to an existing Git object store if offline.
set -euo pipefail
ROOT="$(cd "${1:-.}" && pwd)"
OLD=a969e0060bc78ac90cb04a819b9c4830004aac3f
mkdir -p "$ROOT/build"
scratch="$(mktemp -d "$ROOT/build/guardian-upgrade-XXXXXX")"
world="$scratch/guardian-upgrade-world"
mkdir -p "$world" "$scratch/seed" "$scratch/upgrade"
gitdir="${MINEFLUX_051_GIT:-$ROOT}"
if ! git -C "$gitdir" cat-file -e "$OLD^{commit}" 2>/dev/null; then
    if [[ -n "${MINEFLUX_051_GIT:-}" ]]; then echo "Pinned 0.51 git object not available in MINEFLUX_051_GIT" >&2; exit 1; fi
    git init -q "$scratch/history"; gitdir="$scratch/history"
    git -C "$gitdir" fetch --no-tags --depth=1 https://github.com/Kaihub12/Mineflux-V.0.git "$OLD"
fi
[[ "$(git -C "$gitdir" rev-parse "$OLD^{commit}")" == "$OLD" ]]
files=(src gradle build.gradle settings.gradle gradle.properties gradlew CHANGELOG.md)
git -C "$gitdir" archive "$OLD" "${files[@]}" tools/fixtures/sanctuary/SanctuaryRuntimeSmoke.java | tar xf - -C "$scratch/seed"
for f in "${files[@]}"; do cp -a "$ROOT/$f" "$scratch/upgrade/"; done
grep -qx 'mod_version=0.51.0' "$scratch/seed/gradle.properties"
grep -Eqx 'mod_version=(0\.5[2345]\.0|0\.55\.1)' "$scratch/upgrade/gradle.properties"
printf 'MINEFLUX_GUARDIAN_051_TO_052' > "$world/disposable.guard"
printf 'eula=true\n' > "$world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' 'view-distance=2' 'simulation-distance=2' 'max-tick-time=-1' > "$world/server.properties"
for ph in seed upgrade; do
    pr="$scratch/$ph"
    # Keep BOTH oracles fixed to the historical form (incl. its independently implemented raycasts).
    cp "$scratch/seed/tools/fixtures/sanctuary/SanctuaryRuntimeSmoke.java" "$pr/src/main/java/br/com/mineflux/sanctuary/"
    cp "$ROOT/tools/fixtures/guardian/GuardianUpgradeSmoke.java" "$pr/src/main/java/br/com/mineflux/sanctuary/"
    python3 - "$pr" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
f=p/'src/main/java/br/com/mineflux/MineFlux.java'
s=f.read_text()
anchor='        br.com.mineflux.sanctuary.SanctuaryWorld.register(NeoForge.EVENT_BUS);'
if s.count(anchor)!=1: raise ValueError('test bootstrap hook missing')
f.write_text(s.replace(anchor,anchor+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.GuardianUpgradeSmoke::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.sanctuary.GuardianUpgradeSmoke::tick);'))
with (p/'build.gradle').open('a') as out:
    out.write('''
neoForge.runs.create("guardianVersionUpgrade") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_GUARDIAN_UPGRADE_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
''')
PY
    args=(--max-workers 2)
    if [[ -n "${MINEFLUX_QA_INIT:-}" ]]; then args+=(-I "$MINEFLUX_QA_INIT" --offline); fi
    (
        cd "$pr"
        export MINEFLUX_GUARDIAN_UPGRADE_WORLD="$world" MINEFLUX_GUARDIAN_UPGRADE_PHASE="$ph"
        if [[ -n "${GRADLE_BIN:-}" ]]; then timeout 540 "$GRADLE_BIN" "${args[@]}" runGuardianVersionUpgrade
        else timeout 540 bash ./gradlew "${args[@]}" runGuardianVersionUpgrade; fi
    ) > "$scratch/$ph.log" 2>&1 || { tail -160 "$scratch/$ph.log"; exit 1; }
    grep -qF "GUARDIAN_UPGRADE_OK $ph nonce=" "$world/passed-$ph" || { tail -160 "$scratch/$ph.log"; exit 1; }
done
echo "GUARDIAN_MIGRATION_051_CANDIDATE_OK old=$OLD world=$world"

