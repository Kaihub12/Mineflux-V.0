#!/usr/bin/env python3
"""Gera os modelos 3D originais dos portais e fragmentos visuais do MineFlux."""
import base64
from io import BytesIO
import json
import math
from pathlib import Path
import uuid
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mineflux"

MINES = {
    "iron": ((49, 72, 88), (149, 190, 202), (34, 223, 249), (255, 220, 146)),
    "crystal": ((62, 42, 96), (178, 120, 238), (44, 224, 255), (250, 211, 255)),
    "magma": ((66, 39, 42), (203, 94, 51), (255, 105, 39), (255, 221, 115)),
    "glacial": ((53, 87, 119), (150, 216, 247), (137, 240, 255), (255, 255, 255)),
    "radioactive": ((55, 78, 55), (137, 190, 53), (180, 255, 46), (242, 255, 155)),
    "abyssal": ((28, 62, 75), (76, 151, 159), (44, 235, 187), (199, 255, 233)),
    "cosmic": ((56, 47, 93), (155, 127, 227), (199, 133, 255), (255, 231, 157)),
    "flux": ((35, 75, 88), (73, 195, 193), (73, 244, 255), (242, 255, 255)),
}

RARITIES = {
    "common": ((67, 54, 103), (176, 149, 226), (230, 208, 255)),
    "uncommon": ((33, 99, 82), (101, 235, 166), (218, 255, 233)),
    "rare": ((37, 78, 132), (90, 182, 255), (226, 248, 255)),
    "epic": ((115, 63, 38), (255, 164, 62), (255, 240, 173)),
}


def shade(color, factor):
    return tuple(max(0, min(255, round(c * factor))) for c in color)


def save_portal_textures(name, palette):
    frame, edge, energy, spark = palette
    directory = ROOT / "textures/item/portals"
    directory.mkdir(parents=True, exist_ok=True)
    obsidian = tuple(round(c * .38 + base * .62) for c, base in zip(frame, (31, 22, 43)))
    tile = Image.new("RGBA", (16, 16), (*obsidian, 255))
    d = ImageDraw.Draw(tile)
    d.rectangle((0, 0, 15, 15), outline=shade(obsidian, .55) + (255,))
    # Granulação escura e veios violetas sutis, no aspecto blocado da obsidiana.
    for x, y in ((2, 3), (5, 2), (10, 3), (13, 5), (3, 8), (8, 6),
                 (12, 9), (5, 12), (9, 13), (13, 14)):
        d.point((x, y), fill=shade(obsidian, 1.35) + (255,))
    d.line((6, 4, 7, 5, 8, 5), fill=shade(edge, .52) + (255,), width=1)
    d.line((10, 10, 11, 11), fill=shade(edge, .42) + (255,), width=1)
    tile.save(directory / f"{name}_frame.png")

    # Folhas verticais 16x16; o .mcmeta percorre o redemoinho em um ciclo contínuo.
    frame_count = 12
    dark = shade(energy, .22)
    mid = shade(energy, .55)
    sheet = Image.new("RGBA", (16, 16 * frame_count), (0, 0, 0, 255))
    seed = sum(name.encode("utf-8")) * .013
    for frame_index in range(frame_count):
        t = frame_index * (2 * math.pi / frame_count)
        frame_image = Image.new("RGBA", (16, 16), (*dark, 255))
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                radius = math.sqrt(dx * dx + dy * dy)
                angle = math.atan2(dy, dx)
                wave = math.sin(angle * 2.0 + radius * .78 - t + seed)
                color = spark if wave > .72 else energy if wave > .05 else mid if wave > -.58 else dark
                frame_image.putpixel((x, y), (*color, 255))
        d = ImageDraw.Draw(frame_image)
        # Brilho central e duas faíscas móveis fazem a rotação continuar legível em 16×16.
        cx = round(7.5 + 2.5 * math.cos(t + seed))
        cy = round(7.5 + 2.5 * math.sin(t + seed))
        d.point((cx, cy), fill=(255, 255, 255, 255))
        d.point(((cx + 5) % 16, (cy + 7) % 16), fill=spark + (255,))
        sheet.paste(frame_image, (0, frame_index * 16))
    sheet.save(directory / f"{name}_energy.png")
    (directory / f"{name}_energy.png.mcmeta").write_text(json.dumps({
        "animation": {"frametime": 2, "frames": list(range(frame_count)), "interpolate": False}
    }, indent=2) + "\n", encoding="utf-8")


def face_map(texture):
    return {face: {"uv": [0, 0, 16, 16], "texture": f"#{texture}"}
            for face in ("north", "south", "east", "west", "up", "down")}


def cube(name, start, end, texture, rotation=None):
    element = {"name": name, "from": start, "to": end, "faces": face_map(texture)}
    if rotation is not None:
        element["rotation"] = {"origin": [8, 8, 8], "axis": "z", "angle": rotation, "rescale": False}
    return element


def portal_elements(width=16, height=16):
    # Silhueta de portal do Nether: moldura retangular simples e campo preenchido.
    # Interior 8×12 mantém a proporção clássica 2:3 da abertura do portal vanilla.
    left, right = (1, 4), (12, 15)
    return [
        cube("obsidiana esquerda", [left[0], 0, 6], [left[1], height, 10], "frame"),
        cube("obsidiana direita", [right[0], 0, 6], [right[1], height, 10], "frame"),
        cube("obsidiana inferior", [left[1], 0, 6], [right[0], 2, 10], "frame"),
        cube("obsidiana superior", [left[1], height - 2, 6], [right[0], height, 10], "frame"),
        cube("campo do portal", [left[1], 2, 7.5], [right[0], height - 2, 8.5], "energy"),
    ]


def fragment_textures():
    directory = ROOT / "textures/item/fragments"
    directory.mkdir(parents=True, exist_ok=True)
    for name, (shadow, crystal, spark) in RARITIES.items():
        image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(image)
        d.polygon([(8, 0), (13, 5), (11, 13), (8, 16), (4, 12), (2, 5)], fill=shadow + (255,))
        d.polygon([(8, 1), (11, 5), (9, 12), (7, 14), (5, 9)], fill=crystal + (255,))
        d.polygon([(8, 2), (10, 5), (8, 8)], fill=spark + (255,))
        d.line((4, 10, 7, 13), fill=shade(crystal, .72) + (255,), width=1)
        d.point((11, 6), fill=spark + (255,))
        image.save(directory / f"{name}.png")


def write_model(path, textures, elements, scale):
    model = {
        "textures": {**textures, "particle": textures.get("frame", textures.get("shard"))},
        "elements": elements,
        "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [scale, scale, scale]}},
    }
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def stable_uuid(value):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"mineflux:blockbench:{value}"))


def write_blockbench_project(name, model_path, texture_paths, output):
    """Exporta um projeto Java Block/Item com PNGs embutidos para abrir sem assets externos."""
    model = json.loads(model_path.read_text(encoding="utf-8"))
    texture_names = list(dict.fromkeys(
        face["texture"].lstrip("#")
        for element in model["elements"]
        for face in element["faces"].values()
    ))
    texture_ids = {key: index for index, key in enumerate(texture_names)}
    textures = []
    for index, key in enumerate(texture_names):
        image_path = texture_paths[key]
        image_bytes = image_path.read_bytes()
        if image_path.name.endswith("_energy.png"):
            # O projeto editável mostra o primeiro quadro; no Minecraft a folha usa o .mcmeta.
            with Image.open(image_path) as sheet:
                image = sheet.convert("RGBA").crop((0, 0, 16, 16))
                buffer = BytesIO()
                image.save(buffer, format="PNG")
                image_bytes = buffer.getvalue()
        textures.append({
            "name": image_path.name,
            "id": str(index),
            "namespace": "mineflux",
            "folder": "item",
            "uuid": stable_uuid(f"{name}:texture:{key}"),
            "mode": "bitmap",
            "uv_width": 16,
            "uv_height": 16,
            "frame_time": 1,
            "source": "data:image/png;base64," + base64.b64encode(image_bytes).decode("ascii"),
        })

    elements = []
    outliner = []
    for index, source in enumerate(model["elements"]):
        element_uuid = stable_uuid(f"{name}:element:{index}")
        rotation = source.get("rotation", {})
        element = {
            "name": source.get("name", f"cube_{index + 1}"),
            "from": source["from"],
            "to": source["to"],
            "faces": {
                face: {
                    "uv": data["uv"],
                    "texture": texture_ids[data["texture"].lstrip("#")],
                }
                for face, data in source["faces"].items()
            },
            "uuid": element_uuid,
            "origin": rotation.get("origin", [8, 8, 8]),
            "rotation": [0, 0, rotation.get("angle", 0)] if rotation else [0, 0, 0],
            "type": "cube",
            "rescale": False,
            "locked": False,
            "autouv": 0,
            "color": index % 8,
            "box_uv": False,
        }
        elements.append(element)
        outliner.append(element_uuid)

    project = {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": name,
        "resolution": {"width": 16, "height": 16},
        "elements": elements,
        "outliner": outliner,
        "textures": textures,
        "display": model.get("display", {}),
    }
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(project, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    portal_dir = ROOT / "models/item/portals"
    portal_dir.mkdir(parents=True, exist_ok=True)
    overrides = []
    blockbench_dir = ROOT.parent.parent.parent.parent.parent / "models/blockbench"
    for index, (name, palette) in enumerate(MINES.items(), 1):
        save_portal_textures(name, palette)
        width, height = 16, 16
        model = {
            "textures": {key: f"mineflux:item/portals/{name}_{key}" for key in ("frame", "energy")},
            "elements": portal_elements(width, height),
            "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [8, 8, 8]}},
        }
        (portal_dir / f"{name}.json").write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        write_blockbench_project(
            f"MineFlux Portal - {name.title()}", portal_dir / f"{name}.json",
            {key: ROOT / f"textures/item/portals/{name}_{key}.png"
             for key in ("frame", "energy")},
            blockbench_dir / "portals" / f"{name}.bbmodel")
        overrides.append({"predicate": {"mineflux:portal": index}, "model": f"mineflux:item/portals/{name}"})
    (ROOT / "models/item/portal_projection.json").write_text(json.dumps({
        "parent": "mineflux:item/portals/iron", "overrides": overrides,
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    fragment_textures()
    fragment_dir = ROOT / "models/item/fragments"
    fragment_dir.mkdir(parents=True, exist_ok=True)
    overrides = []
    for index, name in enumerate(RARITIES, 1):
        # Narrow, tapered shards with different silhouettes by rarity.
        pieces = [cube("corpo facetado", [5, 3, 4], [11, 12, 12], "shard"),
                  cube("ponta prismática", [7, 10, 5], [9, 16, 11], "shard"),
                  cube("base lapidada", [4, 1, 5], [12, 5, 11], "shard")]
        if index >= 2:
            pieces.append(cube("lasca satélite esquerda", [2, 5, 6], [7, 12, 10], "shard", -22.5))
        if index >= 3:
            pieces.append(cube("lasca satélite direita", [9, 5, 6], [14, 12, 10], "shard", 22.5))
        if index >= 4:
            pieces += [cube("raio de convergência", [6, 13, 5], [10, 16, 11], "shard", -22.5),
                       cube("raio inferior", [6, 0, 5], [10, 3, 11], "shard", 22.5)]
        write_model(fragment_dir / f"{name}.json", {"shard": f"mineflux:item/fragments/{name}"}, pieces,
                    .38 + index * .025)
        write_blockbench_project(
            f"MineFlux Fragment - {name.title()}", fragment_dir / f"{name}.json",
            {"shard": ROOT / f"textures/item/fragments/{name}.png"},
            blockbench_dir / "fragments" / f"{name}.bbmodel")
        overrides.append({"predicate": {"mineflux:fragment": index}, "model": f"mineflux:item/fragments/{name}"})
    (ROOT / "models/item/fragment_projection.json").write_text(json.dumps({
        "parent": "mineflux:item/fragments/common", "overrides": overrides,
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    models = list(portal_dir.glob("*.json")) + list(fragment_dir.glob("*.json"))
    for path in models:
        data = json.loads(path.read_text(encoding="utf-8"))
        assert data["elements"] and data["display"]["fixed"]["scale"]
        for element in data["elements"]:
            assert len(element["from"]) == len(element["to"]) == 3 and element["faces"]
    print(f"world visuals ok: {len(MINES)} portais, {len(RARITIES)} fragmentos 3D, projetos Blockbench texturizados")


if __name__ == "__main__":
    main()
