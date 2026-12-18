#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" src/main/java/br/com/mineflux/core/*.java tools/CoreTest.java tools/ArcanaSim.java tools/NexusDistrictsTest.java
mkdir -p "$OUT/mineflux/maps"
cp src/main/resources/mineflux/maps/nexus-v{29,30,31}.b64 "$OUT/mineflux/maps/"
java -cp "$OUT" CoreTest "$@"
java -cp "$OUT" ArcanaSim
java -cp "$OUT" NexusDistrictsTest
