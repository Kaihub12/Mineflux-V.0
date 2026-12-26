#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
PIN=0f2f593e5c99920244ee2a6b547196b684d25924
for rev in 40 41;do git show "$PIN:src/main/resources/mineflux/maps/nexus-v$rev.b64" | cmp - "src/main/resources/mineflux/maps/nexus-v$rev.b64";done
python3 - <<'PY'
import json,pathlib
r=pathlib.Path('src/main/resources/data/mineflux/geometry/nexus_raizes_42_manifest.json');m=json.loads(r.read_text())
assert (m['layout'],m['dimension'],m['digest'],m['blocks'],m['chunks'])==(42,'mineflux:nexus_v2','1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f',244208,110)
p=pathlib.Path('src/main/java/br/com/mineflux/MineFlux.java').read_text();assert 'if(Boolean.getBoolean("mineflux.nexus42.staging.qa"))' in p and 'Nexus42StagingRuntime.register' in p
assert not pathlib.Path('src/main/resources/data/mineflux/dimension/mines_v2.json').exists(), 'pilot dimension must remain runtime fixture only'
print('NEXUS42_EXACT_MANIFEST_QA_ONLY_OK',m['digest'])
PY
out=$(mktemp -d);trap 'rm -rf "$out"' EXIT
bash tools/test_nexus_rebuild_contract.sh | tee "$out/contract.log"
grep -Fx 'NEXUS_MANIFEST_BRIDGE_PASS 1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f 110 sectors 244208 final blocks' "$out/contract.log"
bash tools/nexus42/test.sh
javac -encoding UTF-8 -d "$out" src/main/java/br/com/mineflux/core/world/Nexus42Backup.java tools/TestNexus42Backup.java
java -cp "$out" TestNexus42Backup "$out"

javac -encoding UTF-8 -d "$out" src/main/java/br/com/mineflux/hub/rebuild/Nexus42RegionExtent.java tools/TestNexus42RegionExtent.java
java -cp "$out" TestNexus42RegionExtent "$out"
