#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Gradle clean removes earlier previews; regenerate them from exact source revisions.
if [[ ! -s build/nexus-comparison/before.html || ! -s build/nexus-comparison/after.html ]]; then
  bash tools/preview_nexus.sh
  bash tools/compare_overhaul.sh
fi
for revision in 29 30 31 32 33 34 35 37 38; do
  if [[ ! -s "build/nexus-comparison/before-v$revision.html" ]]; then
    bash tools/compare_overhaul.sh "$revision"
  fi
done
for revision in 29 30 31 32 33 34 35 36 37 38; do
  DIR="build/migration-smoke-v$revision"
  # Never delete or reuse an existing save.
  if [[ -e "$DIR/world" || -e "$DIR/mineflux-migration-test.guard" ]]; then
    echo "Recusando reutilizar save: $DIR"; exit 1
  fi
  mkdir -p "$DIR"
  printf '%s\n' MINEFLUX_ISOLATED_TEST_ONLY > "$DIR/mineflux-migration-test.guard"
  # Ephemeral CI-only server, bound to loopback.
  printf 'eula=true\n' > "$DIR/eula.txt"
  cat > "$DIR/server.properties" <<'EOF'
server-ip=127.0.0.1
server-port=25587
online-mode=false
level-type=minecraft:flat
generate-structures=false
view-distance=2
simulation-distance=2
spawn-protection=0
max-tick-time=-1
EOF
  python3 tools/migration_fixture.py "$revision"
  for phase in seed verify reopen; do
    MINEFLUX_MIGRATION_BASE="$revision" MINEFLUX_MIGRATION_SMOKE="$phase" timeout 360 bash ./gradlew --no-daemon runMigrationServer 2>&1 | tee "$DIR/$phase.log"
    test -s "$DIR/migration-$phase.ok"
    grep -F "MINEFLUX_MIGRATION_OK $phase" "$DIR/$phase.log"
    if [[ "$revision" == 34 && "$phase" == verify ]]; then
      grep -F "MINEFLUX_MOVED_ANCHORS_OK" "$DIR/$phase.log"
      grep -F "MINEFLUX_MINE_STATES_OK " "$DIR/$phase.log"
      grep -F "MINEFLUX_ROUND_WIRE_OK" "$DIR/$phase.log"
      grep -F "MINEFLUX_PROFILE_COMPAT_OK" "$DIR/$phase.log"
      for mine in IRON CRYSTAL MAGMA GLACIAL RADIOACTIVE ABYSSAL COSMIC FLUX; do
        grep -F "MINEFLUX_MINE_ROOM_OK $mine " "$DIR/$phase.log"
      done
    fi
  done
done
