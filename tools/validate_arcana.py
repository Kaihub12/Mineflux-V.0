#!/usr/bin/env python3
"""Validate every Arcana texture and projection without external dependencies."""
import pathlib, struct, json, re, zlib
root=pathlib.Path("src/main/resources/assets/mineflux")
java=pathlib.Path("src/main/java/br/com/mineflux/core/FluxCard.java").read_text(encoding="utf8")
ids=[x.lower() for x in re.findall(r"^    ([A-Z_]+)\(\d+,",java,re.M)]
assert len(ids)==22 and len(set(ids))==22, ids
models=json.loads((root/"models/item/card_projection.json").read_text())
assert len(models["overrides"])==22
for i,card in enumerate(ids,1):
    f=root/"textures/gui/cards"/(card+".png")
    data=f.read_bytes()
    assert data[:8]==b"\x89PNG\r\n\x1a\n", f
    assert struct.unpack(">II",data[16:24])==(128,176), f
    off=8
    while off<len(data):
        n=struct.unpack(">I",data[off:off+4])[0]
        chunk=data[off+4:off+8+n]
        assert zlib.crc32(chunk)==struct.unpack(">I",data[off+8+n:off+12+n])[0], f
        off+=n+12
    assert off==len(data), f
    mapping=models["overrides"][i-1]
    assert mapping["predicate"]["mineflux:face"]==i and mapping["model"]=="mineflux:item/card_projection/"+card, card
    model=json.loads((root/"models/item/card_projection"/(card+".json")).read_text())
    assert model["textures"]["layer0"]=="mineflux:gui/cards/"+card, card
pt=json.loads((root/"lang/pt_br.json").read_text(encoding="utf8"))
en=json.loads((root/"lang/en_us.json").read_text(encoding="utf8"))
assert set(pt)==set(en), "PT-BR/EN-US divergem"
print("OK: 22 Arcanos, PNGs 128x176 com CRC válido, projeções e idiomas")
