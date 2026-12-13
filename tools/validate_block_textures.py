"""Check real custom block assets before compiling the mod."""
from pathlib import Path
import struct
import zlib
NAMES=("steel_floor","steel_casing","hazard_stripe","flux_core","flux_panel","flux_steel_block","flux_steel_tiles","flux_dark_bricks","flux_dark_panels","flux_beam","flux_reinforced_frame","flux_machine_casing","flux_gear_block","flux_pipe","flux_conduit","flux_hazard_panel","flux_core_block","flux_core_glass","flux_arcane_lamp","flux_rune_tile","flux_prism_block","flux_crystal_cluster","flux_reactor_shell","flux_library_panel","flux_market_trim","flux_sanctuary_trim","flux_garden_stone")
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
print("OK: 27 64x64 RGBA block textures, CRC and pixel data validated")

# Verify all new material resource references and bilingual labels.
import json
root=Path("src/main/resources/assets/mineflux")
for name in NAMES[5:]:
    assert json.loads((root/"blockstates"/(name+".json")).read_text())["variants"][""]["model"]=="mineflux:block/"+name
    assert json.loads((root/"models/block"/(name+".json")).read_text())["textures"]["all"]=="mineflux:block/"+name
    assert json.loads((root/"models/item"/(name+".json")).read_text())["parent"]=="mineflux:block/"+name
    assert (root.parent.parent/"data/mineflux/loot_table/blocks"/(name+".json")).is_file()
    for locale in ("pt_br","en_us"):
        assert "block.mineflux."+name in json.loads((root/"lang"/(locale+".json")).read_text(encoding="utf-8"))
