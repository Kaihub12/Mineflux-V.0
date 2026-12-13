"""Export old geometry and representative changed cells from real generator previews."""
import json, struct, base64
from pathlib import Path
root=Path("build/nexus-comparison")
out=Path("build/migration-smoke-server")
def read(name):
    data=json.JSONDecoder().raw_decode((root/name).read_text(encoding="utf-8").split("const D=",1)[1])[0]
    return data,{(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
before,old=read("before.html");after,new=read("after.html")
assert before["version"]==24 and after["version"]==25
def write(name,items):
    with (out/name).open("w",encoding="utf-8") as f:
        for (x,y,z),state in items:
            f.write(f"{x}\t{y}\t{z}\t{state}\n")
write("migration-baseline.tsv",old.items())
# Sample material changes and old reactor positions that must become air.
changed=[p for p in old.keys() & new.keys() if old[p]!=new[p] and new[p].startswith("mineflux:")]
assert changed
sample={}
for p in sorted(changed):
    sample.setdefault(new[p],p)
removed=[p for p in sorted(old.keys()-new.keys()) if abs(p[0])<=23 and abs(p[2])<=23 and p[1]>64]
assert removed,"old reactor removal missing"
points=set(sample.values()) | set(removed[::max(1,len(removed)//25)])
write("migration-before-check.tsv",[(p,old[p]) for p in sorted(points)])
write("migration-after-check.tsv",[(p,new.get(p,"minecraft:air")) for p in sorted(points)])
print(f"Fixture v{before['version']} -> v{after['version']}: {len(old)} blocks, {len(points)} checkpoints")
