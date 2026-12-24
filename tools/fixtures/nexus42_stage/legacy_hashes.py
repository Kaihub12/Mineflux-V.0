#!/usr/bin/env python3
"""Independent exact legacy region/profile/claim byte witness; no real saves."""
from pathlib import Path
import hashlib,json,sys,uuid
p=Path(sys.argv[1]).resolve(strict=True)
assert p.name=='nexus42-stage-world' and p.parent.name.startswith('nexus42-stage-')
uuid.UUID((p/'stage.guard').read_text().strip()); w=p/'world'; files={}
for path in ('dimensions/mineflux/hub','dimensions/mineflux/mines','playerdata/mineflux'):
    d=w/path;assert d.is_dir(),path
    for f in d.rglob('*'):
        assert not f.is_symlink()
        if f.is_file():files[f.relative_to(w).as_posix()]=hashlib.file_digest(f.open('rb'),'sha256').hexdigest()
assert len(files)>10 and any(f.endswith('mineflux_hidden_nexus.dat') for f in files) and any(f.endswith('.mca') for f in files)
if sys.argv[2]=='seed':
    with (p/'stage-legacy-bytes.json').open('x') as f:json.dump(files,f,sort_keys=True)
else:assert files==json.loads((p/'stage-legacy-bytes.json').read_text()),'legacy physical region/profile bytes changed (diagnose; do not silently weaken gate)'
print('NEXUS42_STAGE_LEGACY_BYTES_OK',len(files))
