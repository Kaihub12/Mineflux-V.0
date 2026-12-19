"""Seis emblemas físicos. Execute --write para regenerar ou --check para comparar os recursos (sem Pillow)."""
import argparse
import itertools
import json
import struct
import zlib
from pathlib import Path
from zipfile import ZipFile

ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/"src/main/resources"
ASSETS=Path("assets/mineflux")
# Silhuetas distintas, sem texto, seta ou dependência da cor. Cada célula vira um mosaico 4x4.
# Os negativos abertos são deliberados: continuam separando peças a distância.
MOTIFS={
 "reactor": ("Selo da Fenda", "Rift seal", "#a7dedc", """
......#......
.....##......
....###...#..
...####..##..
..####..####.
.####...####.
####...######
.###...#####.
..##..#####..
...#..####...
.....####....
.....###.....
.....#......."""),
 "market": ("Selo da Balança", "Trade scales seal", "#ffe39c", """
......#......
.....###.....
.###########.
...#..#..#...
..#.#.#.#.#..
..#.#.#.#.#..
.#...#.#...#.
#######.#####
.###..#..###.
......#......
.....###.....
....#####....
...#######..."""),
 "workshop": ("Selo da Bigorna", "Anvil seal", "#ffcfac", """
.............
.......##....
......###....
......##.....
.###..######.
#############
.###########.
...########..
.....#####...
......###....
.....#####...
....#######..
...#########."""),
 "archive": ("Selo do Pavilhão", "Archive seal", "#ecccf8", """
.............
.#######.....
.#.....###...
.#.#########.
.#.#.......#.
.#.#...#...#.
.#.#..###..#.
.#.#.#####.#.
.###..###..#.
...#...#...#.
...#.......#.
...#########.
............."""),
 "portal": ("Selo das Galerias", "Gallery seal", "#c7e8ff", """
...#######...
..#########..
.###.....###.
###.......###
##...###...##
##..##.##..##
##..#...#..##
##..#...#..##
##..#...#..##
##..#...#..##
##..#...#..##
###.......###
####.....####"""),
 "garden": ("Selo das Raízes", "Root seal", "#d7efb1", """
......#......
.....###.....
..##.###.##..
.###########.
####..#..####
.####.#.####.
..#########..
.....###.....
.....###.....
.....###.....
....#####....
..###.#.###..
.##...#...##.""")
}
def digest_rows(rows):
    lines=rows.strip().splitlines()
    assert len(lines)==13 and {len(r) for r in lines}=={13}
    assert all(set(r)<={'.','#'} for r in lines)
    return {(x,y) for y,line in enumerate(lines) for x,c in enumerate(line) if c=='#'}

# Norte é o topo da textura vanilla na face UP. Girar o desenho para a chegada real:
# ao sul → Mercado; a oeste → Arquivo; a leste → Galeria. Os outros entram pelo sul olhando norte.
CLOCKWISE={"market":2,"archive":3,"portal":1}
def oriented(rows,name):
    cells=digest_rows(rows)
    for _ in range(CLOCKWISE.get(name,0)):
        cells={(12-y,x) for x,y in cells}
    return cells

def texture(rows,accent,name):
    cells=oriented(rows,name)
    ink=bytes.fromhex(accent[1:])
    raw=bytearray()
    for y in range(64):
        raw.append(0)
        for x in range(64):
            # Um trilho de latão e quatro rebites unificam a família, sem competir com o símbolo.
            edge=min(x,y,63-x,63-y)
            if edge<=1: c=(21,27,37)
            elif edge==2: c=(91,78,60)
            elif edge in (3,4): c=(156,130,94) if x+y<64 else (119,96,68)
            elif (x in (5,6,57,58)) and (y in (5,6,57,58)): c=(225,210,168)
            else:
                grain=((19*x+7*y+(x*y)%17)%7)-3
                c=(34+grain,40+grain,50+grain)
            sx,sy=x-6,y-6
            if (sx//4,sy//4) in cells:
                # Bisel apenas na aresta do símbolo (não transforme cada tijolo em um ponto).
                bright=11 if ((sx//4,(sy-1)//4) not in cells or ((sx-1)//4,sy//4) not in cells) else 0
                shadow=23 if ((sx//4,(sy+1)//4) not in cells or ((sx+1)//4,sy//4) not in cells) else 0
                k=bright-shadow+((x+y)%5)-2
                c=tuple(max(0,min(255,v+k)) for v in ink)
            raw.extend((*c,255))
    def chunk(tag,body):
        data=tag+body
        return struct.pack(">I",len(body))+data+struct.pack(">I",zlib.crc32(data)&0xffffffff)
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack(">IIBBBBB",64,64,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')

def definitions():
    def js(obj):
        return (json.dumps(obj,indent=2,ensure_ascii=False)+'\n').encode()
    for name,(pt,en,accent,rows) in MOTIFS.items():
        block="district_seal_"+name
        identifier="mineflux:"+block
        model="mineflux:block/"+block
        yield ASSETS/f"textures/block/{block}.png",texture(rows,accent,name)
        yield ASSETS/f"blockstates/{block}.json",js({"variants":{"":{"model":model}}})
        yield ASSETS/f"models/block/{block}.json",js({"parent":"minecraft:block/cube_bottom_top","textures":{
            "top":model,"bottom":"mineflux:block/flux_steel_block","side":"mineflux:block/flux_steel_tiles"}})
        yield ASSETS/f"models/item/{block}.json",js({"parent":model})
        yield Path(f"data/mineflux/loot_table/blocks/{block}.json"),js({"type":"minecraft:block","pools":[{
            "rolls":1,"entries":[{"type":"minecraft:item","name":identifier}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})

def check_pixels(png):
    off=8; raw=bytearray()
    while off<len(png):
        size=int.from_bytes(png[off:off+4],"big"); t=png[off+4:off+8]; d=png[off+8:off+8+size]
        assert int.from_bytes(png[off+8+size:off+12+size],"big")==zlib.crc32(t+d)&0xffffffff
        if t==b"IDAT":raw.extend(d)
        off+=12+size
    decoded=zlib.decompress(raw)
    def luminance(x,y):
        i=y*257+x*4+1;r,g,b=decoded[i:i+3]
        return (299*r+587*g+114*b)/1000
    mask=frozenset((x,y) for y in range(13) for x in range(13) if luminance(8+x*4,8+y*4)>145)
    return mask

def run(write=False,jar=None):
    read=(lambda p:jar.read(p.as_posix())) if jar else (lambda p:(RES/p).read_bytes())
    for path,data in definitions():
        if write:
            (RES/path).parent.mkdir(parents=True,exist_ok=True);(RES/path).write_bytes(data)
        else: assert read(path)==data, f"Recurso divergente: {path}"
    masks=[]
    for name,(pt,en,_,rows) in MOTIFS.items():
        masks.append(check_pixels(read(ASSETS/f"textures/block/district_seal_{name}.png")))
        assert masks[-1]==oriented(rows,name), f"Símbolo perdeu contraste: {name}"
    for a,b in itertools.combinations(masks,2):
        # Nem inversão de orientação nem remoção da cor deve confundir duas silhuetas.
        for _ in range(4):
            assert len(a^b)>=27,"Símbolos semelhantes em escala de cinza"
            b={(12-y,x) for x,y in b}
    for i,locale in enumerate(("pt_br","en_us")):
        lang=json.loads(read(ASSETS/f"lang/{locale}.json"))
        for name,labels in MOTIFS.items():
            assert lang["block.mineflux.district_seal_"+name]==labels[i]
            assert lang["lore.mineflux."+name] and lang["lore.mineflux.hint"]
    print("OK: 6 brasões, 30 recursos, 15 pares em quatro orientações e 2 idiomas"+(" no JAR." if jar else " na origem."))

if __name__=="__main__":
    ap=argparse.ArgumentParser(description=__doc__)
    group=ap.add_mutually_exclusive_group(required=True)
    group.add_argument("--write",action="store_true");group.add_argument("--check",action="store_true");group.add_argument("--jar",type=Path)
    a=ap.parse_args()
    if a.jar:
        with ZipFile(a.jar) as jar:run(jar=jar)
    else:run(a.write)
