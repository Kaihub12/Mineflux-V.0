#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-32}" in
  29) BASE=36432d80250014f231548cdc74c0bb24e8673e7b; NAME=before-v29.html ;;
  30) BASE=9c448ab530d610437497a7145f38fae252620e86; NAME=before-v30.html ;;
  31) BASE=47646c94be26c3ee89b61b411226f6c744b91130; NAME=before-v31.html ;;
  32) BASE=212f663cd4cd22451efde41c57f28b50c68ce857; NAME=before.html ;;
  *) echo "Versão de comparação não suportada: $1" >&2; exit 1 ;;
esac
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
# A árvore da publicação v32 foi preservada quando o commit foi integrado.
# Permite comparação local com essa árvore exata em clones sem o histórico completo.
ARCHIVE="$BASE"
if [[ "$NAME" == "before.html" ]]; then
  if ! git cat-file -e "$BASE^{commit}" 2>/dev/null; then
    ARCHIVE=15f940f6276bfae9c499aa6048a48f844b87921b
  fi
  test "$(git rev-parse "$ARCHIVE^{tree}")" = fc66eced1ab75552e6038b04e9a83734ff20a5b7
fi
git archive "$ARCHIVE" | tar -x -C "$TEMP"
(cd "$TEMP" && GITHUB_SHA="$BASE" bash tools/preview_nexus.sh)
mkdir -p build/nexus-comparison
cp "$TEMP/build/nexus-preview/index.html" "build/nexus-comparison/$NAME"
cp build/nexus-preview/index.html build/nexus-comparison/after.html
if [[ "$NAME" == "before.html" ]]; then
  python3 tools/compare_overhaul.py
fi
