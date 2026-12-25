#!/usr/bin/env python3
"""Offline placement, sightline and click-lane regression; this is NOT a game capture.
Usage: python3 tools/verify_hologram_site.py src/main/resources/data/mineflux/sanctuary
Coordinates in the TSV are local; world Y = 64 + local Y.
"""
import json, math, pathlib, sys
base = pathlib.Path(sys.argv[1]); layout=json.loads((base/'layout.json').read_text())
v={}
for row in (base/'voxels.tsv').read_text().splitlines():
    x,y,z,b=row.split('\t'); p=(int(x),int(y)+64,int(z))
    assert p not in v
    v[p]=b
assert len(v)==layout['allBlocks']==21218
assert (9,65,-53) not in v
v[(9,65,-53)]='polished_deepslate' # SanctuaryPlan.RUNTIME_BLOCKS
assert (v[(0,65,0)],v[(0,66,0)],v[(0,67,0)])==('polished_deepslate','polished_tuff','ochre_froglight')
# Legal closed min/slightly-open max world render envelope; all touched cells are air.
lo=(-3.0,68.0,-1.4); hi=(2.6,75.5,2.9)
cells=[(x,y,z) for x in range(math.floor(lo[0]),math.ceil(hi[0]))
                for y in range(math.floor(lo[1]),math.ceil(hi[1]))
                for z in range(math.floor(lo[2]),math.ceil(hi[2]))]
assert all(p not in v for p in cells)
assert set((x//16,z//16) for x,y,z in cells)=={(-1,-1),(-1,0),(0,-1),(0,0)}
def path(a,b):
    # Dense world-geometry probe: whole block is considered solid even for partial shapes.
    steps=math.ceil(math.dist(a,b)*128)
    return {tuple(math.floor(x+(y-x)*i/steps) for x,y in zip(a,b)) for i in range(steps+1)}
targets=[(.5,70,.5),(1.3,70.1,.8),(1.3,70.6,1.15),(.3,71.1,.2),(.8,72.8,.3),(-.9,74,.3),(2.1,74,.3),(.7,74.8,.25)]
views=[(.5,66.62,z+.5) for z in range(3,15)]+[(x+.5,66.62,12.5) for x in [-2,-1,1,2]]
for eye in views:
    for target in targets: assert not path(eye,target).intersection(v),(eye,target)
socket=layout['sockets']['altar']['record']
assert socket['block']==[0,3,0] and socket['stand']==[0,1,3] and socket['face']=='south'
assert all(p[1] < lo[1] for p in path((.5,66.62,3.5),(.5,67.5,1.0)))
assert layout['arrival']==[0,1,49] and layout['arena']==[0,1,-52]
print(f'PASS: {len(v)} runtime voxels; {len(cells)} empty envelope cells; {len(views)*len(targets)} unobstructed visual ray samples; original altar click below the mount; arrival and arena untouched.')
