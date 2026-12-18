#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-31}" in
  29) BASE=36432d80250014f231548cdc74c0bb24e8673e7b; NAME=before-v29.html ;;
  30) BASE=9c448ab530d610437497a7145f38fae252620e86; NAME=before-v30.html ;;
  31) BASE=47646c94be26c3ee89b61b411226f6c744b91130; NAME=before.html ;;
  *) echo "Versão de comparação não suportada: $1" >&2; exit 1 ;;
esac
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
git archive "$BASE" | tar -x -C "$TEMP"
(cd "$TEMP" && GITHUB_SHA="$BASE" bash tools/preview_nexus.sh)
mkdir -p build/nexus-comparison
cp "$TEMP/build/nexus-preview/index.html" "build/nexus-comparison/$NAME"
cp build/nexus-preview/index.html build/nexus-comparison/after.html
if [[ "$NAME" == "before.html" ]]; then
  python3 tools/compare_overhaul.py
fi
