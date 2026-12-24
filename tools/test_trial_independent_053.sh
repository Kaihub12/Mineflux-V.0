#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "${1:-.}" && pwd)"
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
mapfile -d '' sources < <(find "$ROOT/src/main/java/br/com/mineflux/core" -name '*.java' -type f -print0|sort -z)
javac --release 21 -d "$classes" "${sources[@]}" "$ROOT/tools/fixtures/trial/TrialCounterexampleTest.java"
java -cp "$classes" TrialCounterexampleTest "$ROOT/src/main/resources/data/mineflux/trial/voxels.tsv"
