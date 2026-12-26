#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'find "$out" -depth -delete' EXIT
mapfile -d '' -t core < <(find src/main/java/br/com/mineflux/core -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "${core[@]}" tools/Nexus42CameraRoutesTest.java
java -Xmx500m -cp "$out:src/main/resources" Nexus42CameraRoutesTest
