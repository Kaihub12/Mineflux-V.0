#!/usr/bin/env python3
"""Prévia isométrica dos modelos de portal e fragmento do MineFlux."""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from gen_world_visuals import MINES, RARITIES, ROOT

OUT = ROOT.parent.parent.parent.parent.parent / "docs/preview_portais_fragmentos.png"
SCALE = 8


def font(size):
    for path in ("C:/Windows/Fonts/seguisb.ttf", "C:/Windows/Fonts/arial.ttf"):
        if Path(path).exists():
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def project(point, origin):
    x, y, z = point
    ox, oy = origin
    return ox + (x - z) * SCALE * .62, oy - ((x + z) * .30 - y) * SCALE


def shaded(color, k):
    return tuple(max(0, min(255, int(c * k))) for c in color)


def render_model(name, path, palette, size=(250, 360)):
    image = Image.new("RGBA", size, (16, 21, 35, 255))
    draw = ImageDraw.Draw(image, "RGBA")
    ox, oy = size[0] / 2, size[1] - 205
    base = palette[0]
    frame = tuple(round(c * .38 + base * .62) for c, base in zip(palette[0], (31, 22, 43)))
    material = {"frame": frame, "accent": palette[1], "energy": palette[2],
                "spark": palette[3] if len(palette) > 3 else palette[2], "shard": palette[1]}
    model = json.loads(path.read_text(encoding="utf-8"))
    for element in sorted(model["elements"], key=lambda e: sum(e["from"]) + sum(e["to"])):
        x0, y0, z0 = element["from"]
        x1, y1, z1 = element["to"]
        rotation = element.get("rotation")
        def transform(point):
            if not rotation or rotation["axis"] != "z":
                return point
            cx, cy, cz = rotation["origin"]
            import math
            angle = math.radians(rotation["angle"])
            x, y, z = point
            return (cx + (x-cx)*math.cos(angle) - (y-cy)*math.sin(angle),
                    cy + (x-cx)*math.sin(angle) + (y-cy)*math.cos(angle), z)
        tex = element["faces"]["north"]["texture"].lstrip("#")
        color = material.get(tex, base)
        corners = {
            "a": project(transform((x0, y0, z0)), (ox, oy)), "b": project(transform((x1, y0, z0)), (ox, oy)),
            "c": project(transform((x1, y0, z1)), (ox, oy)), "d": project(transform((x0, y0, z1)), (ox, oy)),
            "e": project(transform((x0, y1, z0)), (ox, oy)), "f": project(transform((x1, y1, z0)), (ox, oy)),
            "g": project(transform((x1, y1, z1)), (ox, oy)), "h": project(transform((x0, y1, z1)), (ox, oy)),
        }
        alpha = 155 if tex == "energy" else 255
        draw.polygon([corners[k] for k in ("a", "b", "f", "e")], fill=shaded(color, .82) + (alpha,))
        draw.polygon([corners[k] for k in ("b", "c", "g", "f")], fill=shaded(color, .60) + (alpha,))
        draw.polygon([corners[k] for k in ("d", "c", "g", "h")], fill=color + (alpha,))
        draw.line([corners[k] for k in ("e", "f", "g", "h", "e")], fill=(235, 249, 255, 150), width=1)
    draw.text((size[0] // 2, size[1] - 14), name.upper(), anchor="mm", fill=(240, 245, 255, 255), font=font(15))
    return image


def main():
    width, height = 4 * 250, 1170
    board = Image.new("RGB", (width, height), "#101522")
    draw = ImageDraw.Draw(board)
    draw.text((width // 2, 24), "MINEFLUX · MODELOS 3D ORIGINAIS", anchor="mt", fill="#EDE7FF", font=font(20))
    for i, (name, palette) in enumerate(MINES.items()):
        tile = render_model(name, ROOT / f"models/item/portals/{name}.json", palette)
        board.paste(tile.convert("RGB"), ((i % 4) * 250, 50 + (i // 4) * 360))
    for i, (name, palette) in enumerate(RARITIES.items()):
        tile = render_model(name, ROOT / f"models/item/fragments/{name}.json", palette)
        board.paste(tile.convert("RGB"), (i * 250, 790))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    board.save(OUT)
    print(OUT)


if __name__ == "__main__":
    main()
