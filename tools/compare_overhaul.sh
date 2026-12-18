#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
BASE=36432d80250014f231548cdc74c0bb24e8673e7b
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
git archive "$BASE" | tar -x -C "$TEMP"
(cd "$TEMP" && GITHUB_SHA="$BASE" bash tools/preview_nexus.sh)
mkdir -p build/nexus-comparison
cp "$TEMP/build/nexus-preview/index.html" build/nexus-comparison/before.html
cp build/nexus-preview/index.html build/nexus-comparison/after.html
python3 tools/compare_overhaul.py
