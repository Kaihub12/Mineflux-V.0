"""Convert the supplied Quantum Shredder V2 Blockbench model to vanilla item JSON."""
from __future__ import annotations

import copy
import json
import math
from pathlib import Path
from shutil import copyfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "models/blockbench/quantum_shredder_v2.bbmodel"
OUTPUT = ROOT / "src/main/resources/assets/mineflux/models/item"
TEXTURE = "mineflux:item/quantum_shredder_v2"
SOURCE_TEXTURE = ROOT / "models/blockbench/quantum_shredder_v2.png"
OUTPUT_TEXTURE = ROOT / "src/main/resources/assets/mineflux/textures/item/quantum_shredder_v2.png"
FRAMES = 8

FACE_NORMALS = {
    "north": (0, 0, -1), "south": (0, 0, 1),
    "east": (1, 0, 0), "west": (-1, 0, 0),
    "up": (0, 1, 0), "down": (0, -1, 0),
}


def rotate(v: tuple[float, float, float] | list[float], axis: str, degrees: float):
    x, y, z = v
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    if axis == "x": return (x, y * c - z * s, y * s + z * c)
    if axis == "y": return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def dominant_axis(values):
    axes = "xyz"
    index = max(range(3), key=lambda i: abs(values[i]))
    return axes[index], float(values[index])


def frame_value(keys, time: float, default):
    if not keys: return tuple(default)
    points = sorted((float(k["time"]), k) for k in keys)
    if time <= points[0][0]:
        return tuple(float(v) for v in points[0][1]["data_points"][0].values())
    for (ta, ka), (tb, kb) in zip(points, points[1:]):
        if time <= tb:
            a = [float(v) for v in ka["data_points"][0].values()]
            b = [float(v) for v in kb["data_points"][0].values()]
            weight = 0 if tb == ta else (time - ta) / (tb - ta)
            return tuple(x + (y - x) * weight for x, y in zip(a, b))
    return tuple(float(v) for v in points[-1][1]["data_points"][0].values())


def sample_clip(clip, frame: int):
    time = clip["length"] * frame / FRAMES
    result = {}
    for animator in clip.get("animators", {}).values():
        values = result.setdefault(animator["name"], {})
        for channel in ("position", "rotation", "scale"):
            keys = [key for key in animator.get("keyframes", []) if key["channel"] == channel]
            if keys:
                defaults = (1, 1, 1) if channel == "scale" else (0, 0, 0)
                values[channel] = frame_value(keys, time, defaults)
    return result


def outliner_paths(data):
    groups = {group["uuid"]: group for group in data["groups"]}
    paths = {}

    def walk(nodes, parents=()):
        for node in nodes:
            if isinstance(node, str):
                paths[node] = parents
            else:
                group = groups[node["uuid"]]
                walk(node.get("children", []), parents + (group,))

    walk(data["outliner"])
    return paths


def effective_pivot(element_origin, group_origin, element_angle, group_angle, axis, translation):
    if not group_angle:
        return tuple(element_origin), tuple(translation)
    if not element_angle:
        return tuple(group_origin), tuple(translation)
    re_oe = rotate(element_origin, axis, element_angle)
    rg_oe = rotate(element_origin, axis, group_angle)
    rg_re_oe = rotate(re_oe, axis, group_angle)
    rg_og = rotate(group_origin, axis, group_angle)
    c = tuple(group_origin[i] - rg_og[i] + rg_oe[i] - rg_re_oe[i] + translation[i]
              for i in range(3))
    angle = element_angle + group_angle
    radians = math.radians(angle * (-1 if axis == "y" else 1))
    c0 = math.cos(radians)
    s0 = math.sin(radians)
    axis_index = "xyz".index(axis)
    indices = [i for i in range(3) if i != axis_index]
    determinant = max(1e-8, 2 * (1 - c0))
    i, j = indices
    pivot = [0.0, 0.0, 0.0]
    pivot[i] = ((1 - c0) * c[i] - s0 * c[j]) / determinant
    pivot[j] = (s0 * c[i] + (1 - c0) * c[j]) / determinant
    pivot[axis_index] = element_origin[axis_index]
    shift = [0.0, 0.0, 0.0]
    shift[axis_index] = c[axis_index]
    return tuple(pivot), tuple(shift)


def corners(start, end):
    return [(x, y, z) for x in (start[0], end[0])
            for y in (start[1], end[1]) for z in (start[2], end[2])]


def rotated_faces(faces, axis, degrees):
    result = {}
    for name, face in faces.items():
        normal = rotate(FACE_NORMALS[name], axis, degrees)
        target = max(FACE_NORMALS, key=lambda key: sum(a * b for a, b in zip(normal, FACE_NORMALS[key])))
        copied = copy.deepcopy(face)
        copied["uv"] = [round(float(value) / 4, 4) for value in copied["uv"]]
        result[target] = copied
    return result


def convert_element(source, group_path, pose):
    start, end = list(map(float, source["from"])), list(map(float, source["to"]))
    origin = list(map(float, source.get("origin", (0, 8, 0))))
    group_rotation = [0.0, 0.0, 0.0]
    group_position = [0.0, 0.0, 0.0]
    group_scale = [1.0, 1.0, 1.0]
    for group in group_path:
        name = group["name"]
        group_pose = pose.get(name, {})
        static = group.get("rotation", (0, 0, 0))
        rotation = group_pose.get("rotation", (0, 0, 0))
        group_rotation = [group_rotation[i] + float(static[i]) + float(rotation[i]) for i in range(3)]
        position = group_pose.get("position", (0, 0, 0))
        group_position = [group_position[i] + float(position[i]) for i in range(3)]
        scale = group_pose.get("scale", (1, 1, 1))
        group_scale = [group_scale[i] * float(scale[i]) for i in range(3)]

    if group_scale != [1.0, 1.0, 1.0]:
        pivot = group_path[-1].get("origin", (0, 8, 0)) if group_path else (0, 8, 0)
        start = [pivot[i] + (start[i] - pivot[i]) * group_scale[i] for i in range(3)]
        end = [pivot[i] + (end[i] - pivot[i]) * group_scale[i] for i in range(3)]
        origin = [pivot[i] + (origin[i] - pivot[i]) * group_scale[i] for i in range(3)]

    element_axis, element_angle = dominant_axis(source.get("rotation", (0, 0, 0)))
    if not any(abs(float(v)) > .0001 for v in source.get("rotation", (0, 0, 0))):
        element_angle = 0
    group_axis, group_angle = dominant_axis(group_rotation)
    if not any(abs(v) > .0001 for v in group_rotation): group_angle = 0

    if group_angle and element_angle and group_axis == element_axis:
        axis = group_axis
        pivot, shift = effective_pivot(origin, group_path[-1].get("origin", origin),
                                       element_angle, group_angle, axis, group_position)
        angle = element_angle + group_angle
    elif group_angle:
        axis, angle = group_axis, group_angle
        pivot = group_path[-1].get("origin", origin)
        shift = tuple(group_position)
    elif element_angle:
        axis, angle, pivot, shift = element_axis, element_angle, tuple(origin), (0, 0, 0)
    else:
        axis, angle, pivot, shift = "z", 0.0, tuple(origin), tuple(group_position)

    base = round(angle / 90) * 90
    residual = angle - base
    if residual > 45: base += 90; residual -= 90
    if residual < -45: base -= 90; residual += 90
    points = [rotate(point, axis, base) for point in corners(start, end)]
    points = [tuple(point[i] + shift[i] - rotate(pivot, axis, base)[i] + pivot[i] for i in range(3))
              for point in points]
    low = [min(point[i] for point in points) for i in range(3)]
    high = [max(point[i] for point in points) for i in range(3)]
    low[0] += 8; high[0] += 8
    low[2] += 8; high[2] += 8
    output = {
        "name": source.get("name", "cube"), "from": [round(v, 4) for v in low],
        "to": [round(v, 4) for v in high], "faces": {}, "shade": source.get("shade", True),
    }
    # Vanilla 1.21.1 rejects angles outside these discrete values.
    residual = min((-45, -22.5, 0, 22.5, 45), key=lambda value: abs(value - residual))
    if abs(residual) > .0001:
        output["rotation"] = {"origin": [round(pivot[0] + 8, 4), round(pivot[1], 4), round(pivot[2] + 8, 4)],
                              "axis": axis, "angle": round(residual, 4), "rescale": False}
    output["faces"] = rotated_faces(source.get("faces", {}), axis, base)
    for face in output["faces"].values(): face["texture"] = "#atlas"
    return output


def build_model(data, paths, clip, frame):
    pose = sample_clip(clip, frame) if clip else {}
    elements = [convert_element(element, paths.get(element["uuid"], ()), pose)
                for element in data["elements"] if element.get("export", True) and element.get("visibility", True)]
    return {
        "gui_light": "side",
        "textures": {"atlas": TEXTURE, "particle": TEXTURE},
        "elements": elements,
        "display": {
            "gui": {"rotation": [19, -34, -20], "translation": [0, 0, 0], "scale": [.58, .58, .58]},
            "ground": {"translation": [0, 2, 0], "scale": [.36, .36, .36]},
            "fixed": {"rotation": [8, -22, -11], "scale": [.55, .55, .55]},
            "thirdperson_righthand": {"rotation": [0, -85, 25], "translation": [0, 3, .5], "scale": [.55, .55, .55]},
            "thirdperson_lefthand": {"rotation": [0, 85, -25], "translation": [0, 3, .5], "scale": [.55, .55, .55]},
            "firstperson_righthand": {"rotation": [10, -65, 21], "translation": [1.05, 2.3, .5], "scale": [.5, .5, .5]},
            "firstperson_lefthand": {"rotation": [10, 65, -21], "translation": [1.05, 2.3, .5], "scale": [.5, .5, .5]},
        },
    }


def main():
    data = json.loads(SOURCE.read_text(encoding="utf-8"))
    paths = outliner_paths(data)
    clips = {clip["name"]: clip for clip in data.get("animations", [])}
    modes = (("idle", "idle", .30), ("mining", "mining", .33), ("charged", "charged", .34))
    overrides = []
    OUTPUT.mkdir(parents=True, exist_ok=True)
    OUTPUT_TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    copyfile(SOURCE_TEXTURE, OUTPUT_TEXTURE)
    for mode, clip_name, width in modes:
        clip = clips[clip_name]
        start = {"idle": 0.0, "mining": .33, "charged": .66}[mode]
        for frame in range(FRAMES):
            if mode == "idle" and frame == 0:
                continue
            model_name = f"quantum_shredder_v2_{mode}_{frame}"
            model = build_model(data, paths, clip, frame)
            (OUTPUT / f"{model_name}.json").write_text(
                json.dumps(model, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
            threshold = start + width * frame / FRAMES
            overrides.append({"predicate": {"mineflux:animation": round(threshold, 5)},
                              "model": f"mineflux:item/{model_name}"})
    base = build_model(data, paths, clips["idle"], 0)
    base["overrides"] = overrides
    (OUTPUT / "quantum_shredder.json").write_text(json.dumps(base, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
