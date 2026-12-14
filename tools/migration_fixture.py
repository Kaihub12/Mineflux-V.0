"""Export old geometry and every changed cell from the two generator previews."""
import json, struct, base64
from pathlib import Path
root=Path("build/nexus-comparison")
out=Path("build/migration-smoke-server")
def read(name):
    data=json.JSONDecoder().raw_decode((root/name).read_text(encoding="utf-8").split("const D=",1)[1])[0]
    return data,{(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
before,old=read("before.html");after,new=read("after.html")
assert before["version"] in (24,25,26,27) and after["version"]==28
(out/"migration-baseline-version.txt").write_text(str(before["version"]), encoding="utf-8")
def write(name,items):
    with (out/name).open("w",encoding="utf-8") as f:
        for (x,y,z),state in items:
            f.write(f"{x}\t{y}\t{z}\t{state}\n")
write("migration-baseline.tsv",old.items())
# Incluir as posições que viraram ar e as que antes estavam vazias.
removed = old.keys() - new.keys()
added = new.keys() - old.keys()
replaced = {p for p in old.keys() & new.keys() if old[p] != new[p]}
assert (not removed if before["version"]==27 else removed) and added and replaced, "Faltaram transições de blocos da praça"
points = sorted(removed | added | replaced)
write("migration-before-check.tsv", [(p,old.get(p,"minecraft:air")) for p in points])
write("migration-after-check.tsv", [(p,new.get(p,"minecraft:air")) for p in points])
print(f"HUB: {len(removed)} removidos, {len(added)} novos e {len(replaced)} substituídos")
print(f"Fixture v{before['version']} -> v{after['version']}: {len(old)} blocks, {len(points)} checkpoints")
