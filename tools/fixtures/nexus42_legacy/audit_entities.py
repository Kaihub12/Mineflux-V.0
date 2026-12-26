#!/usr/bin/env python3
"""Check saved entity region bytes after *each* independent JVM. No writes."""
import gzip,hashlib,struct,sys,uuid,zlib,json,re,collections
from pathlib import Path
p=Path(sys.argv[1]).resolve(strict=True)
assert p.name=='nexus-42-legacy-world' and p.parent.name.startswith('nexus42-legacy-')
parts=(p/'disposable.guard').read_text().splitlines()
assert len(parts)==3 and len(parts[0])==40 and parts[1] in ('40','41') and uuid.UUID(parts[2])
guide=uuid.UUID(bytes=hashlib.md5(b'mineflux:hub:1:mineflux_anchor_npc_0').digest(),version=3)
foreign=uuid.UUID("98414200-4b71-4a99-a259-000000000042")
dir=p/'world/dimensions/mineflux/hub/entities'
counts={'guide_uuid':0,'foreign_uuid':0,'guide_tag':0,'foreign_tag':0};anchors=collections.Counter();nonce_count=0
# Minecraft stores entity UUID as the named int-array tag with 4 ints.
for f in sorted(dir.glob("r.*.mca")):
    data=f.read_bytes()
    if not data:continue
    assert len(data)>=8192
    for i in range(0,4096,4):
        h=int.from_bytes(data[i:i+4],"big")
        if not h:continue
        off=(h>>8)*4096
        assert off>=8192 and off+5<=len(data)
        n=struct.unpack_from(">I",data,off)[0]
        assert n>1 and off+4+n<=len(data)
        kind=data[off+4];raw=data[off+5:off+4+n]
        assert kind in (1,2,3),"external/LZ4 entity compression not supported by fixture"
        chunk=gzip.decompress(raw) if kind==1 else zlib.decompress(raw) if kind==2 else raw
        for tag in re.findall(rb'mineflux_anchor_(?:npc|gear|portal|arcana|sign)_[0-9]+',chunk):
            anchors[tag.decode('ascii')]+=1
        field=b'qa_legacy42_opaque';nonce_count+=chunk.count(b'\x0b'+struct.pack('>H',len(field))+field+b'\x00\x00\x00\x04'+uuid.UUID(parts[2]).bytes)
        for name,value in [('guide_uuid',guide),('foreign_uuid',foreign)]:
            counts[name]+=chunk.count(b'\x0b\x00\x04UUID\x00\x00\x00\x04'+value.bytes)
        for name,s in [('guide_tag',b'mineflux_anchor_npc_0'),('foreign_tag',b'qa_foreign_display')]:
            counts[name]+=chunk.count(struct.pack('>H',len(s))+s)
assert all(v==1 for v in counts.values()),counts
assert anchors and all(v==1 for v in anchors.values()),anchors
assert nonce_count>=len(anchors)+1,(nonce_count,anchors)
w=p/'legacy-anchor-disk-witness.json';now={'tags':dict(anchors),'nonceCount':nonce_count}
if sys.argv[2]=='seed':
    assert not w.exists()
    with w.open('x') as f:json.dump(now,f,sort_keys=True)
else:
    assert json.loads(w.read_text())==now,"legacy anchor additions/removal or opaque NBT changed"

# Do not interpret automatically created empty dirs as actual generated chunks.
for dimension in ('nexus_v2','mines_v2'):
    q=p/'world/dimensions/mineflux'/dimension
    for region in ('region','entities','poi'):
        assert not list((q/region).glob('*')),f"unrequested staging storage {dimension}/{region}"
print('NEXUS42_LEGACY_DISK_ENTITIES_OK',counts)
