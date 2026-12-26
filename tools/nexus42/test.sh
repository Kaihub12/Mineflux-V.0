#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
mapfile -d '' -t CORE < <(find src/main/java/br/com/mineflux/core -name '*.java' -print0 | sort -z)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$OUT" "${CORE[@]}" tools/nexus42/GeometryQA.java
java -Xmx500m -cp "$OUT:src/main/resources" GeometryQA

python3 tools/nexus42/test_seiva.py
