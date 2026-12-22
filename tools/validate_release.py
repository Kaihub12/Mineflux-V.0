"""Confere identidade e integridade do único JAR distribuível."""
from pathlib import Path
import os
import base64, gzip, hashlib
import re
import zipfile
import tomllib
from validate_render_assets import validate as validate_render_assets
from test_interface_jar import validate as validate_interface_jar

version = re.search(r"(?m)^mod_version=(.+)$", Path("gradle.properties").read_text()).group(1).strip()
commit = os.environ["GITHUB_SHA"]
jars = list(Path("build/libs").glob("*.jar"))
if len(jars) != 1 or jars[0].name != f"mineflux-{version}.jar":
    raise SystemExit(f"JAR inesperado: {jars}")
with zipfile.ZipFile(jars[0]) as jar:
    validate_render_assets(jar)
    validate_interface_jar(jar)
    from district_seals import run as validate_district_seals
    validate_district_seals(jar=jar)
    import json
    from validate_block_textures import NAMES, EXTRA
    names=set(jar.namelist())
    item='assets/mineflux/models/item/infinity_gauntlet'
    assert jar.read('assets/mineflux/textures/item/infinity.png').startswith(b'\x89PNG')
    for stage in range(8):
        path=item+('_'+str(stage) if stage else '')+'.json'
        glove=json.loads(jar.read(path))
        assert glove['textures']['metal']=='mineflux:item/infinity'
        if not stage:
            assert glove['overrides']==[dict(predicate=dict(custom_model_data=i),
                model='mineflux:item/infinity_gauntlet_'+str(i)) for i in range(1,40)]
        for cube in glove['elements']:
            assert all(-16<=lo<hi<=32 for lo,hi in zip(cube['from'],cube['to']))
            assert cube.get('rotation',{}).get('angle',0) in (0,-45,-22.5,22.5,45)
            assert len(cube['faces'])==6
            assert all(f['texture']=='#metal' and all(0<=v<=16 for v in f['uv']) for f in cube['faces'].values())
        assert sum(e.get('shade',True)==False for e in glove['elements'])==min(stage,6)*5
    moving=[]
    for i in range(8,40):
        piece=json.loads(jar.read(item+'_'+str(i)+'.json'))
        assert piece['elements']
        for cube in piece['elements']:
            assert all(-16<=a<b<=32 for a,b in zip(cube['from'],cube['to']))
            assert cube.get('rotation',{}).get('angle',0) in (0,-45,-22.5,22.5,45)
            for face in cube['faces'].values():
                tex=piece['textures'][face['texture'][1:]].split(':')[1]
                assert 'assets/mineflux/textures/'+tex+'.png' in names
        moving.append(len(piece['elements']))
    assert sum(moving[20:22])==181 and sum(moving[22:26])==157
    assert all(moving[i+1]-moving[i]==5 for i in range(6))
    print('OK: luva, 32 peças de animação e 338 cubos das duas máquinas no JAR')
    assert "br/com/mineflux/core/NexusSnapshots.class" in names, "Migração ausente no JAR"
    for revision, expected in {
        29: "9e6adaf66580ac24588734c3ab0383916ce28337e63e243e2275a86788784807",
        30: "9eed5dd475a3af1a38a43efbeb5539f4a1beca7a7a64f18ecfbf603bf00dfb25",
        31: "b1eb5849683cebdacf3dcf1301dfa620d84a28559832947def989da5000fc999",
        32: "d8b3ff4ae0f1693812cb165e606e3c433f7829a6f073588e2c269e8222a294e8",
        33: "b8ccfb153bab8548bba7bb7512246d380bb0c443cf274a392e141fe49eba6bea",
        34: "7934c3d4f3e3726ba3b4670c6129752c1e4147e38c29f8c0f8ba52843f7bf2d6",
        35: "28229b2d63883e59d6fe68b5e9c6e0a7933e2bc211b3ca8140f377860b94b41a",
        37: "60d2fa6fb0b70981d5fc78da328e40bd17a43e6a59fee93365796c5abfca7b45",
        38: "7aa2fb9fb96539ad39d4c369dc6fe39ffab7e643a55e76352b21bc0cfa8b9753",
        36: "2730fbe6d720cc01d44f3ed8f1a19b90db81df0e14f0209c7b85c68121581453",
    }.items():
        mask=gzip.decompress(base64.b64decode(jar.read(f"mineflux/maps/nexus-v{revision}.b64")))
        assert hashlib.sha256(mask).hexdigest()==expected,f"Máscara da v{revision} corrompida"
    for name in NAMES[5:]:
        for folder in ('blockstates','models/block','models/item'):
            assert f'assets/mineflux/{folder}/{name}.json' in names,name
        assert f'data/mineflux/loot_table/blocks/{name}.json' in names,name
        assert jar.read(f'assets/mineflux/textures/block/{name}.png')[:8]==bytes.fromhex('89504e470d0a1a0a'),name
    for name in NAMES[5:] + EXTRA:
        paths = [f"models/block/{name}.json", f"textures/block/{name}.png"]
        if name not in EXTRA:
            paths.append(f"blockstates/{name}.json")
        for path in paths:
            resource = "assets/mineflux/"+path
            assert jar.read(resource) == (Path("src/main/resources")/resource).read_bytes(),resource
    for locale in ('pt_br','en_us'):
        labels=json.loads(jar.read(f'assets/mineflux/lang/{locale}.json'))
        assert all('block.mineflux.'+name in labels for name in NAMES[5:]),locale
    if jar.testzip() is not None:
        raise SystemExit("JAR corrompido")
    metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
    mods = [m for m in metadata["mods"] if m["modId"] == "mineflux"]
    if len(mods) != 1 or mods[0]["version"] != version:
        raise SystemExit("Versão interna divergente")
    manifest = jar.read("META-INF/MANIFEST.MF").decode().replace("\r\n ", "").replace("\n ", "")
    fields = dict(line.split(": ", 1) for line in manifest.splitlines() if ": " in line)
    if fields.get("Implementation-Version") != version or fields.get("MineFlux-Commit") != commit:
        raise SystemExit("Identidade do manifesto divergente")
with open(os.environ["GITHUB_OUTPUT"], "a") as out:
    print(f"version={version}", file=out)
    print(f"jar={jars[0]}", file=out)
print(f"OK {jars[0]} {commit}")
