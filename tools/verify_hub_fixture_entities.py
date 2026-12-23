"""Read-only audit of UUID int arrays in the disposable server's entity region chunks."""
from pathlib import Path
import gzip, struct, sys, uuid, zlib
world = Path(sys.argv[1])
expected={"display":uuid.UUID("a0400712-c9f2-45a7-a1ba-bb135dd21b07"), "NPC":uuid.UUID("0bd0b637-814d-4284-b849-340009e5c1ef")}
assert (world / "mineflux-recovery-test.guard").read_text().startswith("MINEFLUX_DISPOSABLE_"), "not a test world"
counts={k:0 for k in expected}
for f in (world / "world/dimensions/mineflux/hub/entities").glob("r.*.mca"):
    data=f.read_bytes()
    if not data: continue  # an opened but unused vanilla region file has no location entries
    assert len(data)>=8192
    for i in range(0,4096,4):
        header=int.from_bytes(data[i:i+4],"big")
        if not header: continue
        offset=(header >> 8) * 4096
        length=struct.unpack_from(">I",data,offset)[0]
        kind=data[offset+4]; raw=data[offset+5:offset+4+length]
        assert 1<=kind<=3 and len(raw)==length-1
        decoded=gzip.decompress(raw) if kind==1 else zlib.decompress(raw) if kind==2 else raw
        for k,v in expected.items(): counts[k]+=decoded.count(b'\x0b\x00\x04UUID\x00\x00\x00\x04'+v.bytes)
assert all(v==1 for v in counts.values()),counts
print("HUB_RECOVERY_ENTITIES_OK",counts)
