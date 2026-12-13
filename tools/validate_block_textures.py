"""Check real custom block assets before compiling the mod."""
from pathlib import Path
import struct
import zlib
NAMES=("steel_floor","steel_casing","hazard_stripe","flux_core","flux_panel")
for name in NAMES:
    p=Path("src/main/resources/assets/mineflux/textures/block")/(name+".png")
    raw=p.read_bytes()
    assert raw[:8]==b"\x89PNG\r\n\x1a\n", p
    assert struct.unpack(">IIBBBBB",raw[16:29])==(64,64,8,6,0,0,0),p
    pos=8
    data=b""
    while pos<len(raw):
        size=struct.unpack(">I",raw[pos:pos+4])[0]
        typ=raw[pos+4:pos+8]
        content=raw[pos+8:pos+8+size]
        assert zlib.crc32(typ+content)&0xffffffff==struct.unpack(">I",raw[pos+8+size:pos+12+size])[0],p
        if typ==b"IDAT":data+=content
        pos+=size+12
    assert len(zlib.decompress(data))==64*(1+64*4),p
print("OK: five 64x64 RGBA block textures, CRC and pixel data validated")
