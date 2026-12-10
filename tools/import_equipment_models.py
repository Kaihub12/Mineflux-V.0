"""Import the supplied Blockbench equipment geometry as vanilla item models."""
from __future__ import annotations

import import_quantum_v2 as converter
import json
from pathlib import Path
from shutil import copyfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE_DIR = Path.home() / "Downloads" / "MineFlux_BBModels"
ANIMATION_DIR = Path.home() / "Downloads" / "MineFlux_so_animacoes" / "MineFlux_so_animacoes"
TEXTURE_DIR = SOURCE_DIR / "texturas"
ITEMS = {
    "industrial": ("industrial_pickaxe", "industrial_pickaxe"),
    "cristalina": ("crystalline_pickaxe", "crystalline_pickaxe"),
    "vulcanica": ("volcanic_pickaxe", "volcanic_pickaxe"),
    "plasma": ("plasma_drill", "plasma_drill"),
    "abissal": ("abyssal_extractor", "abyssal_extractor"),
}
RUNTIME_CLIPS = {
    "industrial": ("idle", "walk", "sprint", "mining"),
    "cristalina": ("idle", "walk", "sprint", "mining", "break_pulse"),
    "vulcanica": ("idle", "walk", "sprint", "mining", "heat_surge"),
    "plasma": ("idle", "mining_spin", "hit_recoil"),
    "abissal": ("idle_breath", "walk", "sprint", "channel", "bite"),
}


def main():
    out = ROOT / "src/main/resources/assets/mineflux/models/item"
    tex_out = ROOT / "src/main/resources/assets/mineflux/textures/item"
    source_out = ROOT / "models/blockbench"
    anim_out = source_out / "animations"
    for stem, (item, texture) in ITEMS.items():
        source = SOURCE_DIR / f"{stem}.bbmodel"
        source_texture = TEXTURE_DIR / f"{stem}.png"
        data = json.loads(source.read_text(encoding="utf-8"))
        animation = ANIMATION_DIR / f"{stem}_animacoes.json"
        if animation.exists():
            extra = json.loads(animation.read_text(encoding="utf-8"))
            data.setdefault("animations", []).extend(extra.get("animations", []))
            anim_out.mkdir(parents=True, exist_ok=True)
            copyfile(animation, anim_out / animation.name)
        copyfile(source, source_out / f"{stem}.bbmodel")
        copyfile(source_texture, source_out / f"{stem}.png")
        copyfile(source_texture, tex_out / f"{texture}.png")
        paths = converter.outliner_paths(data)
        clips = {clip["name"]: clip for clip in data.get("animations", [])}
        names = [name for name in RUNTIME_CLIPS[stem] if name in clips]
        if not names:
            names = [next(iter(clips))] if clips else []
        converter.TEXTURE = f"mineflux:item/{texture}"
        model = converter.build_model(data, paths, clips.get(names[0]) if names else None, 0)
        overrides = []
        for state, clip_name in enumerate(names):
            for frame in range(converter.FRAMES):
                if state == 0 and frame == 0:
                    continue
                name = f"{item}_anim_{clip_name}_{frame}"
                frame_model = converter.build_model(data, paths, clips[clip_name], frame)
                (out / f"{name}.json").write_text(
                    json.dumps(frame_model, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
                threshold = (state + frame / converter.FRAMES) / max(1, len(names))
                overrides.append({"predicate": {"mineflux:animation": round(threshold, 6)},
                                  "model": f"mineflux:item/{name}"})
        model["overrides"] = overrides
        target = out / f"{item}.json"
        target.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"{stem}: {len(model['elements'])} cubos -> {target.name}")


if __name__ == "__main__":
    main()
