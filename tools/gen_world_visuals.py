#!/usr/bin/env python3
"""Gera os modelos 3D originais dos portais e fragmentos visuais do MineFlux."""
import base64
import json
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
    tile = Image.new("RGBA", (16, 16), (*frame, 255))
    d = ImageDraw.Draw(tile)
    d.rectangle((0, 0, 15, 15), outline=shade(frame, .38) + (255,))
    d.rectangle((1, 1, 14, 2), fill=shade(edge, 1.22) + (255,))
    d.rectangle((1, 3, 2, 14), fill=shade(edge, 1.10) + (255,))
    d.rectangle((3, 13, 14, 14), fill=shade(frame, .65) + (255,))
    d.rectangle((13, 3, 14, 12), fill=shade(frame, .7) + (255,))
    for x, y in ((4, 5), (11, 4), (7, 10), (5, 12), (10, 8)):
        d.point((x, y), fill=edge + (255,))
    for x, y in ((3, 3), (12, 12)):
        d.point((x, y), fill=spark + (255,))
    tile.save(directory / f"{name}_frame.png")

    accent = Image.new("RGBA", (16, 16), (*shade(frame, .72), 255))
    d = ImageDraw.Draw(accent)
    d.rectangle((1, 1, 14, 14), outline=edge + (255,))
    d.line((2, 12, 7, 7, 12, 12), fill=spark + (255,), width=2)
    d.point((7, 4), fill=edge + (255,))
    d.point((4, 7), fill=shade(edge, 1.3) + (255,))
    accent.save(directory / f"{name}_accent.png")

    pane = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(pane)
    d.rectangle((2, 0, 13, 15), fill=energy + (104,))
    d.polygon([(3, 13), (6, 3), (8, 8), (11, 1), (13, 13)], fill=shade(energy, 1.2) + (126,))
    d.line((5, 12, 7, 7, 8, 9, 11, 3), fill=spark + (220,), width=1)
    for x, y in ((4, 4), (11, 10), (8, 2), (6, 14)):
        d.point((x, y), fill=(255, 255, 255, 230))
    pane.save(directory / f"{name}_energy.png")

    glint = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(glint)
    d.polygon([(7, 0), (9, 6), (15, 8), (9, 10), (7, 16), (5, 10), (0, 8), (5, 6)],
              fill=spark + (255,))
    d.point((7, 7), fill=(255, 255, 255, 255))
    glint.save(directory / f"{name}_spark.png")


def face_map(texture):
    return {face: {"uv": [0, 0, 16, 16], "texture": f"#{texture}"}
            for face in ("north", "south", "east", "west", "up", "down")}


def cube(name, start, end, texture, rotation=None):
    element = {"name": name, "from": start, "to": end, "faces": face_map(texture)}
    if rotation is not None:
        element["rotation"] = {"origin": [8, 8, 8], "axis": "z", "angle": rotation, "rescale": False}
    return element


def portal_elements(mine, width, height):
    elements = []
    left, right = (0, 3), (width - 3, width)
    elements.append(cube("pilar esquerdo", [*left[:1], 0, 6], [left[1], height - 2, 10], "frame"))
    elements.append(cube("pilar direito", [right[0], 0, 6], [right[1], height - 2, 10], "frame"))
    elements.append(cube("travessa superior", [0, height - 3, 5], [width, height, 11], "frame"))
    elements.append(cube("base esquerda", [0, 0, 4], [5, 2, 12], "accent"))
    elements.append(cube("base direita", [width - 5, 0, 4], [width, 2, 12], "accent"))
    elements.append(cube("veio de energia", [4, 3, 7], [width - 4, height - 4, 9], "energy"))
    elements.append(cube("trilho interno esquerdo", [3, 3, 5], [4, height - 4, 11], "accent"))
    elements.append(cube("trilho interno direito", [width - 4, 3, 5], [width - 3, height - 4, 11], "accent"))

    mid = width // 2
    if mine == "iron":
        elements += [cube("coroa de engrenagens", [mid - 4, height - 1, 2], [mid + 4, height + 1, 14], "accent"),
                     cube("núcleo de latão", [mid - 2, height, 4], [mid + 2, height + 3, 12], "spark"),
                     cube("rebites de ombro", [1, height - 5, 1], [4, height - 2, 15], "spark"),
                     cube("rebites direitos", [width - 4, height - 5, 1], [width - 1, height - 2, 15], "spark")]
    elif mine == "crystal":
        elements += [cube("espinha cristalina", [mid - 2, height - 1, 4], [mid + 2, height + 5, 12], "spark"),
                     cube("prisma esquerdo", [1, height - 1, 5], [4, height + 2, 11], "accent"),
                     cube("prisma direito", [width - 4, height - 1, 5], [width - 1, height + 2, 11], "accent"),
                     cube("agulha central", [mid - 1, height + 3, 6], [mid + 1, height + 7, 10], "energy")]
    elif mine == "magma":
        elements += [cube("crista ígnea central", [mid - 3, height - 1, 4], [mid + 3, height + 2, 12], "accent"),
                     cube("chama esquerda", [2, height - 1, 5], [5, height + 3, 11], "spark"),
                     cube("chama direita", [width - 5, height - 1, 5], [width - 2, height + 3, 11], "spark"),
                     cube("lâmina incandescente", [mid - 1, height + 1, 7], [mid + 1, height + 5, 9], "energy")]
    elif mine == "glacial":
        elements += [cube("estalactite central", [mid - 2, height - 1, 4], [mid + 2, height + 6, 12], "spark"),
                     cube("estalactite esquerda", [2, height - 1, 5], [4, height + 3, 11], "energy"),
                     cube("estalactite direita", [width - 4, height - 1, 5], [width - 2, height + 3, 11], "energy"),
                     cube("gelo facetado", [mid - 5, height - 3, 5], [mid + 5, height - 1, 11], "accent")]
    elif mine == "radioactive":
        elements += [cube("reator radioativo", [mid - 3, height - 1, 4], [mid + 3, height + 3, 12], "energy"),
                     cube("aleta esquerda", [1, height - 1, 4], [3, height + 4, 12], "accent"),
                     cube("aleta direita", [width - 3, height - 1, 4], [width - 1, height + 4, 12], "accent"),
                     cube("antena de contenção", [mid - 1, height + 2, 6], [mid + 1, height + 6, 10], "spark")]
    elif mine == "abyssal":
        elements += [cube("âncora abissal", [mid - 4, height - 1, 3], [mid + 4, height + 2, 13], "accent"),
                     cube("nadadeira externa esquerda", [-2, 2, 3], [1, height - 1, 13], "accent"),
                     cube("nadadeira externa direita", [width - 1, 2, 3], [width + 2, height - 1, 13], "accent"),
                     cube("pérola abissal", [mid - 2, height, 5], [mid + 2, height + 4, 11], "energy")]
    elif mine == "cosmic":
        elements += [cube("anel orbital superior", [mid - 5, height - 1, 2], [mid + 5, height + 2, 14], "accent"),
                     cube("órbita vertical", [mid - 1, height - 3, 3], [mid + 1, height + 5, 13], "energy"),
                     cube("satélite esquerdo", [1, height - 1, 4], [4, height + 2, 12], "spark"),
                     cube("satélite direito", [width - 4, height - 1, 4], [width - 1, height + 2, 12], "spark")]
    else:
        elements += [cube("nó de convergência", [mid - 3, height - 2, 3], [mid + 3, height + 4, 13], "energy"),
                     cube("braço de fluxo esquerdo", [1, height - 1, 4], [5, height + 2, 12], "accent"),
                     cube("braço de fluxo direito", [width - 5, height - 1, 4], [width - 1, height + 2, 12], "accent"),
                     cube("eixo da singularidade", [mid - 1, height + 2, 6], [mid + 1, height + 7, 10], "spark")]
    for x in range(5, width - 4, 3):
        elements.append(cube("marcador da travessa", [x, height - 2, 2], [x + 1, height - 1, 14], "spark"))
    return elements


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
            "source": "data:image/png;base64," + base64.b64encode(image_path.read_bytes()).decode("ascii"),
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
        width, height = (16, 16) if index <= 3 else (12, 12)
        model = {
            "textures": {key: f"mineflux:item/portals/{name}_{key}" for key in ("frame", "accent", "energy", "spark")},
            "elements": portal_elements(name, width, height),
            "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [8, 8, 8]}},
        }
        (portal_dir / f"{name}.json").write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        write_blockbench_project(
            f"MineFlux Portal - {name.title()}", portal_dir / f"{name}.json",
            {key: ROOT / f"textures/item/portals/{name}_{key}.png"
             for key in ("frame", "accent", "energy", "spark")},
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
