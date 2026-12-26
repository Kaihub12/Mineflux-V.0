#!/usr/bin/env bash
# Offline PURE draft proof only; neither edits nor starts Minecraft.
set -euo pipefail
OVERLAY="$(cd "$(dirname "$0")/.." && pwd)"
BASE="$(cd "${1:-$OVERLAY}" && pwd)"
OUT="${2:-$(mktemp -d)}"
mkdir -p "$OUT/classes" "$OUT/exports"
python3 - "$BASE" <<'PY'
from pathlib import Path
import hashlib,sys
root=Path(sys.argv[1])
expected={
"src/main/java/br/com/mineflux/core/MineDynamics.java":"19993a788728bb8ab5b5781a0cb8b1b2440543ad",
"src/main/java/br/com/mineflux/core/MineLayout.java":"e887a4b13d1e61ff9c027171bd3e1e297320fe9f",
"src/main/java/br/com/mineflux/core/mapdraft/MinePilotLayout.java":"cda83347b05b6dac936bdc6b3de136d5fd176cd0",
"src/main/java/br/com/mineflux/mine/MineManager.java":"db9782c975b5c50d24997d2eb54ff900a6b61d5a",
"src/main/java/br/com/mineflux/mine/rebuild/MinePilotLease.java":"946bdbf76e2ff6cc78d463c552d718fb18bdb4c8",
"src/main/java/br/com/mineflux/mine/rebuild/MinePilotPlan.java":"89f5c09bba8b63586e47cc182e78e49e82d553fe",
"src/main/java/br/com/mineflux/mine/rebuild/MinePilotWorld.java":"390a15fb7465c12667006750f362271329a620ab",
}
for p,sha in expected.items():
 b=(root/p).read_bytes();actual=hashlib.sha1(b"blob "+str(len(b)).encode()+b"\0"+b).hexdigest()
 assert actual==sha,(p,actual,sha)
assert not (root/"src/main/resources/data/mineflux/dimension/mines_v2.json").exists()
print("BASE_EXACT_7_BLOBS_AND_NO_MINES_V2_ACTIVATION")
PY
mapfile -d '' -t CORE < <(find "$BASE/src/main/java/br/com/mineflux/core" -name '*.java' ! -name 'MineExpansionLayout.java' -print0 | sort -z)
if command -v javac >/dev/null;then JAVAC=(javac);else JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main);fi
"${JAVAC[@]}" -encoding UTF-8 -d "$OUT/classes" "${CORE[@]}" "$OVERLAY/src/main/java/br/com/mineflux/core/mapdraft/MineExpansionLayout.java" "$OVERLAY/tools/MineExpansionProof.java"
java -cp "$OUT/classes" MineExpansionProof "$OUT/exports"
python3 "$OVERLAY/tools/mine_expansion_geometry.py" "$OUT/exports"
echo "Pure output under $OUT; no registry/runtime/activation."
