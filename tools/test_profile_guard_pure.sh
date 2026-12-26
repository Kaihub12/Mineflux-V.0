#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dir=$(mktemp -d);trap 'rm -rf -- "$dir"' EXIT
javac -d "$dir" src/main/java/br/com/mineflux/player/VerifiedProfileFile.java tools/VerifiedProfileFileTest.java
java -cp "$dir" br.com.mineflux.player.VerifiedProfileFileTest "$dir/data"
