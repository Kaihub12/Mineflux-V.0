"""Export old geometry and every changed cell from the two generator previews."""
import json, struct, base64, sys
from pathlib import Path
root=Path("build/nexus-comparison")
revision=int(sys.argv[1])
assert revision in (29, 30, 31, 32, 33, 34, 35, 36, 37, 38)
out=Path(f"build/migration-smoke-v{revision}")
def read(name):
    data=json.JSONDecoder().raw_decode((root/name).read_text(encoding="utf-8").split("const D=",1)[1])[0]
    return data,{(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
before,old=read("before.html" if revision==36 else f"before-v{revision}.html");after,new=read("after.html")
assert before["version"]==revision and after["version"]==39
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
# O smoke cobra duas sentinelas em células efetivamente alteradas. Alterar um
# sólido já é suficiente para testar o baú; não force demolição só para a fixture.
assert added and len(removed | added | replaced) >= 2, "A fixture precisa de duas células alteradas, uma antes vazia."
points = sorted(removed | added | replaced)
write("migration-before-check.tsv", [(p,old.get(p,"minecraft:air")) for p in points])
write("migration-after-check.tsv", [(p,new.get(p,"minecraft:air")) for p in points])
print(f"HUB: {len(removed)} removidos, {len(added)} novos e {len(replaced)} substituídos")
print(f"Fixture v{before['version']} -> v{after['version']}: {len(old)} blocks, {len(points)} checkpoints")
