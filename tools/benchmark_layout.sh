#!/usr/bin/env bash
# Uso: bash tools/benchmark_layout.sh <commit-base>
set -euo pipefail
cd "$(dirname "$0")/.."
BASE="${1:?Informe o commit-base para comparar}"
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
mkdir "$TEMP/base" "$TEMP/before-classes" "$TEMP/after-classes"
git archive "$BASE" 'src/main/java/br/com/mineflux/core' | tar -x -C "$TEMP/base"
javac -encoding UTF-8 -d "$TEMP/before-classes" "$TEMP"/base/src/main/java/br/com/mineflux/core/*.java tools/GeometryBench.java
javac -encoding UTF-8 -d "$TEMP/after-classes" src/main/java/br/com/mineflux/core/*.java tools/GeometryBench.java
for version in before after; do
  printf '%s\n' "$version"
  python3 - "$TEMP/$version-classes" <<'PY'
import resource, subprocess, sys
subprocess.run(["java","-Xms64m","-Xmx768m","-cp",sys.argv[1],"GeometryBench"],check=True)
print("Pico de RSS do processo Java:",resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss,"KiB")
PY
done
