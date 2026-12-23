#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
runner=("${GRADLE_BIN:-./gradlew}")
# Default remains the complete matrix; allow one freshly isolated fixture for diagnostic runs.
revisions=("${@:-}")
if [[ -z "${revisions[0]}" ]]; then revisions=({29..38}); fi
for revision in "${revisions[@]}"; do [[ "$revision" =~ ^(29|3[0-8])$ ]] || exit 2; done
# Rejeita qualquer vestígio de uma execução anterior, inclusive .ok/log sem world.
for revision in "${revisions[@]}"; do
  DIR="build/migration-smoke-v$revision"
  if [[ -e "$DIR" || -L "$DIR" ]]; then
    echo "Recusando reutilizar diretório de smoke: $DIR"; exit 1
  fi
done
# O alvo deve vir do checkout atual, nunca de um preview antigo em build/.
bash tools/preview_nexus.sh
bash tools/compare_overhaul.sh
for revision in "${revisions[@]}"; do
  [[ "$revision" == 36 ]] && continue
  if [[ ! -s "build/nexus-comparison/before-v$revision.html" ]]; then
    bash tools/compare_overhaul.sh "$revision"
  fi
done
# Gera todas as fixtures antes de inicializar a primeira instância.
for revision in "${revisions[@]}"; do
  DIR="build/migration-smoke-v$revision"
  mkdir "$DIR" # também recusa criação concorrente do diretório
  python3 tools/migration_fixture.py "$revision"
done
for revision in "${revisions[@]}"; do
  DIR="build/migration-smoke-v$revision"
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
  for phase in seed verify reopen; do
    test ! -e "$DIR/migration-$phase.ok"
    MINEFLUX_MIGRATION_BASE="$revision" MINEFLUX_MIGRATION_SMOKE="$phase" timeout 360 "${runner[@]}" --no-daemon runMigrationServer 2>&1 | tee "$DIR/$phase.log"
    if [[ "$phase" == seed ]]; then
      grep -Fx "OK seed layout=$revision generation=1" "$DIR/migration-$phase.ok"
    else
      # A revisão do layout é verificada pelo smoke além da geração única.
      grep -Fx "OK $phase layout=39 generation=2" "$DIR/migration-$phase.ok"
    fi
    grep -F "MINEFLUX_MIGRATION_OK $phase" "$DIR/$phase.log"
    grep -F "MINEFLUX_MIGRATION_PROTECTED_OK v$revision $phase" "$DIR/$phase.log"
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
