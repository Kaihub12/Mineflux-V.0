#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" src/main/java/br/com/mineflux/core/trial/Confluence{Trial,Board}.java \
  src/main/java/br/com/mineflux/client/trial/Trial{Mesh,VisualPlan}.java tools/TrialVisualTest.java
java -cp "$OUT" br.com.mineflux.client.trial.TrialVisualTest src/main/resources/data/mineflux/trial/voxels.tsv "$@"
