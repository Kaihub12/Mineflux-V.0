"""Valida os modelos realmente empacotados, inclusive todos os quadros."""
import json
import sys
import io
import struct
from pathlib import Path
from zipfile import ZipFile

GEAR = ("industrial_pickaxe", "crystalline_pickaxe", "volcanic_pickaxe",
        "plasma_drill", "abyssal_extractor", "quantum_shredder")
ROOT = "assets/mineflux/"
ANGLES = (-45, -22.5, 0, 22.5, 45)

def validate(jar):
    names = set(jar.namelist())
    prefix = ROOT + "models/item/"
    count = 0
    for gear in GEAR:
        assert prefix + gear + ".json" in names, gear
    for name in sorted(names):
        if not name.startswith(prefix) or not name.endswith(".json"):
            continue
        stem = name[len(prefix):-5]
        if not (stem.startswith("nexus_rotors/") or any(stem == g or stem.startswith(g + "_") for g in GEAR)):
            continue
        model = json.loads(jar.read(name))
        assert model.get("elements"), name
        assert model.get("parent") not in ("minecraft:item/generated", "item/generated"), name
        textures = model.get("textures", {})
        for element in model["elements"]:
            rotation = element.get("rotation")
            if rotation:
                assert rotation["angle"] in ANGLES and rotation["axis"] in ("x", "y", "z"), (name, rotation)
            for key in ("from", "to"):
                assert len(element[key]) == 3 and all(-16 <= v <= 32 for v in element[key]), (name, key)
            for face in element["faces"].values():
                texture = face["texture"]
                seen = set()
                while texture.startswith("#"):
                    key = texture[1:]
                    assert key not in seen and key in textures, (name, texture)
                    seen.add(key)
                    texture = textures[key]
                if texture.startswith("mineflux:"):
                    path = ROOT + "textures/" + texture.split(":", 1)[1] + ".png"
                    assert path in names and jar.read(path).startswith(b"\x89PNG\r\n\x1a\n"), (name, path)
                assert face.get("rotation", 0) in (0, 90, 180, 270), (name, face)
        for override in model.get("overrides", []):
            target = override["model"]
            if target.startswith("mineflux:"):
                assert ROOT + "models/" + target.split(":", 1)[1] + ".json" in names, (name, target)
        count += 1
    for role in ("guide","merchant","engineer","curator","operator","progression"):
        skin = jar.read(ROOT + "textures/entity/npc_" + role + ".png")
        assert struct.unpack(">IIBBBBB", skin[16:29]) == (128,128,8,6,0,0,0), role
    print(f"OK: {count} modelos/quadros de equipamentos e 6 skins no JAR")

def validate_source():
    """Preflight sem Gradle: simula a normalização e verifica os recursos de origem.
    O JAR continua sendo validado independentemente após o build real.
    """
    root = Path("src/main/resources")
    assets = root / ROOT
    buffer = io.BytesIO()
    with ZipFile(buffer, "w") as archive:
        for path in sorted(assets.rglob("*")):
            if not path.is_file():
                continue
            name = path.relative_to(root).as_posix()
            if name.startswith(ROOT + "models/item/") and path.suffix == ".json" and any(
                    path.stem == g or path.stem.startswith(g + "_") for g in GEAR):
                model = json.loads(path.read_text(encoding="utf-8"))
                if model.get("elements"):
                    if model.get("parent") in ("minecraft:item/generated", "item/generated"):
                        model.pop("parent")
                    for element in model["elements"]:
                        rotation = element.get("rotation")
                        if rotation:
                            angle = min(ANGLES, key=lambda a: abs(a - rotation["angle"]))
                            if angle == 0:
                                element.pop("rotation")
                            else:
                                rotation["angle"] = angle
                archive.writestr(name, json.dumps(model))
            else:
                archive.write(path, name)
    buffer.seek(0)
    with ZipFile(buffer) as archive:
        validate(archive)
    print("OK: pré-validação de recursos de origem; não substitui validação do JAR.")

if __name__ == "__main__":
    if sys.argv[1:] == ["--source"]:
        validate_source()
    elif not sys.argv[1:]:
        jars = list(Path("build/libs").glob("*.jar"))
        assert len(jars) == 1, jars
        with ZipFile(jars[0]) as jar:
            validate(jar)
    else:
        raise SystemExit("Uso: validate_render_assets.py [--source]")
