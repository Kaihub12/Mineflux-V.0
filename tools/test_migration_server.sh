#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
DIR=build/migration-smoke-server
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
# Gradle clean removes earlier previews; regenerate them from the exact checkout.
if [[ ! -s build/nexus-comparison/before.html || ! -s build/nexus-comparison/after.html ]]; then
  bash tools/preview_nexus.sh
  bash tools/compare_overhaul.sh
fi
python3 tools/migration_fixture.py
for phase in seed verify reopen; do
  MINEFLUX_MIGRATION_SMOKE="$phase" timeout 360 bash ./gradlew --no-daemon runMigrationServer 2>&1 | tee "$DIR/$phase.log"
  test -s "$DIR/migration-$phase.ok"
  grep -F "MINEFLUX_MIGRATION_OK $phase" "$DIR/$phase.log"
done
