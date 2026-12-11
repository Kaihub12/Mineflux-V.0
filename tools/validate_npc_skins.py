"""Validação de PNG RGBA 128x128 para o atlas UV Steve."""
from pathlib import Path
import struct
import zlib

root=Path("src/main/resources/assets/mineflux/textures/entity")
roles=("guide","merchant","engineer","curator","operator","progression")
for role in roles:
    path=root/f"npc_{role}.png"
    raw=path.read_bytes()
    assert raw[:8]==b"\x89PNG\r\n\x1a\n",path
    assert raw[12:16]==b"IHDR",path
    assert struct.unpack(">IIBBBBB",raw[16:29])==(128,128,8,6,0,0,0),f"{path}: esperado PNG 128x128 RGBA sem entrelaçamento"
    pos=8
    chunks=[]
    while pos<len(raw):
        size=struct.unpack(">I",raw[pos:pos+4])[0]
        tag=raw[pos+4:pos+8]
        data=raw[pos+8:pos+8+size]
        crc=struct.unpack(">I",raw[pos+8+size:pos+12+size])[0]
        assert zlib.crc32(tag+data)==crc,f"{path}: CRC inválido"
        if tag==b"IDAT":chunks.append(data)
        pos+=size+12
        if tag==b"IEND":break
    assert len(zlib.decompress(b"".join(chunks)))==128*(128*4+1),path
    print(f"OK {path}: 128x128 RGBA")
