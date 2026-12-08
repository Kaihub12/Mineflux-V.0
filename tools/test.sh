#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -encoding UTF-8 -d "$OUT" src/main/java/br/com/mineflux/core/*.java tools/CoreTest.java
java -cp "$OUT" CoreTest "$@"
rm -rf "$OUT"
