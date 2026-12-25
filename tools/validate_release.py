"""Confere identidade e integridade do único JAR distribuível."""
from pathlib import Path
import os
import base64, gzip, hashlib
import re
import zipfile
import tomllib
from validate_render_assets import validate as validate_render_assets
from test_interface_jar import validate as validate_interface_jar
from validate_gauntlet import validate as validate_gauntlet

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
    validate_gauntlet(jar)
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
        39: "bdb26382a3c1d34bfe99617a6372853f04ce1dce7b4da2b6d66bd1633ac43ac5",
        40: "02e1ab7945a438ab88f1d3e7dfe66a8b6b1d4b9cdfa1ff57e289a0c62639a15d",
        41: "c1cdd628b76ddaaa83a67e0fd8bf3b8c6f941ba0d466a965afc7c992f37c87ba",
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
    # Guardiões são entidades reais: classes e seis atlas do código-fonte têm de estar no JAR.
    for clazz in ('guardian/GuardianEntity','guardian/GuardianService','guardian/GuardianArena','guardian/GuardianSave','core/GuardianEncounter','client/guardian/GuardianModel','client/guardian/GuardianRenderer','client/guardian/GuardianCueView'):
        assert 'br/com/mineflux/'+clazz+'.class' in names, clazz
    for stone in ('power','space','reality','soul','time','mind'):
        resource='assets/mineflux/textures/entity/guardian/'+stone+'.png'
        assert jar.read(resource)==(Path('src/main/resources')/resource).read_bytes(), resource
    # A Prova nova precisa estar no artefato, não apenas na árvore de fontes.
    for clazz in ('trial/TrialService','trial/InfinityTrialSave','trial/world/TrialWorld','trial/world/TrialPlan','trial/world/TrialJournal','core/trial/ConfluenceTrial','net/TrialNet','client/trial/TrialWorldCues','client/trial/TrialObjectiveHud'):
        assert 'br/com/mineflux/'+clazz+'.class' in names, clazz
    for resource in ('data/mineflux/dimension/infinity_trial.json','data/mineflux/dimension_type/infinity_trial.json','data/mineflux/trial/voxels.tsv'):
        assert jar.read(resource)==(Path('src/main/resources')/resource).read_bytes(), resource
    # O Estalo precisa estar no JAR, incluindo o contrato real de recibos e o renderizador privado.
    for clazz in ('core/SnapAcceptedBatch','core/SnapMotion','core/SnapField','core/SnapChoreography',
                  'core/SnapWire','core/SnapServerEnvelope','core/SnapClientLedger',
                  'mine/SnapWaveAdapter','net/SnapNet','client/SnapCastView'):
        assert 'br/com/mineflux/'+clazz+'.class' in names, clazz
    # Ascension and local-only projector must both be compiled; never include footage.
    for clazz in ('core/ascension/AscensionEncounter','core/ascension/AscensionDispatchGate','ascension/AscensionService',
                  'ascension/AscensionSave','ascension/AscensionGate','net/AscensionNet','client/ascension/AscensionClient',
                  'client/guardian/AscensionSilhouette','client/guardian/AscensionPactGlyph',
                  'client/hologram/GauntletProjectionRenderer','client/hologram/GauntletVideoRenderer',
                  'client/projection/ProjectionVideo','client/projection/ProjectionPlayback'):
        assert 'br/com/mineflux/'+clazz+'.class' in names, clazz
    for name in ('gauntlet','gauntlet_min','stage','titan'):
        resource=f'assets/mineflux/hologram/{name}.json'
        assert jar.read(resource)==(Path('src/main/resources')/resource).read_bytes(), resource
    assert not any(re.search(r'\.(zip|7z|rar|mp4|mov|m4v|webm|mkv|avi|mp3|aac|wav|flac|jpe?g)$',name,re.I) for name in names), 'Mídia não autorizada no JAR'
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
# O gate /mf reaproveita a validação estrita do publisher, sem omitir verificações históricas.
if version == "0.55.1":
    from release_0551_gate import validate_jar as validate_mf_0551_jar
    print("/mf JAR SHA256", validate_mf_0551_jar(jars[0], version, commit, Path(".")))
with open(os.environ["GITHUB_OUTPUT"], "a") as out:
    print(f"version={version}", file=out)
    print(f"jar={jars[0]}", file=out)
print(f"OK {jars[0]} {commit}")
