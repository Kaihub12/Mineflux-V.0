"""Contrato visual 0.48: use --source antes do Gradle; validate() lê os bytes do JAR."""
from collections import Counter
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct
import zlib
from zipfile import ZipFile

ROOT = "assets/mineflux/"
ITEM = ROOT + "models/item/infinity_gauntlet"
FACES = {"north", "south", "east", "west", "up", "down"}


def need(ok, context):
    if not ok:
        raise ValueError("Manopla: " + context)


def model_path(i):
    return ITEM + ("_" + str(i) if i else "") + ".json"


def gem_uv(i):
    material = 8 + i
    u, v = 4 * (material % 4), 4 * (material // 4)
    return (u, v, u + 4, v + 4)


def geometry(cube):
    return tuple(cube["from"]), tuple(cube["to"])


def check_atlas(png):
    """Leia o PNG nativo: o cabeçalho e UVs válidos não garantem que haja seis cores."""
    need(png.startswith(b"\x89PNG\r\n\x1a\n") and png[12:16] == b"IHDR" and
         len(png) >= 29 and struct.unpack(">IIBBBBB", png[16:29]) == (64, 64, 8, 6, 0, 0, 0),
         "atlas não é RGBA 64×64 sem entrelaçamento")
    pos, compressed, end = 8, bytearray(), False
    while pos + 12 <= len(png):
        length, = struct.unpack_from(">I", png, pos)
        tag = png[pos + 4:pos + 8]
        stop = pos + 8 + length
        need(stop + 4 <= len(png), "atlas truncado")
        data = png[pos + 8:stop]
        need(zlib.crc32(tag + data) == struct.unpack_from(">I", png, stop)[0], "CRC inválido no atlas")
        pos = stop + 4
        if tag == b"IDAT":
            compressed.extend(data)
        if tag == b"IEND":
            end = True
            break
    need(end and pos == len(png), "fim do atlas ausente ou inválido")
    raw = zlib.decompress(compressed)
    need(len(raw) == 64 * 257, "tamanho das linhas do atlas")
    rows = []
    previous = bytearray(256)
    for row in range(64):
        f = raw[row * 257]
        need(0 <= f <= 4, "filtro PNG inválido")
        line = bytearray(raw[row * 257 + 1:(row + 1) * 257])
        for j in range(256):
            a, b, c = line[j-4] if j >= 4 else 0, previous[j], previous[j-4] if j >= 4 else 0
            if f == 4:
                p = a + b - c
                da, db, dc = abs(p-a), abs(p-b), abs(p-c)
                bias = a if da <= db and da <= dc else b if db <= dc else c
            else:
                bias = (0, a, b, (a+b)//2)[f]
            line[j] = (line[j] + bias) & 255
        need(all(a == 255 for a in line[3::4]), "atlas com pixel transparente")
        rows.append(line)
        previous = line
    # Identidade visual escolhida: compare RGBA decodificado, nunca a compressão do PNG.
    need(hashlib.sha256(b"".join(rows)).hexdigest() ==
         "08c4912290dbd5500cadf5fa699628427299ede7b0bb16d2887fcaee3f74b233",
         "atlas diverge da paleta e textura originais da 0.47")
    centers = []
    for i in range(8, 14):
        x, y = (i % 4) * 16 + 8, (i // 4) * 16 + 8
        color = tuple(rows[y][4*x:4*x+3])
        need(max(color) - min(color) >= 32, "pedra sem cor identificável")
        centers.append(color)
    need(len(set(centers)) == 6, "duas pedras compartilham a mesma cor")
    # Contraste mediano de regiões inteiras, não apenas um pixel decorativo no atlas.
    def luma(i):
        vals = []
        for y in range((i//4)*16, (i//4+1)*16):
            for x in range((i%4)*16, (i%4+1)*16):
                rgb = (c/255 for c in rows[y][4*x:4*x+3])
                linear = [v/12.92 if v <= .04045 else ((v+.055)/1.055)**2.4 for v in rgb]
                vals.append(sum(w*v for w,v in zip((.2126,.7152,.0722), linear)))
        return sorted(vals)[len(vals)//2]
    need((luma(4)+.05)/(luma(6)+.05) >= 2, "filete de ouro e cavidade escura sem contraste")


def frontal_sampler(cubes):
    """Raycast dos materiais vistos pelo jogador no modelo frontal; só QA, não é captura do jogo."""
    solids = []
    negative, positive = ("west","down","north"), ("east","up","south")
    for cube in cubes:
        lo, hi = geometry(cube)
        q = cube.get("rotation")
        ij, co, si, origin = (0, 1), 1., 0., (0.,0.,0.)
        if q:
            ij = ((1,2),(2,0),(0,1))["xyz".index(q["axis"])]
            co, si = math.cos(math.radians(q["angle"])), math.sin(math.radians(q["angle"]))
            origin = q["origin"]
        def inverse(vec, ij=ij, co=co, si=si):
            vec = list(vec)
            i,j = ij
            vec[i], vec[j] = co*vec[i]+si*vec[j], -si*vec[i]+co*vec[j]
            return vec

        # O raio sempre aponta para -Z. A transformação inversa é afim; calcule-a uma vez.
        u,v,d = inverse((1,0,0)),inverse((0,1,0)),inverse((0,0,-1))
        zero = inverse((8-origin[0],8-origin[1],40-origin[2]))
        offset = [k+r for k,r in zip(zero, origin)]
        faces = cube["faces"]
        mats = {}
        for side in FACES:
            uv = faces[side]["uv"]
            mats[side] = int((uv[0]+uv[2])/8) + 4*int((uv[1]+uv[3])/8)
        solids.append((lo,hi,offset,u,v,d,mats))

    def sample(x,y):
        nearest, material = math.inf, None
        for lo,hi,o,u,v,d,mats in solids:
            enter, leave, face = 0., nearest, None
            for axis in range(3):
                t = o[axis]+u[axis]*x+v[axis]*y
                if abs(d[axis]) < 1e-9:
                    if not lo[axis] <= t <= hi[axis]: break
                    continue
                a,b = (lo[axis]-t)/d[axis], (hi[axis]-t)/d[axis]
                near,far,side = (a,b,negative[axis]) if a<b else (b,a,positive[axis])
                if near>enter:
                    enter,face = near,side
                leave = min(leave,far)
                if enter>leave: break
            else:
                if face is not None and enter <= nearest:
                    nearest,material = enter,mats[face]
        return material
    return sample


def check_art_direction(models):
    # Faixa central do bracelete vazio: o desenho pode mudar, mas não pode voltar a ser uma
    # pulseira de couro com duas fivelas no lugar do brasão dourado da 0.47.
    view = frontal_sampler(models[0]["elements"])
    cuff = Counter(view(x/4,y/4) for x in range(-23,24) for y in range(-37,-21))
    cuff.pop(None, None)
    need(sum(cuff.values()) and sum(cuff[m] for m in range(6))*2 >= sum(cuff.values()),
         "bracelete inicial perdeu a massa de metal frontal")
    # Nome/UV corretos não bastam se outra placa tapa toda a joia após a montagem.
    def gem_pixels(cubes):
        sample = frontal_sampler(cubes)
        return Counter(sample(x/3,y/3) for x in range(-20,24) for y in range(-12,18))
    full = models[6]["elements"]
    visible = gem_pixels(full)
    isolated = gem_pixels([c for c in full if not c.get("shade", True)])
    need(all(visible[m] >= 3 and visible[m]*2 >= isolated[m] for m in range(8,14)),
         "uma das seis joias fica encoberta na mão montada")


def check_resources(read):
    """read(nome lógico) -> bytes; mesmo contrato para diretório ou ZIP."""
    atlas_path = ROOT + "textures/item/infinity.png"
    check_atlas(read(atlas_path))
    models = [json.loads(read(model_path(i))) for i in range(40)]
    need(models[0].get("overrides") == [
        {"predicate": {"custom_model_data": i}, "model": f"mineflux:item/infinity_gauntlet_{i}"}
        for i in range(1, 40)], "tabela de IDs 1–39 alterada")
    known_textures = {atlas_path}
    for i, model in enumerate(models):
        where = f"modelo {i}"
        cubes = model.get("elements", [])
        need(bool(cubes), where + " sem geometria")
        if i < 28 or i >= 34:
            need(model["textures"].get("metal") == "mineflux:item/infinity", where + " material")
        for n, cube in enumerate(cubes):
            point = f"{where}, elemento {n}"
            lo, hi = geometry(cube)
            need(len(lo) == len(hi) == 3 and all(-16 <= a < b <= 32 for a, b in zip(lo, hi)), point + " limites")
            rot = cube.get("rotation")
            if rot is not None:
                need(rot["angle"] in (-45, -22.5, 0, 22.5, 45) and rot["axis"] in ("x", "y", "z")
                     and len(rot["origin"]) == 3 and all(math.isfinite(x) for x in rot["origin"]), point + " rotação")
            need(set(cube["faces"]) == FACES, point + " faces")
            for face in cube["faces"].values():
                uv, key = face["uv"], face["texture"]
                need(len(uv) == 4 and all(0 <= v <= 16 for v in uv), point + " UV")
                need(key == "#metal" if i < 28 or i >= 34 else key.startswith("#"), point + " material da face")
                resource = model["textures"][key[1:]]
                need(resource.startswith("mineflux:"), point + " textura fora do mod")
                tex = ROOT + "textures/" + resource.split(":", 1)[1] + ".png"
                if tex not in known_textures:
                    need(read(tex).startswith(b"\x89PNG\r\n\x1a\n"), point + " PNG")
                    known_textures.add(tex)

    # Estados completos (0–7) e corpos aos quais as falanges são conectadas (8–14).
    # O modelo que o jogador escolheu tem seis encaixes octogonais fixos. Cada
    # desbloqueio troca uma coberta de couro por cinco facetas sólidas e um reflexo.
    # As placas e o brasão NÃO mudam. As âncoras são as unidades locais do rig Java.
    anchors = ((-1.355,3.86,3.48), (4.065,3.86,3.48), (1.355,3.86,3.48),
               (-4.065,3.86,3.48), (5.96,-.55,2.96), (0,-.14,3.94))
    def near_center(c, xyz):
        lo,hi = geometry(c)
        return all(abs((a+b)*.5 - (8+v)) <= .001 for a,b,v in zip(lo,hi,xyz))
    def material(c, uv):
        return all(tuple(face["uv"]) == uv for face in c["faces"].values())
    for index in range(15):
        stage = min(6, index if index < 8 else index-8)
        cubes = models[index]["elements"]
        expected = 186 if index == 7 else (168 if index < 7 else 122) + stage*5
        need(len(cubes) == expected, f"mudança de silhueta ou orçamento no modelo {index}")
        lit = [c for c in cubes if c.get("shade") is False]
        need(len(lit) == 5*stage, f"contagem de facetas no modelo {index}")
        for g,(x,y,z) in enumerate(anchors):
            # O berço escuro é formado por quatro barras (duas giradas a 45°).
            wells = [c for c in cubes if near_center(c,(x,y,z+.39)) and material(c,(8,4,12,8))]
            need(len(wells) == 4 and sum(bool(c.get("rotation")) for c in wells) == 2,
                 f"berço {g} fora da âncora no modelo {index}")
            caps = [c for c in cubes if near_center(c,(x,y,z+.60)) and material(c,(12,4,16,8))]
            stones = [c for c in lit if material(c,gem_uv(g))]
            need(len(caps) == int(g >= stage), f"tampa do engaste {g}, modelo {index}")
            need(len(stones) == (5 if g < stage else 0), f"facetas e preenchimento {g}, modelo {index}")
            if stones:
                need(sum(near_center(c,(x,y,z+.55)) for c in stones) == 4 and
                     sum(near_center(c,(x,y,z+.78)) for c in stones) == 1,
                     f"Joia {g} não encaixa na armação, modelo {index}")
    # A comparação canônica ignora formatação JSON. Assim o teste protege também
    # a vista no inventário, rotações, cores por face e o rig 0–27 acordado.
    canonical = json.dumps(models[:28],sort_keys=True,separators=(",",":")).encode()
    need(hashlib.sha256(canonical).hexdigest() ==
         "9df26deae8007a61197f027ec7ae7b2a54c877c49e526cda57fcead7ad420079",
         "a geometria/UV/pose estática difere do modelo original da 0.47")
    # ArsenalMotion pivota cada falange em coordenadas locais, não no centro arbitrário
    # do JSON. Permitir ornamentos novos, mas um único osso deve cobrir as duas pontas
    # internas do seu segmento; peças trocadas não podem passar pelo orçamento agregado.
    def covers(cube, a, b):
        lo, hi = geometry(cube)
        return all(lo[k] <= a[k] <= hi[k] and lo[k] <= b[k] <= hi[k] for k in range(3))

    for finger, height in enumerate((6.25, 7.7, 7.26, 5.7)):
        x = 8 + (finger - 1.5) * 2.71
        for segment in range(3):
            i = 15 + finger * 3 + segment
            y, z = 11.6 + segment * height / 3, 8 - .23 * segment
            a, b = (x, y + .2 * height / 3, z), (x, y + .8 * height / 3, z)
            need(any(covers(c, a, b) for c in models[i]["elements"]), f"falange {i} fora dos pivôs do rig")
    need(any(covers(c, (14.87, 8.5, 7.80), (14.87, 10.0, 7.80)) for c in models[27]["elements"]) and
         any(covers(c, (15.45, 10.65, 7.12), (15.45, 11.5, 7.12)) for c in models[27]["elements"]),
         "polegar fora dos pivôs do rig")
    # Modelos das duas máquinas não são peças da luva e não podem ser trocados entre si.
    need([len(models[i]["elements"]) for i in range(28, 34)] == [59, 122, 73, 30, 30, 24],
         "corpos, mandíbulas, rotor ou núcleo de máquina incompatíveis")
    for i in (31, 32):
        jaws = models[i]["elements"]
        y = sum((c["from"][1]+c["to"][1])*.5 for c in jaws) / len(jaws)
        need(y < 8 if i == 31 else y > 8, "mandíbulas da Abissal invertidas")
    for i in range(6):
        spark = models[34 + i]["elements"]
        need(len(spark) == 1 and spark[0].get("shade") is False and
             all(tuple(f["uv"]) == gem_uv(i) for f in spark[0]["faces"].values()), f"faísca {i}")
    check_art_direction(models)
    print("OK: 40 modelos, 6 encaixes fixos, 7 estágios físicos, armação e 2 máquinas preservadas")


def validate(jar):
    check_resources(jar.read)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    mode = cli.add_mutually_exclusive_group(required=True)
    mode.add_argument("--source", action="store_true")
    mode.add_argument("--jar", type=Path)
    args = cli.parse_args()
    if args.source:
        root = Path(__file__).resolve().parents[1] / "src/main/resources"
        check_resources(lambda name: (root / name).read_bytes())
    else:
        with ZipFile(args.jar) as jar:
            validate(jar)
