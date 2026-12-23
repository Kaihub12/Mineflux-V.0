#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
mapfile -d '' current_core < <(find src/main/java/br/com/mineflux/core -type f -name '*.java' -print0 | sort -z)
javac -encoding UTF-8 -d "$OUT" "${current_core[@]}" tools/NexusPreview.java
java -cp "$OUT" NexusPreview tools/nexus-preview.html build/nexus-preview/index.html

python3 tools/export_preview_assets.py
