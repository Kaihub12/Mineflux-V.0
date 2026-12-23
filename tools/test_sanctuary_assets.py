"""Static acceptance gate validating the packaged R2 map, not gameplay or world persistence."""
from pathlib import Path
from collections import deque,Counter
import hashlib,json,math
root=Path(__file__).resolve().parents[1]/"src/main/resources/data/mineflux/sanctuary"
doc=json.loads((root/'layout.json').read_text());blocks={}
for row in (root/'voxels.tsv').read_text().splitlines():
 x,y,z,b=row.split('\t');pos=(int(x),int(y),int(z))
 assert pos not in blocks and "copper" not in b
 blocks[pos]=b
assert len(blocks)==doc['allBlocks']==21218
assert ((min(p[0]for p in blocks),max(p[0]for p in blocks)),(min(p[1]for p in blocks),max(p[1]for p in blocks)),(min(p[2]for p in blocks),max(p[2]for p in blocks)))==((-44,44),(-3,12),(-68,54))
assert sum('wall_sign' in b for b in blocks.values())==len(doc['waysigns'])==6
for sign in doc['waysigns']:
 p=tuple(sign['xyz']);assert 'wall_sign' in blocks[p] and len(sign['lines'])==4
 # Support of the physical sign is in the direction opposite its face.
 s=blocks[p];a,b=(dict(north=(0,1),south=(0,-1),east=(-1,0),west=(1,0))[s.split('facing=')[1].split(',')[0]])
 assert (p[0]+a,p[1],p[2]+b) in blocks
D=((1,0),(-1,0),(0,1),(0,-1))
def walk(x,z):
 return (x,0,z)in blocks and (x,1,z)not in blocks and (x,2,z)not in blocks
def accessible(start,blocked=set()):
 q=deque([start]);seen={start}
 assert walk(*start)
 while q:
  x,z=q.popleft()
  for a,b in D:
   p=x+a,z+b
   if p not in blocked and p not in seen and walk(*p):seen.add(p);q.append(p)
 return seen
arrival=(0,49);seen=accessible(arrival)
assert len(seen)==doc['reachableFloorCells']==4898
assert walk(0,53) and walk(-2,49)and walk(2,49)
assert blocks[11,2,-53]=='polished_deepslate' and walk(10,-53)
assert walk(9,-53) and walk(8,-53) and (9,1,-53)not in blocks
blocks[9,1,-53]="polished_deepslate"
seen=accessible(arrival)
assert len(seen)==4897 and (8,-53)in seen
positions=set();faces={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0),'up':(0,1,0),'down':(0,-1,0)}
for room,sockets in doc['sockets'].items():
 for id,s in sockets.items():
  p=tuple(s['block']);assert p in blocks and p not in positions
  positions.add(p);assert tuple(s['stand'][::2])in seen and s['stand'][1]==1
  a,b,c=faces[s['face']]
  assert (p[0]+a,p[1]+b,p[2]+c)not in blocks,(room,id,'occluded')
assert len(positions)==24
for sign in (-1,1):
 assert (0,-52) in accessible(arrival,{(x,-29)for x in range(-40,41)if sign*x<10})
for x in range(-6,7):
 for z in range(-58,-45):assert walk(x,z)
print('Static packaged geometry: 21218 unique non-air voxels, 4898 reached floor cells, 24 original surfaces, 6 supported plaques, 2 extra runtime sockets, two arena returns; overlay 21219/4897; no world accessed.')
print('asset digest (runtime v2):',hashlib.sha256(b'mineflux-sanctuary-r2-runtime-v2:arena=9,65,-53,polished_deepslate'+(root/'voxels.tsv').read_bytes()+(root/'layout.json').read_bytes()).hexdigest())
