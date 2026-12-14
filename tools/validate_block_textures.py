"""Check real custom block assets before compiling the mod."""
from pathlib import Path
import struct
import zlib
NAMES=("steel_floor","steel_casing","hazard_stripe","flux_core","flux_panel","flux_steel_block","flux_steel_tiles","flux_dark_bricks","flux_dark_panels","flux_beam","flux_reinforced_frame","flux_machine_casing","flux_gear_block","flux_pipe","flux_conduit","flux_hazard_panel","flux_core_block","flux_core_glass","flux_arcane_lamp","flux_rune_tile","flux_prism_block","flux_crystal_cluster","flux_reactor_shell","flux_library_panel","flux_market_trim","flux_sanctuary_trim","flux_garden_stone")
BULK = {"flux_"+n for n in ("steel_block", "steel_tiles", "dark_panels", "dark_bricks", "machine_casing", "reactor_shell")}
EXTRA = tuple(f"{name}_{i}" for name in sorted(BULK) for i in (1, 2))
for name in NAMES + EXTRA:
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
    rows = zlib.decompress(data)
    assert len(rows)==64*(1+64*4),p
    if name in NAMES[5:] + EXTRA:
        # The procedural generator writes unfiltered RGBA scanlines.
        assert not any(rows[::257]),p
        alpha = set(rows[y*257+4+x*4] for y in range(64) for x in range(64))
        if name == "flux_core_glass":
            assert 0 < min(alpha) < max(alpha) < 100,p
        else:
            assert alpha == {255},p
print("OK: 39 64x64 RGBA block textures, CRC and pixel data validated")

# Verify all new material resource references and bilingual labels.
import json
root=Path("src/main/resources/assets/mineflux")
for name in NAMES[5:]:
    variants = json.loads((root/"blockstates"/(name+".json")).read_text())["variants"][""]
    if name in BULK:
        ids = [name, name+"_1", name+"_2"]
        assert [v["model"] for v in variants] == ["mineflux:block/"+i for i in ids],name
        assert [v["weight"] for v in variants] == [4,1,1],name
        assert len({(root/"textures/block"/(i+".png")).read_bytes() for i in ids}) == 3,name
    else:
        assert variants["model"]=="mineflux:block/"+name
    assert json.loads((root/"models/block"/(name+".json")).read_text())["textures"]["all"]=="mineflux:block/"+name
    assert json.loads((root/"models/item"/(name+".json")).read_text())["parent"]=="mineflux:block/"+name
    assert (root.parent.parent/"data/mineflux/loot_table/blocks"/(name+".json")).is_file()
    for locale in ("pt_br","en_us"):
        assert "block.mineflux."+name in json.loads((root/"lang"/(locale+".json")).read_text(encoding="utf-8"))
for name in EXTRA:
    model = json.loads((root/"models/block"/(name+".json")).read_text())
    assert model["textures"]["all"] == "mineflux:block/"+name,name
assert json.loads((root/"models/block/flux_core_glass.json").read_text())["render_type"] == "minecraft:translucent"
