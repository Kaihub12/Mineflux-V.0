#!/usr/bin/env bash
# Executable pure policy / persistence failure matrix; no user saves or Minecraft process.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
mkdir -p build
T="$(mktemp -d "$ROOT/build/nexus42-journal-test-XXXXXX")"
trap 'find "$T" -depth -delete' EXIT
classes="$T/classes";mkdir "$classes"
core=()
while IFS= read -r -d '' p; do core+=("$p");done < <(find src/main/java/br/com/mineflux/core -name '*.java' -print0)
fixtures=(tools/fixtures/nexus_rebuild/NexusWorldContractTest.java tools/fixtures/nexus_rebuild/NexusMigrationJournalTest.java tools/fixtures/nexus_rebuild/DiscoveryMigrationLedgerTest.java)
if [[ "${1:-}" != --contracts-only ]]; then fixtures+=(tools/fixtures/nexus_rebuild/NexusManifestBridgeTest.java); fi
javac -encoding UTF-8 -d "$classes" "${core[@]}" "${fixtures[@]}"
cp="$classes:$ROOT/src/main/resources"
java -cp "$cp" NexusWorldContractTest
java -cp "$cp" NexusMigrationJournalTest "$T"
java -cp "$cp" DiscoveryMigrationLedgerTest
if [[ "${1:-}" != --contracts-only ]]; then
    java -Xmx768m -cp "$cp" NexusManifestBridgeTest
else
    echo 'NEXUS_MANIFEST_BRIDGE_NOT_RUN --contracts-only; forbid this mode in release CI'
fi
