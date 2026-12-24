#!/usr/bin/env python3
"""Independent static plan gate; not a Minecraft playtest."""
from pathlib import Path
from collections import deque
import hashlib,json
ROOT=Path(__file__).resolve().parents[1]
p=ROOT/'src/main/resources/data/mineflux/trial/voxels.tsv'
raw=p.read_bytes()
assert hashlib.sha256(raw).hexdigest()=='e0dabe5938683b22babf07917c27fa257004d1b149abc3e8e8034b512fd5ec19'
v={}
for row in raw.decode().splitlines():
    xs,ys,zs,block=row.split('\t')
    x,y,z=map(int,(xs,ys,zs))
    assert (x,y,z) not in v and 0<=x<=31 and 62<=y<=77 and 0<=z<=63
    v[x,y,z]=block
assert len(v)==6856 and len({(x//16,z//16) for x,y,z in v})==8
assert set(v.values())=={'deepslate_bricks','polished_deepslate','deepslate_tiles','calcite',
 'waxed_weathered_cut_copper','ochre_froglight','polished_blackstone','chiseled_deepslate',
 'waxed_oxidized_cut_copper','pearlescent_froglight','polished_tuff','verdant_froglight'}
d=json.loads((ROOT/'src/main/resources/data/mineflux/dimension/infinity_trial.json').read_text())
assert d['type']=='mineflux:infinity_trial' and d['generator']['settings']['layers']==[]
assert d['generator']['settings']['biome']=='minecraft:the_void' and not d['generator']['settings']['features']
dimtype=json.loads((ROOT/'src/main/resources/data/mineflux/dimension_type/infinity_trial.json').read_text())
assert dimtype['fixed_time']==18000 and dimtype['ambient_light']==0.20 and not dimtype['natural'] and not dimtype['bed_works'] and not dimtype['respawn_anchor_works']
# The footprint is continuously supported, without holes or required jumps.
assert all((x,63,z) in v and (x,64,z) in v for x in range(32) for z in range(64))
walk={(x,z) for x in range(32) for z in range(64)
      if (x,64,z) in v and all((x,y,z) not in v for y in (65,66,67))}
entry=(15,4)
actions={(15,7),(7,16),(23,16),(15,23),(7,31),(23,31),(7,37),(23,37),(15,41),
         (7,49),(7,55),(23,49),(23,55),(15,60)}
def bfs(start,allowed):
    assert start in allowed, start
    q=deque([start]); seen={start}; dist={start:0}
    while q:
        x,z=q.popleft()
        for n in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if n in allowed and n not in seen:
                seen.add(n); dist[n]=dist[x,z]+1; q.append(n)
    return seen,dist
visited,dist=bfs(entry,walk)
assert visited==walk, 'detached walkable surface'
assert actions<=walk
# 3x3 interaction clearance and 5x5 shelters. Functional plates are full floor lights.
for x,z in actions:
    assert all((x+dx,z+dz) in walk for dx in (-1,0,1) for dz in (-1,0,1)),(x,z)
    assert v[x,64,z].endswith('_froglight'),(x,z)
    assert (x,z+1) in walk and (x+1,z) in walk
for x,z in ((7,49),(7,55),(23,49),(23,55)):
    assert all((x+dx,z+dz) in walk for dx in range(-2,3) for dz in range(-2,3))
# Two-column-wide routes from entrance to every objective independently of corner contacts.
w2={(x,z) for x,z in walk if all((x+dx,z+dz) in walk for dx in (0,1) for dz in (0,1))}
wide,_=bfs(entry,w2)
assert actions<=wide,'route narrower than two blocks'
# I must permit both routes, including requested observation/Travessia intermediate points.
def route_only(side):
    return {(x,z) for x,z in walk if 7<=z<=24 and (z<=10 or z>=19 or (x<=12 if side=='A' else x>=19))}
for side,mark,obs,inter in [('A',(7,16),(7,11),(10,13)),('B',(23,16),(23,11),(20,13))]:
    allowed=route_only(side)
    assert {mark,obs,inter,(15,23)}<=bfs((15,7),allowed)[0],side
    lengths=[bfs(a,allowed)[1][b] for a,b in zip([(15,7),obs,mark],[obs,mark,(15,23)])]
    print(f'Route {side} segments {lengths} blocks, independently connected')
# Every tear plate traversable within the room and no stage-lock geometry.
p2={(x,z) for x,z in walk if 27<=z<=42}
for a in ((7,31),(23,31),(7,37),(23,37)):
    assert {(7,31),(23,31),(7,37),(23,37),(15,41)}<=bfs(a,p2)[0]
p3={(x,z) for x,z in walk if 45<=z<=62}
for a in ((7,49),(7,55),(23,49),(23,55)):
    assert {(7,49),(7,55),(23,49),(23,55),(15,60)}<=bfs(a,p3)[0]
# Any authored decorative component has structural connection to base (six-axis contact).
q=deque(c for c in v if c[1]==63); structural=set(q)
while q:
    x,y,z=q.popleft()
    for n in ((x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)):
        if n in v and n not in structural: structural.add(n);q.append(n)
assert len(structural)==len(v),('disconnected components',len(v)-len(structural))
# Precompute owner contract separately, frozen across updates.
h=hashlib.sha256(b'mineflux-trial-meridiano-v1:y64:floor-up\n')
for x,z in sorted(actions,key=lambda a:(a[1],a[0])): h.update(f'{x},64,{z}\n'.encode())
h.update(raw)
assert h.hexdigest()=='19be6419cea2bcf26ed387da03d1de9944e4f9e0e8bc753a7efc64890ad3bbde'
assert all((x,z) not in walk for x in range(32) for z in (0,63))
assert all((x,z) not in walk for z in range(64) for x in (0,31))
print(f'TRIAL_LAYOUT_OK {len(v)} blocks, {len(walk)} connected floor cells, {len(wide)} 2x2 reachable supports, {len(actions)} actions, 4 shelters, 8 chunks, ground-connected decor, digest {h.hexdigest()}')
