#!/usr/bin/env python3
"""Renderiza os próprios modelos JSON do mod com seus atlas. Requer Pillow e NumPy."""
import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

PROJECT = Path(__file__).resolve().parent.parent
ASSETS = PROJECT / "src/main/resources/assets/mineflux"
CATALOG = (
    ("industrial_pickaxe", "Picareta Industrial", "#FFD17A"),
    ("crystalline_pickaxe", "Picareta Cristalina", "#67E3FF"),
    ("volcanic_pickaxe", "Picareta Vulcânica", "#FF9155"),
    ("plasma_drill", "Broca de Plasma", "#C893FF"),
    ("abyssal_extractor", "Extrator Abissal", "#5AF5C8"),
    ("quantum_shredder", "Fragmentador Quântico", "#FF83CC"),
)


def faces(lo, hi):
    a, b, c = lo
    x, y, z = hi
    return {
        "south": (((a,y,z),(x,y,z),(a,b,z)), (0,0,1)),
        "north": (((x,y,c),(a,y,c),(x,b,c)), (0,0,-1)),
        "east": (((x,y,z),(x,y,c),(x,b,z)), (1,0,0)),
        "west": (((a,y,c),(a,y,z),(a,b,c)), (-1,0,0)),
        "up": (((a,y,c),(x,y,c),(a,y,z)), (0,1,0)),
        "down": (((a,b,z),(x,b,z),(a,b,c)), (0,-1,0)),
    }


def render(model, texture, yaw, height=420, width=410):
    yaw, tilt, roll = np.deg2rad([yaw, 26, 12])
    eye = np.array([math.sin(yaw)*math.cos(tilt), math.sin(tilt), math.cos(yaw)*math.cos(tilt)])
    right = np.array([math.cos(yaw), 0, -math.sin(yaw)])
    up = np.cross(eye, right)
    projection = np.array([right*math.cos(roll)+up*math.sin(roll), right*math.sin(roll)-up*math.cos(roll)])
    light = np.array([.30, .83, .47])
    pixels = np.zeros((height, width, 4), dtype=np.uint8)
    depth = np.full((height, width), -np.inf)
    bounds = np.array([width/2, height/2])
    scale = min(height, width) / 18
    for element in model["elements"]:
        for name, (corners, normal) in faces(element["from"], element["to"]).items():
            corners = np.array(corners)
            rot = element.get("rotation")
            if rot:
                a = math.radians(rot["angle"])
                axis = np.eye(3)["xyz".index(rot["axis"])]
                def rotate(vector):
                    return (vector * math.cos(a) + np.cross(axis, vector) * math.sin(a)
                            + np.outer(vector @ axis, axis) * (1-math.cos(a)))
                pivot = np.array(rot["origin"])
                corners = rotate(corners - pivot) + pivot
                normal = rotate(np.array([normal]))[0]
            if np.dot(eye, normal) <= 0:
                continue
            corners = np.array(corners) - 8
            start, across, down = corners @ projection.T * scale + bounds
            u_vec, v_vec = across-start, down-start
            opposite = across + down - start
            box = np.array([start, across, down, opposite])
            lo = np.maximum(np.floor(box.min(axis=0)).astype(int), [0, 0])
            hi = np.minimum(np.ceil(box.max(axis=0)).astype(int), [width, height])
            if (lo >= hi).any():
                continue
            xx, yy = np.meshgrid(np.arange(lo[0], hi[0]) + .5, np.arange(lo[1], hi[1]) + .5)
            uv = (np.stack((xx, yy), axis=-1) - start) @ np.linalg.inv(np.array([u_vec, v_vec]))
            u, v = uv[:,:,0], uv[:,:,1]
            distance = corners @ eye
            position = distance[0] + (distance[1]-distance[0])*u + (distance[2]-distance[0])*v
            region = (slice(lo[1], hi[1]), slice(lo[0], hi[0]))
            mask = (u >= 0) & (u <= 1) & (v >= 0) & (v <= 1) & (position > depth[region] + 1e-8)
            depth[region][mask] = position[mask]
            u0,v0,u1,v1 = element["faces"][name]["uv"]
            col = ((u0 + (u1-u0)*u[mask]) * texture.shape[1] / 16).astype(int)
            row = ((v0 + (v1-v0)*v[mask]) * texture.shape[0] / 16).astype(int)
            luminosity = .62 + max(0, np.dot(normal, light)) * .45
            pixels[region][mask] = np.column_stack((np.clip(texture[row,col]*luminosity, 0, 255),
                                                    np.full(mask.sum(), 255)))
    return Image.fromarray(pixels, "RGBA")


def main():
    sheet = Image.new("RGB", (1394, 1156), "#0E151E")
    draw = ImageDraw.Draw(sheet)
    font = "/usr/share/fonts/truetype/dejavu/DejaVuSans"
    def label(pos, text, size, fill, strong=False):
        draw.text(pos, text, fill=fill, font=ImageFont.truetype(font+("-Bold" if strong else "")+".ttf", size))

    label((35, 25), "MineFlux  /  Equipamentos 3D", 44, "#ECF1FB", True)
    label((38, 84), "Render dos modelos e atlas do projeto", 23, "#9BAFC1")
    for index, (key, name, accent) in enumerate(CATALOG):
        model = json.loads((ASSETS / f"models/item/{key}.json").read_text())
        texture = np.array(Image.open(ASSETS / f"textures/item/{key}.png").convert("RGB"))
        x, y = 34 + index % 3 * 450, 130 + index // 3 * 503
        draw.rounded_rectangle((x,y,x+426,y+479), radius=12, fill="#18232F", outline="#344758", width=2)
        for line in range(29, 405, 23):
            draw.line((x+15,y+line,x+411,y+line), fill="#202D3A")
        primary = render(model, texture, 38)
        sheet.paste(primary, (x+7, y+9), primary)
        inset = render(model, texture, -58, 132, 126)
        draw.rounded_rectangle((x+287,y+275,x+412,y+405), radius=6, fill="#101923", outline="#344758")
        sheet.paste(inset, (x+286,y+274), inset)
        draw.line((x+18,y+426,x+408,y+426), fill="#425565", width=2)
        label((x+18,y+443), name, 24, accent, True)
    sheet.save(PROJECT / "docs/preview_equipamentos.png")


if __name__ == "__main__":
    main()
