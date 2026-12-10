#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -encoding UTF-8 -d "$OUT" src/main/java/br/com/mineflux/core/*.java tools/CoreTest.java tools/ArcanaSim.java
java -cp "$OUT" CoreTest "$@"
java -cp "$OUT" ArcanaSim
rm -rf "$OUT"
