#!/usr/bin/env python3
"""Gera seis modelos montados em volumes independentes e seus atlas de pixel art."""
import json
import base64
import uuid
from copy import deepcopy
from io import BytesIO
from pathlib import Path
from PIL import Image, ImageColor, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mineflux"
FACES = ("north", "south", "east", "west", "up", "down")

# Carcaça, aço, face polida, ferragens, isolante, energia e brilho.
PALETTES = {
    "industrial_pickaxe": ("#202D37", "#495E70", "#91B2BD", "#CC9147", "#30404B", "#F8C975", "#FFF1CB"),
    "crystalline_pickaxe": ("#222747", "#464878", "#8A8AC2", "#C48F58", "#553B85", "#28CAE9", "#BDFAFF"),
    "volcanic_pickaxe": ("#2C2028", "#604250", "#AD726F", "#C68440", "#7D302A", "#FF7539", "#FFE596"),
    "plasma_drill": ("#252235", "#51466B", "#9B8DAE", "#CC9E58", "#593883", "#B563FF", "#F4D7FF"),
    "abyssal_extractor": ("#1A313B", "#365869", "#79A6AA", "#A48759", "#234C58", "#39D9B4", "#C8FFEE"),
    "quantum_shredder": ("#28243A", "#504766", "#A69BBC", "#CE9650", "#6F3299", "#BC56FF", "#EFC7FF"),
}
MATERIALS = ("shadow", "metal", "edge", "brass", "insulator", "energy", "spark", "grip",
             "vents", "plate", "core", "blue")


def shade(rgb, factor):
    return tuple(max(0, min(255, round(v * factor))) for v in rgb)


def atlas(name, phase=0):
    colors = [ImageColor.getrgb(p) for p in PALETTES[name]]
    colors.extend((colors[0], colors[1], colors[1], colors[5], ImageColor.getrgb("#27DDFB")))
    img = Image.new("RGB", (64, 64))
    draw = ImageDraw.Draw(img)
    for i, (material, color) in enumerate(zip(MATERIALS, colors)):
        ox, oy = i % 8 * 8, i // 8 * 8
        draw.rectangle((ox, oy, ox+7, oy+7), fill=shade(color, .8))
        draw.rectangle((ox+1, oy+1, ox+6, oy+6), fill=color)
        draw.line((ox, oy, ox+7, oy), fill=shade(color, 1.28))
        draw.line((ox, oy, ox, oy+6), fill=shade(color, 1.16))
        draw.line((ox+1, oy+7, ox+7, oy+7), fill=shade(color, .61))
        draw.line((ox+7, oy+1, ox+7, oy+7), fill=shade(color, .72))
        if material == "grip":
            for x in (2, 4, 6):
                draw.line((ox+x, oy+1, ox+x, oy+6), fill=shade(colors[1], .80))
        elif material == "vents":
            for y in (2, 4, 6):
                draw.line((ox+1, oy+y, ox+6, oy+y), fill=colors[0])
                draw.point((ox+5, oy+y), fill=colors[5])
        elif material in ("energy", "core", "blue"):
            draw.polygon([(ox+1, oy+4), (ox+4, oy+1), (ox+6, oy+3), (ox+4, oy+6)], fill=shade(color, 1.25))
            draw.line((ox+2, oy+4, ox+4, oy+2), fill=shade(color, 1.70))
            draw.point((ox+4, oy+3), fill=colors[6] if material != "blue" else "#C6FCFF")
        elif material in ("plate", "brass"):
            for x, y in ((1, 1), (6, 6)):
                draw.point((ox+x, oy+y), fill=shade(color, 1.48))
                draw.point((ox+x, oy+y+1), fill=shade(color, .55))
        else:
            for x, y in ((2, 5), (4, 2), (5, 4)):
                draw.point((ox+x, oy+y), fill=shade(color, 1.11))
    # Six material rows for the light direction and machining marks on each face.
    for face in range(6):
        for i, material in enumerate(MATERIALS):
            tile = img.crop((i%8*8, i//8*8, i%8*8+8, i//8*8+8))
            if face % 2:
                tile = tile.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
            if material in ("energy", "core", "blue"):
                brush = ImageDraw.Draw(tile)
                k = (face + phase * 2) % 8
                brush.line((k, 1, k-2, 6), fill=colors[6])
            elif face > 1:
                ImageDraw.Draw(tile).line((2, 5, 4, 5), fill=shade(colors[i], .87))
            yield face, i, tile

def sheet(name, phase=0):
    image = Image.new("RGB", (64,64))
    for face, index, tile in atlas(name, phase):
        # Twelve materials × six sides fit in two 64px layers using shared opposite facets.
        slot = index + (face % 5) * 12
        image.paste(tile, (slot%8*8, slot//8*8))
    return image


def uv(material, face):
    tile = MATERIALS.index(material) + (FACES.index(face) % 5) * 12
    x, y = tile % 8 * 2, tile // 8 * 2
    return [x + .05, y + .10, x + 1.95, y + 1.90]


class Equipment:
    def __init__(self, name):
        self.name = name
        self.parts = []

    def part(self, label, start, end, material, **faces):
        self.parts.append({
            "name": label,
            "from": start,
            "to": end,
            "faces": {face: {"uv": uv(faces.get(face, material), face),
                             "texture": "#pulse" if faces.get(face, material) in ("energy", "core", "blue") else "#atlas"} for face in FACES},
        })

    def shaft(self, core="energy", bands="brass", broad=False):
        r = 1.26 if broad else 1.02
        self.part("Corpo do cabo", (8-r, 1.8, 6.9), (8+r, 11.2, 9.1), "metal", east="plate", west="plate")
        self.part("Empunhadura", (6.7, 2.2, 6.6), (9.3, 5.85, 9.4), "grip")
        self.part("Trilho traseiro", (7.5, 5.3, 6.65), (8.5, 10.4, 6.9), "edge")
        self.part("Canal de energia", (7.63, 5.9, 9.1), (8.37, 10.15, 9.48), core)
        for y in (2, 5.2, 9.7):
            self.part("Abraçadeira do cabo", (6.48, y, 6.4), (9.52, y+.52, 9.62), bands)
        self.part("Ponteira fundida", (6.48, .5, 6.38), (9.52, 1.95, 9.62), "plate")
        self.part("Célula inferior", (7.05, .15, 6.86), (8.95, 1.08, 9.14), core)

    def motor(self, core="core", wide=2.0, thick=2.0):
        self.part("Carcaça da cabeça", (8-wide, 10.1, 8-thick), (8+wide, 14.0, 8+thick),
                  "metal", east="vents", west="vents", up="plate")
        for sign in (-1, 1):
            z = 8 + sign * thick
            a, b = sorted((z, z + sign*.35))
            self.part("Blindagem frontal", (6.5, 10.55, a), (9.5, 13.6, b), "brass")
            a, b = sorted((z + sign*.31, z + sign*.72))
            self.part("Janela do núcleo", (7, 11.1, a), (9, 13.1, b), core)
            for y in (10.5, 13.28):
                self.part("Travessa da janela", (6.58, y, a), (9.42, y+.42, b), "plate")

    def arc(self, arc, teeth="edge"):
        for i, (x0, y0, x1, y1, z) in enumerate(arc):
            self.part("Segmento da lâmina", (x0, y0, 8-z), (x1, y1, 8+z), "metal", up="plate",
                      north="edge", south="edge")
            self.part("Fio da lâmina", (x0+.1, y0-.36, 7.32), (x1-.06, y0+.12, 8.68), teeth)
            if i % 2 == 0:
                self.part("Nervura da lâmina", (x0+.12, y1-.40, 7.24), (x1-.09, y1+.02, 8.76), "shadow")

    def drill(self, radii, start=9.65, bit="edge", ring="energy"):
        x = start
        for i, (length, r) in enumerate(radii):
            material = "metal" if i < 2 else bit
            self.part("Estágio da broca", (x, 12-r, 8-r), (x+length, 12+r, 8+r), material,
                      east="edge", up="plate")
            if r > .8:
                self.part("Anel do rotor", (x+.08, 12-r-.28, 8-r-.28),
                          (x+.37, 12+r+.28, 8+r+.28), "insulator", north=ring, south=ring, up=ring)
            x += length

    def mechanisms(self):
        p = self.part
        if self.name == "industrial_pickaxe":
            for z in (5.85, 10.15):
                p("Cubo da engrenagem", (7,11.2,z-.3),(9,13.2,z+.3),"brass")
                for angle in (0,45,-45):
                    p("Dentes opostos", (6.45,11.85,z-.35),(9.55,12.55,z+.35),"brass")
                    self.parts[-1]["rotation"] = {"origin":[8,12.2,z],"axis":"z","angle":angle}
            for x in (6.1,9.35):
                p("Pistão hidráulico",(x,7.7,7.6),(x+.55,11,8.4),"edge")
                p("Camisa do pistão",(x-.18,7.5,7.4),(x+.72,9,8.6),"brass")
        elif self.name == "plasma_drill":
            for i,r in enumerate((2.2,1.75,1.32,.94)):
                x=10.25+i*1.1
                p("Lâmina helicoidal",(x,12-r,8-r),(x+.56,12+r,8+r),"edge", east="vents")
                self.parts[-1]["rotation"]={"axis":"x","angle":(22.5,45,-22.5,0)[i],"origin":[x,12,8]}
            for x in (3.6,7.8):
                p("Suporte da alça",(x,13,7.45),(x+.6,15.45,8.55),"edge")
            p("Alça de controle",(3.45,15.2,7.2),(8.55,15.9,8.8),"grip")
        elif self.name == "abyssal_extractor":
            for x,y,z in ((.6,11.6,9.6),(3.2,12.1,10.35),(2,15.6,7.7)):
                p("Fragmento em suspensão",(x,y,z),(x+.75,y+1,z+.8),"energy")
        elif self.name == "quantum_shredder":
            for z in (4.8,10.4):
                p("Longarina estabilizadora",(5.8,11.6,z),(10.3,12.1,z+.7),"brass")
                for x in (5.55,9.85):
                    p("Garra do estabilizador",(x,11.4,min(z,7)),(x+.65,12.4,max(z+.7,8.8)),"plate")
        elif self.name == "volcanic_pickaxe":
            for x in (2.9,5,10.4,12.45):
                p("Escama de obsidiana",(x,12.9,6.05),(x+1,14.35,9.95),"shadow", east="energy")
        elif self.name == "crystalline_pickaxe":
            for x,y in ((1.25,9.2),(3.15,11.4),(12.35,11.55)):
                p("Faca de cristal",(x,y,7.2),(x+.9,y+2.15,8.8),"blue",west="insulator")
                self.parts[-1]["rotation"]={"axis":"z","angle":-22.5,"origin":[x,y,8]}

    def write(self):
        self.mechanisms()
        texture = sheet(self.name)
        texture.save(ROOT / f"textures/item/{self.name}.png")
        pulse = Image.new("RGB", (64,256))
        for frame in range(4):
            pulse.paste(sheet(self.name, frame), (0, frame*64))
        pulse_path = ROOT / f"textures/item/{self.name}_pulse.png"
        pulse.save(pulse_path)
        Path(str(pulse_path)+".mcmeta").write_text(json.dumps({"animation": {"width":64,"height":64,"frametime":3}}))
        skin = f"mineflux:item/{self.name}"
        display = {
            "gui": {"rotation": [19, -34, -20], "translation": [0, 0, 0], "scale": [.88, .88, .88]},
            "ground": {"translation": [0, 2, 0], "scale": [.48, .48, .48]},
            "fixed": {"rotation": [8, -22, -11], "scale": [.92, .92, .92]},
            "thirdperson_righthand": {"rotation": [0, -85, 25], "translation": [0, 3, .5], "scale": [.9, .9, .9]},
            "thirdperson_lefthand": {"rotation": [0, 85, -25], "translation": [0, 3, .5], "scale": [.9, .9, .9]},
            "firstperson_righthand": {"rotation": [10, -65, 21], "translation": [1.05, 2.3, .5], "scale": [.76, .76, .76]},
            "firstperson_lefthand": {"rotation": [10, 65, -21], "translation": [1.05, 2.3, .5], "scale": [.76, .76, .76]},
        }
        data = {"gui_light": "side", "textures": {"atlas": skin, "pulse": skin+"_pulse", "particle": skin},
                "elements": self.parts, "display": display}
        path = ROOT / f"models/item/{self.name}.json"
        if self.name == "plasma_drill":
            poses = []
            for frame in range(1,4):
                pose = deepcopy(data)
                for element in pose["elements"]:
                    if element["name"] == "Lâmina helicoidal":
                        rot = element["rotation"]
                        rot["angle"] = ((rot["angle"] + 22.5*frame + 45) % 90) - 45
                variant = self.name + "_rotor_" + str(frame)
                path.with_name(variant+".json").write_text(json.dumps(pose,ensure_ascii=False,indent=2))
                poses.append({"predicate":{"mineflux:rotor":frame/4},"model":"mineflux:item/"+variant})
            data["overrides"] = poses
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
        editable = ROOT.parents[4] / "models" / "blockbench"
        editable.mkdir(parents=True, exist_ok=True)
        def uid(key):
            return str(uuid.uuid5(uuid.NAMESPACE_URL, "mineflux/"+self.name+"/"+key))
        cubes = deepcopy(self.parts)
        for index,cube in enumerate(cubes):
            cube["uuid"] = uid(str(index))
            rot = cube.pop("rotation", None)
            cube["origin"] = rot["origin"] if rot else [8,8,8]
            cube["rotation"] = [rot["angle"] if rot and axis==rot["axis"] else 0 for axis in "xyz"]
            cube["type"] = "cube"
            cube["box_uv"] = False
            for face in cube["faces"].values():
                face["texture"] = int(face["texture"] == "#pulse")
                face["uv"] = [v*4 for v in face["uv"]]
        textures = []
        for index,(suffix,img) in enumerate((("",texture),("_pulse",pulse))):
            buffer=BytesIO()
            img.save(buffer, "PNG")
            textures.append({"name":self.name+suffix+".png","id":("atlas","pulse")[index],"namespace":"mineflux",
                "folder":"item","uuid":uid(suffix+"texture"),"mode":"bitmap","uv_width":64,"uv_height":64,
                "frame_time":3,"source":"data:image/png;base64,"+base64.b64encode(buffer.getvalue()).decode()})
        project={"meta":{"format_version":"4.10","model_format":"java_block","box_uv":False},
                 "name":self.name,"resolution":{"width":64,"height":64},"elements":cubes,
                 "outliner":[c["uuid"] for c in cubes],"textures":textures,"display":display}
        (editable/(self.name+".bbmodel")).write_text(json.dumps(project,ensure_ascii=False,indent=2))



def industrial():
    model = Equipment("industrial_pickaxe")
    model.shaft()
    model.motor("energy", 1.65, 1.55)
    model.arc([(1.1, 10.25, 2.5, 12, .85), (2.35, 11.3, 4.3, 13.1, 1),
               (4, 12.45, 6.7, 14.15, 1.14), (9.3, 12.45, 12, 14.15, 1.14),
               (11.8, 11.4, 13.55, 13.1, 1), (13.35, 10.35, 14.7, 12, .8)], "brass")
    model.part("Tampa superior rebitada", (6.5, 14, 6.7), (9.5, 14.62, 9.3), "brass")
    return model


def crystalline():
    model = Equipment("crystalline_pickaxe")
    model.shaft("blue")
    model.motor("blue", 1.63, 1.63)
    model.arc([(.9, 9.6, 2.15, 11.6, .7), (2, 10.85, 3.55, 12.9, 1.0),
               (3.35, 12.25, 5.2, 14, 1.3), (4.9, 13, 7.2, 14.6, 1.35),
               (9.4, 12.6, 12.25, 14.1, 1.35), (11.9, 12, 14.25, 13.1, 1)], "blue")
    for x, y, z, height in ((6.15, 14.0, 7.17, 1.53), (8.3, 13.9, 6.59, 1.96), (10.4, 13.7, 8.42, 1.18)):
        model.part("Prisma mineral", (x, y, z), (x+1.22, y+height-.3, z+1.34), "insulator", south="energy")
        model.part("Ponta do prisma", (x+.26, y+height-.3, z+.28), (x+.94, y+height, z+1.04), "spark")
    return model


def volcanic():
    model = Equipment("volcanic_pickaxe")
    model.shaft("energy", broad=True)
    model.motor("core", 2.1, 2.0)
    model.arc([(.8, 9.5, 2.75, 12.8, 1.30), (2.35, 10.4, 4.7, 13.9, 1.65),
               (4.35, 11.65, 6.8, 14.25, 1.89), (9.3, 11.65, 11.9, 14.25, 1.88),
               (11.55, 10.6, 14.0, 13.64, 1.64), (13.4, 9.6, 15.2, 12.55, 1.26)], "energy")
    for x in (3.1, 5.3, 10, 12.3):
        model.part("Câmara térmica", (x, 12, 9.36), (x+1, 13.1, 9.8), "energy")
    model.part("Tampa das câmaras", (5.9, 14, 6.3), (10.1, 14.67, 9.7), "shadow", up="vents")
    return model


def plasma():
    model = Equipment("plasma_drill")
    model.shaft()
    model.motor("core", 2.2, 2.24)
    model.part("Bateria traseira", (3.1, 9.85, 5.95), (6.22, 13.55, 10.05), "shadow", south="vents", up="plate")
    model.part("Batente da bateria", (2.45, 10.35, 6.4), (3.46, 13.17, 9.6), "plate", west="blue")
    model.part("Dissipador do motor", (6.2, 13.65, 6.4), (9.4, 14.7, 9.6), "vents")
    model.drill([(1.42, 2.05), (1.14, 1.69), (1.04, 1.26), (.88, .87), (.63, .57), (.73, .28)],
                start=10.0)
    return model


def abyssal():
    model = Equipment("abyssal_extractor")
    model.shaft("energy", broad=True)
    model.motor("core", 1.8, 2.25)
    model.arc([(1.0, 13.75, 2.3, 15.2, .94), (2.1, 13.4, 4.1, 14.75, 1.14),
               (3.8, 12.8, 6.65, 14.22, 1.46)], "energy")
    model.arc([(1.0, 9.05, 2.3, 10.5, .94), (2.1, 9.45, 4.0, 11.1, 1.14),
               (3.8, 10.1, 6.65, 11.78, 1.47)], "energy")
    for z in (6.02, 9.98):
        model.part("Dobradiça de extração", (4.55, 10.45, z-.51), (7.1, 13.93, z+.51), "plate", south="vents")
    model.part("Contrapeso", (9.5, 10.95, 6.26), (13.6, 13.25, 9.74), "shadow", east="brass")
    model.part("Bocal coletor", (12.7, 11.45, 6.7), (14.4, 12.83, 9.3), "energy")
    return model


def quantum():
    model = Equipment("quantum_shredder")
    model.shaft("energy")
    model.motor("blue", 2.15, 2.23)
    model.arc([(.38, 9.03, 1.7, 10.6, .72), (1.53, 10.15, 2.94, 12.1, 1.05),
               (2.75, 11.45, 4.5, 13.44, 1.37), (4.27, 12.4, 6.5, 14.25, 1.63)], "blue")
    model.part("Canal de retorno", (3.4, 14.28, 6.8), (8.2, 15.25, 9.2), "metal", up="brass")
    model.part("Ancoragem superior", (6.7, 13.92, 6.64), (8.73, 15.65, 9.36), "brass")
    model.drill([(1.33, 1.95), (1.23, 1.67), (1.01, 1.25), (.89, .86), (.66, .49), (.64, .23)],
                start=9.92, bit="edge", ring="energy")
    for x, y, z in ((6.16, 10.38, 10), (9.3, 12.7, 10), (6.16, 12.7, 5.39), (9.3, 10.38, 5.39)):
        model.part("Fixador de latão", (x, y, z), (x+.53, y+.75, z+.58), "brass")
    return model


if __name__ == "__main__":
    # Quantum V2 is sourced from its complete Blockbench file and has a dedicated importer.
    for design in (industrial, crystalline, volcanic, plasma, abyssal):
        design().write()
    from import_quantum_v2 import main as import_quantum_v2
    import_quantum_v2()
