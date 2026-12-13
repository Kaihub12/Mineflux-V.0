"""Export old geometry and representative changed cells from real generator previews."""
import json, struct, base64
from pathlib import Path
root=Path("build/nexus-comparison")
out=Path("build/migration-smoke-server")
def read(name):
    data=json.JSONDecoder().raw_decode((root/name).read_text(encoding="utf-8").split("const D=",1)[1])[0]
    return data,{(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
before,old=read("before.html");after,new=read("after.html")
assert before["version"]==22 and after["version"]>22
def write(name,items):
    with (out/name).open("w",encoding="utf-8") as f:
        for (x,y,z),state in items:
            f.write(f"{x}\t{y}\t{z}\t{state}\n")
write("migration-baseline.tsv",old.items())
# Sample real changed cells, primarily copper replacements and custom material IDs.
changed=[p for p in old.keys() & new.keys() if old[p]!=new[p] and new[p].startswith("mineflux:")]
assert changed
sample={}
for p in sorted(changed):
    sample.setdefault((new[p], "copper" in old[p]),p)
points=set(sample.values())
assert any("copper" in old[p] for p in points)
write("migration-before-check.tsv",[(p,old[p]) for p in sorted(points)])
write("migration-after-check.tsv",[(p,new[p]) for p in sorted(points)])
print(f"Fixture v{before['version']} -> v{after['version']}: {len(old)} blocks, {len(points)} checkpoints")
