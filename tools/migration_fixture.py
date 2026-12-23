"""Exporta a geometria dos previews e planeja sentinelas deliberadamente conflitantes."""
import base64
import json
import struct
import sys
from pathlib import Path

BASE_COMMITS = {
    29: "36432d80250014f231548cdc74c0bb24e8673e7b",
    30: "9c448ab530d610437497a7145f38fae252620e86",
    31: "47646c94be26c3ee89b61b411226f6c744b91130",
    32: "212f663cd4cd22451efde41c57f28b50c68ce857",
    33: "7c1081cd693e7a46a8f30a519fc4c98187ef0360",
    34: "1446abfc0d2de95ea0be70f5f9577a9465bd777e",
    35: "fbde111c8088b4df31e99eed1aaba369bb63ffa8",
    36: "86871b4b905da488b9ad07c49709b7d0ecc40819",
    37: "695ba315dc9a94f9ed37221f9c1fe65ef7261ece",
    38: "f67911ffea94471420c595ecf4fb6570c8c1bc90",
    39: "df2e20e04c7081f9482ba214321e7cf8e6742698",
}
AIR = "minecraft:air"
# Blocos maciços simples: evita selecionar baús, escadas, fluidos ou plantas como suporte.
SOLID = {
    "minecraft:stone", "minecraft:tuff", "minecraft:cobbled_deepslate",
    "minecraft:deepslate", "minecraft:moss_block", "minecraft:gray_concrete",
    "mineflux:flux_dark_bricks", "mineflux:flux_steel_block",
    "mineflux:flux_steel_tiles", "mineflux:flux_dark_panels",
}
MARKERS = (
    ("chest", "minecraft:chest"),
    ("addition", "minecraft:diamond_block"),
    ("replaced", "minecraft:emerald_block"),
    ("deleted", AIR),
)
EXTERNAL = (124, 120, 124)


def read(root, name):
    data = json.JSONDecoder().raw_decode(
        (root / name).read_text(encoding="utf-8").split("const D=", 1)[1]
    )[0]
    world = {
        (x, y, z): data["palette"][p]
        for x, y, z, p in struct.iter_unpack(">hhhH", base64.b64decode(data["voxels"]))
    }
    if len(world) != data["count"] or len(world) <= 10000:
        raise ValueError(f"Geometria incompleta ou coordenadas duplicadas: {name}")
    return data, world


def plan_markers(old, new, revision):
    """Retorna (tipo, posição, estado anterior, edição do jogador, alvo da migração).
    Em revisões apenas aditivas, a troca/remoção de sólido fica fora do delta:
    nesses casos não alegar ter exercitado um conflito de sólido antigo.
    """
    added = sorted(new.keys() - old.keys())
    changed_solid = sorted(p for p in old if old[p] != new.get(p, AIR))
    changed_to_solid = [p for p in changed_solid if p in new]
    unchanged = sorted(p for p in old.keys() & new.keys() if old[p] == new[p])
    if not (added or changed_solid) or EXTERNAL in old or EXTERNAL in new:
        raise ValueError("O delta não pode ser vazio; a sentinela externa precisa estar livre")
    # v39 → v40 muda somente pisos. Não inventar uma adição no delta: testar uma
    # construção de jogador, no ar real logo acima da intervenção, e registrar que está fora.
    nearby_air = sorted({(x,y+1,z) for x,y,z in changed_solid
                         if (x,y+1,z) not in old and (x,y+1,z) not in new})
    picked = [EXTERNAL]
    result = []

    def isolated(p):
        return all(max(abs(a - b) for a, b in zip(p, q)) >= 3 for q in picked)

    def dry(p):
        x, y, z = p
        for q in ((x+1,y,z), (x-1,y,z), (x,y+1,z), (x,y-1,z), (x,y,z+1), (x,y,z-1)):
            for world in (old, new):
                state = world.get(q, AIR)
                if ("water" in state and ("waterlogged=false" not in state)) or "lava" in state or "sand" in state:
                    return False
        return True

    # O gerador pode usar outro bloco de piso maciço nos pontos revisados. Para
    # essas posições no piso da v39, só permita nomes conhecidos, nunca baús/blocos dinâmicos.
    trusted_solid = SOLID | {"minecraft:tuff_bricks", "minecraft:ochre_froglight"}
    for kind, marker in MARKERS:
        if kind == "chest":
            # Testar conflito sobre sólido quando existe; em v38, uma das novas adições.
            candidates = changed_solid if changed_solid else added
            accepts_old = lambda p: old.get(p, AIR) == AIR or old[p] in trusted_solid
        elif kind == "addition":
            candidates = added if added else nearby_air
            accepts_old = lambda p: p not in old
        else:
            candidates = changed_to_solid if changed_solid else unchanged
            accepts_old = lambda p: old.get(p, AIR) in trusted_solid
        pos = next((
            p for p in candidates
            if isolated(p) and dry(p) and accepts_old(p)
            and old.get(p, AIR) != marker and new.get(p, AIR) != marker
        ), None)
        if pos is None:
            raise ValueError(f"Sem sentinela discriminante e isolada: {kind}")
        result.append((kind, pos, old.get(pos, AIR), marker, new.get(pos, AIR)))
        picked.append(pos)
    if revision == 39:
        # Mesmo ID da lâmpada publicada, mas o jogador mudou apenas o eixo. Um
        # teste só do ID jamais detectaria a perda dessa edição em verify/reopen.
        axis = next((p for p in changed_to_solid if isolated(p) and dry(p)
                     and old[p] == "minecraft:ochre_froglight"
                     and new[p].split("[")[0] != old[p]), None)
        if axis is None:
            raise ValueError("Nenhum conflito distinguível do eixo na v39 → v40")
        result.append(("axis", axis, old[axis], "minecraft:ochre_froglight[axis=x]", new[axis]))
    return result


def main(revision):
    root = Path("build/nexus-comparison")
    out = Path(f"build/migration-smoke-v{revision}")
    before, old = read(root, "before.html" if revision == 36 else f"before-v{revision}.html")
    after, new = read(root, "after.html")
    if before["version"] != revision or before["commit"] != BASE_COMMITS[revision] or after["version"] != 40:
        raise ValueError("Preview histórico ou alvo não corresponde à revisão esperada")
    markers = plan_markers(old, new, revision)
    (out / "migration-baseline-version.txt").write_text(str(revision), encoding="utf-8")

    def write(name, items):
        with (out / name).open("w", encoding="utf-8", newline="\n") as f:
            for (x, y, z), state in items:
                f.write(f"{x}\t{y}\t{z}\t{state}\n")

    removed = old.keys() - new.keys()
    added = new.keys() - old.keys()
    replaced = {p for p in old.keys() & new.keys() if old[p] != new[p]}
    points = sorted(removed | added | replaced)
    write("migration-baseline.tsv", old.items())
    write("migration-before-check.tsv", [(p, old.get(p, AIR)) for p in points])
    write("migration-after-check.tsv", [(p, new.get(p, AIR)) for p in points])
    with (out / "migration-protected.tsv").open("w", encoding="utf-8", newline="\n") as f:
        for kind, (x, y, z), earlier, marker, target in markers:
            f.write(f"{kind}\t{x}\t{y}\t{z}\t{earlier}\t{marker}\t{target}\n")
            print(f"v{revision} {kind}: ({x},{y},{z}) {earlier} -> {marker}, alvo {target}; "
                  f"{'fora do delta' if earlier == target else 'dentro do delta'}")
    print(f"HUB: {len(removed)} removidos, {len(added)} novos e {len(replaced)} substituídos")
    print(f"Fixture v{before['version']} -> v{after['version']}: {len(old)} blocks, {len(points)} checkpoints")


if __name__ == "__main__":
    main(int(sys.argv[1]))
