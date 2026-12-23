#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-36}" in
  29) BASE=36432d80250014f231548cdc74c0bb24e8673e7b; NAME=before-v29.html ;;
  30) BASE=9c448ab530d610437497a7145f38fae252620e86; NAME=before-v30.html ;;
  31) BASE=47646c94be26c3ee89b61b411226f6c744b91130; NAME=before-v31.html ;;
  32) BASE=212f663cd4cd22451efde41c57f28b50c68ce857; NAME=before-v32.html ;;
  33) BASE=7c1081cd693e7a46a8f30a519fc4c98187ef0360; NAME=before-v33.html ;;
  34) BASE=1446abfc0d2de95ea0be70f5f9577a9465bd777e; NAME=before-v34.html ;;
  35) BASE=fbde111c8088b4df31e99eed1aaba369bb63ffa8; NAME=before-v35.html ;;
  36) BASE=86871b4b905da488b9ad07c49709b7d0ecc40819; NAME=before.html ;;
  37) BASE=695ba315dc9a94f9ed37221f9c1fe65ef7261ece; NAME=before-v37.html ;;
  38) BASE=f67911ffea94471420c595ecf4fb6570c8c1bc90; NAME=before-v38.html ;;
  39) BASE=df2e20e04c7081f9482ba214321e7cf8e6742698; NAME=before-v39.html ;;
  *) echo "Versão de comparação não suportada: $1" >&2; exit 1 ;;
esac
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
ARCHIVE="$BASE"
if [[ "$NAME" == "before.html" ]]; then
  test "$(git rev-parse "$ARCHIVE^{tree}")" = 92a729bad65c0f0194c6fcb7ce703eb88f62e343
fi
git archive "$ARCHIVE" | tar -x -C "$TEMP"
(cd "$TEMP" && GITHUB_SHA="$BASE" bash tools/preview_nexus.sh)
mkdir -p build/nexus-comparison
cp "$TEMP/build/nexus-preview/index.html" "build/nexus-comparison/$NAME"
cp build/nexus-preview/index.html build/nexus-comparison/after.html
if [[ "$NAME" == "before.html" ]]; then
  python3 tools/compare_overhaul.py
fi
