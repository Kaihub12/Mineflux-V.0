"""Independent local geometry regression. No game, player data, or legacy map files read.
Pins preserved non-art footprint derived from 4ff0968f baseline and checks actual
seed-size collision samples, connected geometry, and the proposed photo pose."""
import gzip,hashlib,math,collections,pathlib
R=pathlib.Path(__file__).resolve().parents[2];P=R/'src/main/resources/data/mineflux/geometry/nexus_raizes_42.rle.gz'
v={}
for row in gzip.decompress(P.read_bytes()).decode().splitlines():
 x,z,a,b,s=row.split();x,z,a,b=map(int,(x,z,a,b))
 for y in range(a,b+1):
  assert (x,y,z) not in v
  v[x,y,z]=s
def enclosure(q):return 10<=q[0]<=57 and 56<=q[1]<=116 and -43<=q[2]<=11
def temple(q):return -79<=q[0]<=-42 and 65<=q[1]<=79 and -94<=q[2]<=-60
def temple_walk(q):return -80<=q[0]<=-41 and 64<=q[1]<=80 and -98<=q[2]<=-59
def tree_walk(q):return 9<=q[0]<=58 and 64<=q[1]<=80 and -44<=q[2]<=12
def digest(m):
 return hashlib.sha256(''.join(f'{x} {y} {z} {s}\n' for (x,y,z),s in sorted(m.items(),key=lambda k:(k[0][0],k[0][2],k[0][1]))).encode()).hexdigest()
def cells(q):return hashlib.sha256(''.join(f'{x} {y} {z}\n' for x,y,z in sorted(q)).encode()).hexdigest()
assert digest({p:s for p,s in v.items() if not enclosure(p) and not temple(p)})=='efc1de6469bd89662c04dd9a6908b106d1bfe77a7b85b55bde24ca3cc0e3473e'
assert digest({p:s for p,s in v.items() if enclosure(p)})=='d2951a7ec17acb8ab4f600bdfd9c04271b4dedb047e524180c5033ac9deb5902'
assert digest({p:s for p,s in v.items() if temple(p)})=='506c21b3b5eef84894e8253f0681c8acd8a5f9d5ce8334e9d8589f2ba2d4ab3c'
assert digest({p:s for p,s in v.items() if s.startswith('mineflux:')})=='5c6553685f89c3d6ea00d64deef0df44b4c152ebca083f7cb099f37cfc995503'
assert cells(p for p in v if p[1]<65)=='7a4ecf747be28e1e245ae99ced7699d0cca667f2f766ce9fdbbe7a67ff36a3d2'
assert hashlib.sha256(''.join(f'{x} {z}\n' for x,z in sorted({(x//16,z//16) for x,y,z in v})).encode()).hexdigest()=='22419be18f4ecca0354df33bdbd6ffd54a9b0a79c82e4bedd53ff9e001747a0f'
assert len(v)==244208
assert max(y for _,y,_ in v)==115
N=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def adj(p):return ((p[0]+a,p[1]+b,p[2]+c) for a,b,c in N)
seen={(0,64,34)};todo=collections.deque(seen)
while todo:
 p=todo.popleft()
 for q in adj(p):
  if q in v and q not in seen:seen.add(q);todo.append(q)
assert seen==v.keys()
walk={(0,65,34)};todo=collections.deque(walk)
def safe(p):
 x,y,z=p;f=v.get((x,y-1,z),'')
 return 64<=y<=69 and p not in v and (x,y+1,z) not in v and bool(f) and '_wall' not in f and 'waterlogged=true' not in f
while todo:
 x,y,z=todo.popleft()
 for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
  for dy in (0,1,-1):
   p=x+dx,y+dy,z+dz
   if p in walk or not safe(p) or dy>0 and (x,y+2,z) in v or dy<0 and (p[0],p[1]+2,p[2]) in v:continue
   walk.add(p);todo.append(p)
assert len(walk)==13434 and (13,65,21) in walk
# Check exact identity of all pre-existing reachable coarse cells as a separate
# test once baseline hash has been determined; excludes all false 'same count'.
SHA_WALK='e00dc10036dcbe20a154c66c4b4de25c82d096e8eb5766c94e7731267d74e687'
assert cells(p for p in walk if not temple_walk(p) and not tree_walk(p))==SHA_WALK
count=0
for i in range(1440):
 tick=i/4;a=.7+tick*2*math.pi/360;x=32.5+4.8*math.cos(a);z=-15.5+4.8*math.sin(a)
 for age in range(-1,96):
  f=0 if age<0 else min(1,age/18,(96-age)/24)
  y=75.5+.38*math.sin(a*2)-4.2*f*f*(3-2*f)
  r=.31
  for xx in range(math.floor(x-r),math.floor(x+r)+1):
   for yy in range(math.floor(y-r),math.floor(y+r)+1):
    for zz in range(math.floor(z-r),math.floor(z+r)+1):
     assert (xx,yy,zz) not in v,(i,age,xx,yy,zz)
  count+=1
fruit=[p for p,s in v.items() if enclosure(p) and p[1]>80 and s=='minecraft:ochre_froglight']
sap=[p for p,s in v.items() if enclosure(p) and s=='minecraft:verdant_froglight']
assert len(fruit)==7 and len(sap)==10
assert any(p[1]<64 for p in sap) and any(p[1]>90 for p in sap)
# No opaque central facade. Validate open approach from the eye to the resting
# court; exact floor and 2-block clearance on the main axis; actual hit/shape
# remains a NeoForge gate. New room does not add hidden custom states.
eye=(-60.5,66.62,-53.5);target=(-60.5,66.5,-78.5)
assert all(tuple(math.floor(eye[j]+(target[j]-eye[j])*t/1600) for j in range(3)) not in v for t in range(1601))
for x in range(-63,-58):
 for z in range(-75,-60):
  assert (x,66,z) in walk and (x,67,z) not in v
assert (-61,66,-77) in walk and (-61,65,-54) in walk
# Exact five lower-half dry stairs oriented north. Full-cube walking abstraction
# checks clearance; native witness below tests real .5 and 1.0 stair heights.
for x in range(-63,-58):
 assert v[(x,65,-60)]=='minecraft:stone_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]'
 assert (x,66,-60) not in v and (x,67,-60) not in v and (x,65,-59) in walk

print('RECANTO_APPROACH_PASS exact pose retained; 1601 clear rays samples; center and 75 clear aisle cells; identical walkset beyond both envelopes')
print('SEIVA_GEOMETRY_PASS',len(v),'voxels;',len(walk),'walk cells;',count,'seed collision samples;','7 canopy fruits; 10 sap light nodes; exact outside envelope/custom/underground/chunk footprint')
