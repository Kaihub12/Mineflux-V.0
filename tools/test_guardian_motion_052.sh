#!/usr/bin/env bash
# Independent JDK21 bounded movement fixture. No Gradle, network, GPU or Minecraft save.
set -eu
base="$(cd "${1:-$(dirname "$0")/..}" && pwd)"
out="$(mktemp -d)"
trap 'rm -rf -- "$out"' EXIT
javac --release 21 -encoding UTF-8 -d "$out" "$base"/src/main/java/br/com/mineflux/core/*.java "$base"/src/main/java/br/com/mineflux/core/guardian/*.java "$(dirname "$0")/fixtures/guardian/GuardianCounterexampleTest.java"
java -Xmx128m -cp "$out" GuardianCounterexampleTest
