"""Confere identidade e integridade do único JAR distribuível."""
from pathlib import Path
import os
import re
import zipfile
import tomllib
from validate_render_assets import validate as validate_render_assets

version = re.search(r"(?m)^mod_version=(.+)$", Path("gradle.properties").read_text()).group(1).strip()
commit = os.environ["GITHUB_SHA"]
jars = list(Path("build/libs").glob("*.jar"))
if len(jars) != 1 or jars[0].name != f"mineflux-{version}.jar":
    raise SystemExit(f"JAR inesperado: {jars}")
with zipfile.ZipFile(jars[0]) as jar:
    validate_render_assets(jar)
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
