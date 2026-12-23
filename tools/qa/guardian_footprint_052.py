#!/usr/bin/env python3
"""Guard the published Sanctuary ownership digest, the arena footprint and public detours.
Static source geometry; see GuardianWorldAudit and genuine two-runtime upgrade for independent gates.
"""
from collections import Counter, deque
import hashlib, json, pathlib, sys
ROOT = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv)>1 else pathlib.Path(__file__).resolve().parents[2]
DATA = ROOT/'src/main/resources/data/mineflux/sanctuary'
VOX = (DATA/'voxels.tsv').read_bytes()
META = (DATA/'layout.json').read_bytes()
def expect(actual, expected, what):
    if actual!=expected:
        raise ValueError(f"{what}: {actual!r} != {expected!r}")
def require(yes, what):
    if not yes: raise ValueError(what)
expect(hashlib.sha256(b'mineflux-sanctuary-r2-runtime-v2:arena=9,65,-53,polished_deepslate'+VOX+META).hexdigest(),'65b090fd343e420056871e9d5b33be36796864f2a4bd918d7ad63135944ce078','0.51 world owner digest: never silently "update golden"')
m=json.loads(META)
raw={}
for line in VOX.decode('utf-8').splitlines():
    x,y,z,b=line.split('\t'); pos=int(x),64+int(y),int(z)
    require(pos not in raw, f"duplicate voxel: {pos}")
    raw[pos]=b
expect(len(raw),21218,'source voxel count')
bench=(9,65,-53)
require(bench not in raw,'pedestal overlay no longer fits')
raw[bench]='polished_deepslate'
# The maximal reviewed field is larger than the permitted stage; do not move the public bench.
palette=Counter()
for x in range(-6,9):
    for z in range(-59,-44):
        palette[raw.get((x,64,z),'air')]+=1
        for y in range(65,71):
            require((x,y,z) not in raw,f'guardian headroom {x} {y} {z}')
expect(palette,Counter(stone_bricks=200,polished_tuff=13,smooth_sandstone=12),'225-column clear volume')
arena={(x,z) for x in range(-6,7) for z in range(-59,-46)}
walk={(x,z) for x,y,z in raw if y==64 and (x,65,z) not in raw and (x,66,z) not in raw}
def reach(forbidden):
    origin=(0,49); seen={origin}; q=deque([origin])
    while q:
        x,z=q.popleft()
        for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if p in walk and p not in forbidden and p not in seen:
                seen.add(p); q.append(p)
    return seen
expect(len(reach(set())),4897,'flat linked cells')
stations={f'{g}/{k}':(d['stand'][0],d['stand'][2]) for g,opts in m['sockets'].items() for k,d in opts.items()}
stations.update(arena=(8,-53),leave=(0,52))
expect(len(stations),26,'semantic interactions')
detour=reach(arena)
missing=set(stations)-{k for k,stand in stations.items() if stand in detour}
expect(missing,set(),'access to prior stations without crossing the 13x13 combat footprint')
print(f"GUARDIAN_GEOMETRY_OK 225 columns x 6 blocks high; 169 playable cells; {len(detour)} reachable cells excluding encounter; 26 workstation detours; 0.51 owner digest intact.")

