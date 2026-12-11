"""Embed actual mod assets in the standalone preview; no network or Minecraft client."""
import base64
import json
import re
from pathlib import Path

ROOT = Path("src/main/resources/assets/mineflux")
OUT = Path("build/nexus-preview/index.html")
tools = ["industrial_pickaxe", "crystalline_pickaxe", "volcanic_pickaxe",
         "plasma_drill", "abyssal_extractor", "quantum_shredder"]
roles = ["guide", "merchant", "engineer", "curator", "operator", "progression"]
lang = json.loads((ROOT / "lang/pt_br.json").read_text(encoding="utf-8"))
textures, models = {}, {}

def texture(ref):
    if ref.startswith("mineflux:"):
        if ref not in textures:
            name = ref.split(":", 1)[1]
            path = ROOT / "textures" / (name + ".png")
            raw = path.read_bytes()
            assert raw[:8] == b"\x89PNG\r\n\x1a\n", path
            meta = Path(str(path) + ".mcmeta")
            textures[ref] = {"image": "data:image/png;base64," + base64.b64encode(raw).decode(),
                             "animation": json.loads(meta.read_text()).get("animation") if meta.exists() else None}
    return ref

def model(ref):
    if ref in models:
        return models[ref]
    assert ref.startswith("mineflux:item/"), ref
    path = ROOT / "models" / (ref.split(":", 1)[1] + ".json")
    raw = json.loads(path.read_text(encoding="utf-8"))
    assert raw.get("elements"), path
    data = {"textures": {k: texture(v) if not v.startswith("#") else v for k,v in raw["textures"].items()},
            "elements": [{k:v for k,v in e.items() if k in ("from","to","rotation","faces","shade")} for e in raw["elements"]],
            "display": raw.get("display", {})}
    models[ref] = data
    return data

items = []
for tool in tools:
    ref = "mineflux:item/" + tool
    raw = json.loads((ROOT / "models/item" / (tool + ".json")).read_text())
    model(ref)
    frames = [{"name": ref, "threshold": 0}]
    for override in raw.get("overrides", []):
        name = override["model"]
        model(name)
        frames.append({"name": name, "threshold": override["predicate"].get("mineflux:animation", 0)})
    frames.sort(key=lambda x: x["threshold"])
    assert len(frames) > 1, tool
    items.append({"id": tool, "name": lang.get("item.mineflux."+tool,tool), "frames": frames})

# Standard 64x64 humanoid base UV layout. Extra cuboids are read directly from HubNpcModel.java.
base = [
    {"part":"head","name":"head","uv":[0,0],"box":[-4,-8,-4,8,8,8],"offset":[0,0,0]},
    {"part":"body","name":"body","uv":[16,16],"box":[-4,0,-2,8,12,4],"offset":[0,0,0]},
    {"part":"rightArm","name":"rightArm","uv":[40,16],"box":[-3,-2,-2,4,12,4],"offset":[-5,2,0]},
    {"part":"leftArm","name":"leftArm","uv":[32,48],"box":[-1,-2,-2,4,12,4],"offset":[5,2,0]},
    {"part":"rightLeg","name":"rightLeg","uv":[0,16],"box":[-2,0,-2,4,12,4],"offset":[-1.9,12,0]},
    {"part":"leftLeg","name":"leftLeg","uv":[16,48],"box":[-2,0,-2,4,12,4],"offset":[1.9,12,0]},
]
source = Path("src/main/java/br/com/mineflux/client/HubNpcModel.java").read_text(encoding="utf-8")
extra = []
pattern = r'(head|body)\.addOrReplaceChild\("([^"]+)",\s*(.*?)PartPose\.ZERO\);'
for part,name,body in re.findall(pattern,source,re.S):
    for u,v,box in re.findall(r'texOffs\((\d+),\s*(\d+)\)\.addBox\(([^)]+)\)',body):
        nums = [float(n.strip().rstrip("Ff")) for n in box.split(",")]
        assert len(nums)==6
        extra.append({"part":part,"name":name,"uv":[int(u),int(v)],"box":nums,"offset":[0,0,0]})
assert len(extra)>=15, "NPC accessories missing"
role_parts = {"guide_crest":"guide","curator_crown":"curator","operator_helmet":"operator",
              "engineer_tank":"engineer","merchant_satchel":"merchant","evolution_mantle":"progression"}
npcs=[]
for role in roles:
    ref=texture("mineflux:entity/npc_"+role)
    npcs.append({"id":role,"texture":ref,"parts":base+[e for e in extra if role_parts.get(e["name"],role)==role]})

data = {"items":items,"models":models,"textures":textures,"npcs":npcs}
html=OUT.read_text(encoding="utf-8")
assert html.count("/*__ASSET_DATA__*/null")==1
assert html.count("/*__ASSET_VIEWER__*/")==1
payload=json.dumps(data,ensure_ascii=False,separators=(",",":")).replace("</","<\\/")
js=Path("tools/preview_assets.js").read_text(encoding="utf-8")
OUT.write_text(html.replace("/*__ASSET_DATA__*/null",payload).replace("/*__ASSET_VIEWER__*/",js),encoding="utf-8")
print(f"Preview: {len(items)} ferramentas, {len(models)} modelos/quadros, {len(npcs)} NPCs, {len(textures)} texturas locais.")
