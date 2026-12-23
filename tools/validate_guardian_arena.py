#!/usr/bin/env python3
"""Static 0.51 world asset gate; not gameplay, chunk generation, or a Minecraft collision test."""
import argparse
from collections import Counter, deque
import json
import re
from pathlib import Path


def require(condition, why):
    if not condition:
        raise AssertionError(why)


def main():
    ap = argparse.ArgumentParser()
    root = Path(__file__).resolve().parents[1]
    ap.add_argument("--assets", type=Path, default=root / "src/main/resources/data/mineflux/sanctuary")
    ap.add_argument("--java", type=Path, default=root / "src/main/java/br/com/mineflux/guardian/GuardianArena.java")
    a = ap.parse_args()
    code = a.java.read_text()
    constant = lambda label: int(re.search(r"\b" + label + r"\s*=\s*(-?\d+)\b", code)[1])
    x0, x1, z0, z1, floor = (constant(k) for k in ("MIN_X", "MAX_X", "MIN_Z", "MAX_Z", "FLOOR_Y"))
    clear = constant("CLEAR_Y")
    require((x0,x1,z0,z1,floor,clear) == (-6,6,-59,-47,64,69), "unexpected arena contract")
    # Manifest positions and TSV coordinates are RELATIVE TO baseline Y=64.
    doc = json.loads((a.assets / "layout.json").read_text())
    voxels = {}
    for line in (a.assets / "voxels.tsv").read_text().splitlines():
        if not line.strip():
            continue
        x, y, z, name = line.split("\t")
        key = int(x), floor + int(y), int(z)
        require(key not in voxels, "duplicate input voxel")
        voxels[key] = name
    require(len(voxels) == 21218 == doc["allBlocks"], "0.51 asset identity")
    # SanctuaryPlan inserts the existing low plinth before computing runtime routes.
    key = 9, 65, -53
    require(key not in voxels and (9,64,-53) in voxels, "arena low plinth no longer fits")
    voxels[key] = "polished_deepslate"
    occupied = {(x,z) for x in range(x0,x1+1) for z in range(z0,z1+1)}
    materials = Counter(voxels.get((x,floor,z)) for x,z in occupied)
    require(materials == {"stone_bricks":157,"polished_tuff":10,"smooth_sandstone":2}, "arena floor changed")
    for x,z in occupied:
        for y in range(floor+1,clear+1):
            require((x,y,z) not in voxels, f"blocked arena headroom {x,y,z}")
    walk = {(x,z) for (x,y,z) in voxels if y == floor
            and (x,y+1,z) not in voxels and (x,y+2,z) not in voxels}
    arrival = tuple(doc["arrival"][::2])
    stands = {tuple(s["stand"][::2]) for group in doc["sockets"].values() for s in group.values()}
    stands.update({(8,-53),(0,52)})
    require(len(stands) == 25, "0.51 station count")
    require(stands.isdisjoint(occupied), "reserved rectangle overlaps 0.51 interactable stand")
    def distances(blocked):
        q = deque([arrival])
        ds = {arrival:0}
        while q:
            x,z = q.popleft()
            for n in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
                if n in walk and n not in blocked and n not in ds:
                    q.append(n)
                    ds[n] = ds[x,z]+1
        return ds
    baseline = distances(set())
    require(len(baseline)==4897, "runtime baseline walkability changed")
    require(occupied <= baseline.keys(), "arena disconnected")
    anchors = dict((name, tuple(map(int, (x,y,z)))) for name,x,y,z in re.findall(
        r"\b(CENTER|ENTRY|WEST|EAST|NORTH)\s*=\s*new BlockPos\((-?\d+),\s*(-?\d+),\s*(-?\d+)\)", code))
    require(len(anchors)==5 and anchors["CENTER"]==(0,65,-54) and anchors["ENTRY"]==(0,65,-47),
            f"anchor contract mismatch: {anchors}")
    for name, (x,y,z) in anchors.items():
        require(y==65 and (x,z) in occupied and (x,z) in baseline, f"bad anchor {name}")
    # Model's maximum 3x3 footprint; verify every center at which that footprint fits.
    route_checks, worst = 0, 0
    for x,z in occupied:
        footprint = {(x+dx,z+dz) for dx in (-1,0,1) for dz in (-1,0,1)}
        if not footprint <= occupied:
            continue
        ds = distances(footprint)
        for p in stands:
            require(p in ds, f"guard footprint {x,z} blocked station {p}")
            route_checks += 1
            worst = max(worst,ds[p]-baseline[p])
    require(route_checks == 3025 and worst <= 2, f"routes {route_checks}, detour {worst}")
    # Every +/-5 marker used by the relative challenge rules fits the floor; no gaps
    # or station overlap. Guardian's own width is checked separately by the runtime.
    cx,_,cz = anchors["CENTER"]
    for dx in range(-5,6):
        for dz in range(-5,6):
            require((cx+dx, cz+dz) in occupied, "challenge marker outside arena")
    # The Java adapter must remain read-only and must not request a chunk synchronously.
    require(not re.search(r"\.(setBlock|destroyBlock|addRegionTicket|getChunk|teleportTo|setPos|discard)\s*\(", code),
            "mutating or synchronous-load operation in arena")
    print(f"GUARDIAN_ARENA_STATIC_OK {len(occupied)} exact floor columns, {len(occupied)*(clear-floor)} clear cells, "
          f"{route_checks} route checks, maximum {worst} steps over baseline; "
          f"{len(baseline)} accessible floors total; not runtime/graphics")
    print("Anchors:", ", ".join(f"{k}={v} ({baseline[(v[0],v[2])]} steps)" for k,v in anchors.items()))


if __name__ == "__main__":
    main()
