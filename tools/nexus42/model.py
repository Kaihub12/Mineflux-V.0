"""Original isolated v42 geometry compiler. Source shapes are never loaded from or written to a save. Generates the final voxel snapshot resource and optional preview from the same states."""
import math,json,pathlib,hashlib,gzip,sys
from collections import deque, Counter
P=pathlib.Path(__file__).parent;doc=json.loads((P/'plan.json').read_text());polys=doc['districts'];paths=doc['paths'];widths=doc['widths']
V={}
# explicit vanilla palette, warm upper surfaces, dark only bedrock/deepslate base.
M={
 'wall':('#b1b39e','tuff_brick_wall'),'soil':('#946f4c','rooted_dirt'),'root':('#896f47','mangrove_roots'),
 'basin':('#86a7a0','prismarine_slab[type=bottom,waterlogged=true]'),'archive_glass':('#c1acd7','purple_stained_glass'),
 'sign':('#b09066','oak_wall_sign[facing=south,waterlogged=false]'),
 'deepslate':('#43525a','cobbled_deepslate'),'basalt':('#556365','polished_basalt'),'tuff':('#8f998b','tuff'),
 'tuff_bricks':('#a4a98f','tuff_bricks'),'andesite':('#a6ada0','polished_andesite'),'stone_bricks':('#c1bfaa','stone_bricks'),
 'stone':('#9ca08c','stone'),'calcite':('#ede4cf','calcite'),'cream':('#d7c2a0','smooth_sandstone'),
 'spruce':('#ad7a46','spruce_planks'),'oak':('#ba9361','stripped_oak_log'),'darkoak':('#76533b','dark_oak_log'),
 'bark':('#77573d','dark_oak_wood'),'woodlight':('#98744e','stripped_dark_oak_wood'),
 'copper':('#b57947','waxed_exposed_cut_copper'),'copperdark':('#a18a5f','waxed_exposed_copper'),
 'green_copper':('#618f79','waxed_oxidized_cut_copper'),'iron':('#a7aca4','iron_block'),
 'amber':('#f6cb80','ochre_froglight'),'moss':('#759259','moss_block'),'moss2':('#8ca466','moss_block'),
 'grass':('#8c9f61','grass_block'),'leaf':('#669054','azalea_leaves'),'leafsun':('#90ad5c','birch_leaves'),
 'leafdark':('#50774a','spruce_leaves'),'leafbloom':('#b39484','flowering_azalea_leaves'),
 'pearl':('#ddddd0','pearlescent_froglight'),'purple':('#9d7eb9','amethyst_block'),
 'purplelight':('#c5abd9','budding_amethyst'),'violet':('#857590','purple_terracotta'),
 'water':('#6c9c98','water (static concept)'),'prismarine':('#8ba79a','prismarine_bricks'),
 'ore_iron':('#c0a382','raw_iron_block'),'ore_magma':('#c88058','terracotta'),
 'ore_crystal':('#ab99c7','amethyst_block'),'ore_ice':('#abc9cf','packed_ice'),
 'ore_green':('#a2b979','lime_terracotta'),'ore_abyss':('#786484','purple_terracotta'),
 'ore_cosmic':('#c7bdd6','purpur_block'),'ore_flux':('#80ada4','oxidized_copper'),
 'mineral_tuff':('#8f9783','tuff'),'mineral_slate':('#526360','polished_basalt'),
 'mineral_jade':('#46786a','prismarine_bricks'),'seiva':('#497f6b','waxed_oxidized_copper'),
 'seiva_light':('#d4edbc','verdant_froglight'),
 'temple_stair':('#c1bfaa','stone_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]')
}
def rand(x,y,z,seed=0):
 q=(x*73856093 ^ y*19349663 ^ z*83492791 ^ seed*374761393)&0xffffffff
 q^=q>>16;q=q*0x7feb352d&0xffffffff;q^=q>>15;q=q*0x846ca68b&0xffffffff;q^=q>>16
 return q/4294967296
def setb(x,y,z,m):V[round(x),round(y),round(z)]=m
def box(x0,y0,z0,x1,y1,z1,m):
 for x in range(round(min(x0,x1)),round(max(x0,x1))+1):
  for y in range(round(min(y0,y1)),round(max(y0,y1))+1):
   for z in range(round(min(z0,z1)),round(max(z0,z1))+1):V[x,y,z]=m
def beam(a,b,m,r=0):
 n=max(1,int(math.dist(a,b)*1.6))
 for i in range(n+1):
  x,y,z=[a[j]+(b[j]-a[j])*i/n for j in range(3)]
  now=tuple(round(t) for t in (x,y,z))
  if i:
   cur=list(prev)
   for j in range(3):
    while cur[j]!=now[j]:
     cur[j]+=1 if now[j]>cur[j] else -1;u,w,v=cur;box(u-r,w-r,v-r,u+r,w+r,v+r,m)
  box(x-r,y-r,z-r,x+r,y+r,z+r,m);prev=now
def form(cx,cy,cz,rx,ry,rz,m,rough=.12):
 for x in range(int(cx-rx-1),int(cx+rx+2)):
  for y in range(int(cy-ry-1),int(cy+ry+2)):
   for z in range(int(cz-rz-1),int(cz+rz+2)):
    u=((x-cx)/rx)**2+((y-cy)/ry)**2+((z-cz)/rz)**2
    if u<=1+rough*(rand(x,y,z)-.5):
     mat=m
     if m=='leaf':
      q=rand(x//2,y//2,z//2,1)
      mat='leafsun' if q>.68 else 'leafdark' if q<.19 else 'leaf'
      if q>.96 and y>=cy:mat='leafbloom'
     setb(x,y,z,mat)
def pin(x,z,poly):
 inside=False
 for (a,b),(c,d) in zip(poly,poly[1:]+poly[:1]):
  if ((b>z)!=(d>z)) and x<(c-a)*(z-b)/(d-b)+a:inside=not inside
 return inside
def dist(p,a,b):
 vx=b[0]-a[0];vz=b[1]-a[1];u=max(0,min(1,((p[0]-a[0])*vx+(p[1]-a[1])*vz)/(vx*vx+vz*vz)))
 return math.hypot(p[0]-a[0]-u*vx,p[1]-a[1]-u*vz)
def pd(x,z,k):return min(dist((x,z),a,b) for a,b in zip(paths[k],paths[k][1:]))
land={};road={}
for x in range(-128,129):
 for z in range(-121,100):
  ds=min(paths,key=lambda k:pd(x,z,k)-widths[k]/2);q=pd(x,z,ds)-widths[ds]/2
  inside=[k for k,p in polys.items() if pin(x,z,p)]
  if inside or q<=1:
   land[x,z]=inside[0] if inside else 'bridge';road[x,z]=(ds,q)
# Terrain: older deepslate exposed lower, tuff visible close to the surface. Natural connected rock mass.
for (x,z),zone in land.items():
 edge=0
 for n in range(1,18):
  if any((x+dx,z+dz) not in land for dx,dz in ((n,0),(-n,0),(0,n),(0,-n))):break
  edge=n
 base=64-(5+min(18,edge)+int(2*rand(x//3,0,z//3)))
 for y in range(base,64):
  q=rand(x//2,y//2,z//2)
  mat='deepslate' if y<55 else 'basalt' if y<60 and q<.45 else 'tuff' if y<63 else 'tuff_bricks'
  setb(x,y,z,mat)
 k,q=road[x,z]
 if q<=0:
  mat='copper' if k=='retorno' and q<-.6 else 'andesite' if q<-1 else 'tuff_bricks'
  # deliberate lane strip pattern, one signed division rather than luminous flooring.
  if q<0 and k=='retorno':mat='spruce' if (x+z)%8 in (0,1) else 'andesite'
  if k!='retorno' and q>-.7:mat='oak' if k=='ida' else 'cream'
 else:
  # connected edge gardens, only plaza, canopy terrace and dedicated gardens; not random flower stools.
  root=math.dist((x,z),(32,-16))<14
  garden=zone=='evolução' and math.dist((x,z),(61,-77))<21
  green=zone=='praça' and (root or (z<-7 and x<24 and (edge<6 or x<-12)) or (z>6 and x<-13 and edge<7) or (21<z<37 and x<2 and edge<8) or (15<z<29 and x>13 and edge<7))
  archive=zone=='cartas' and (edge<4 or -62<x<-56 and 1<z<17)
  if root or garden or green or archive:mat='moss2' if rand(x//3,0,z//3)>.55 else 'moss'
  else:
   mat='tuff_bricks' if edge<3 or zone=='oficina' else 'stone_bricks' if rand(x//7,64,z//7)>.32 else 'andesite'
 setb(x,64,z,mat)
 # guard rails only actual cliff edges and paths, light coping, short natural variations
 # Guardrails are applied after geometry, with actual edge height and safe approaches.
# Stone causeway foundations visible and rooted, preserve path widths; no impossible suspended beams.
for x,z in land:
 k,q=road[x,z]
 if k in ('templo','evolução','retorno') and q<=-1 and land[x,z]=='bridge' and (x+z)%13==0:
  box(x,57,z,x,63,z,'tuff')
# plan-aligned route lamps at turns, small supported lantern columns.
for x,z in [(-6,31),(20,8),(42,-12),(55,-12),(61,10),(61,24),(53,34),(23,41),(-35,37),(-68,37),(-23,12),(-61,-49),(54,-46)]:
 if (x,z) in land:
  setb(x,65,z,'tuff_bricks');setb(x,66,z,'copperdark');setb(x,67,z,'amber');setb(x,68,z,'cream')
# Fenda low ring of tuff and sandstone, exposed amethyst shard as focal secondary.
for x in range(-8,9):
 for z in range(-8,9):
  d=math.hypot(x,z)
  if d<=7:setb(x,65,z,'tuff_bricks')
  if 5.5<=d<=7.2:setb(x,66,z,'cream')
  if 3<=d<=5 and (abs(x)<=1 or abs(z)<=1):setb(x,66,z,'copper')
box(-3,66,-3,3,67,3,'andesite')
for h in range(68,78):
 cx=(h-68)/4-1;rad=max(.8,2.4-(h-69)*.19)
 for x in range(-4,5):
  for z in range(-3,4):
   if abs(x-cx)+abs(z)*.8<rad:setb(x,h,z,'purplelight' if z==1 or x>=cx else 'purple')
for x in (-5,5):
 beam((x,66,0),(x*.6,70,0),'copperdark',.6)
 box(x-1,65,-1,x+1,66,1,'cream')
# Living basin and visible roots leading over the cliff. Moss connects with tuff shoulders.
for x,z in land:
 if math.dist((x,z),(18,-18))<4 and road[x,z][1]>1:V[x,64,z]='prismarine' if math.dist((x,z),(18,-18))>3 or road[x,z][1]<2 else 'basin'
# Trunk taper, split stems with wood grain patches and continuous roots from soil.
pre_tree=dict(V)
for y in range(65,93):
 dx=(y-65)*.085;cx=32+dx;cz=-16-.035*(y-65);r=max(1.3,3.2-(y-65)*.068)
 for x in range(27,39):
  for z in range(-22,-10):
   if math.hypot(x-cx,z-cz)<r:
    setb(x,y,z,'woodlight' if x>=cx and (x-z)%5==0 else 'bark')
for a in range(9):
 th=a*math.tau/9+.25;l=9+(a%3)*2
 ax=32+l*math.cos(th);az=-16+l*math.sin(th)
 beam((32,67,-16),(32+5*math.cos(th),65,-16+5*math.sin(th)),'bark',1.0)
 beam((32+5*math.cos(th),65,-16+5*math.sin(th)),(ax,64,az),'bark',.7)
 # Roots hug the rock on terrace edges where side descends; not a hanging ornament.
 if (round(ax),round(az)) not in land or a in (1,3,5):
  beam((ax,64,az),(ax+2*math.cos(th),57,az+2*math.sin(th)),'bark',.5)
for i,(x,y,z,rx,ry,rz) in enumerate([(21,84,-20,10,4,8),(31,96,-23,11,6,9),(43,91,-17,10,5,10),(36,86,-5,10,5,8),(26,91,-10,9,5,9),(39,99,-24,7,4,7)]):
 beam((33,77+i%3*3,-16),(x,y-3,z),'bark',1.0)
 beam((33,83,-16),(x,y,z),'woodlight',.65)
 form(x,y,z,rx,ry,rz,'leaf',.23)
tree_origin={p for p in V if V[p]!=pre_tree.get(p)};del pre_tree
# one orbiting seed, location of a single frame, root pulse not simulated.
# Single real seed supplied by existing NexusMotion; never place an extra static cube.
# Plant groundcover only patches rooted in the continuous living court and archive edges.
for x,z in land:
 if V.get((x,64,z)) in ('moss','moss2') and road[x,z][1]>2 and rand(x,65,z,2)>.93:
  # low azalea shrub or moss tuft; foliage connected to ground, not standalone little trees.
  setb(x,65,z,'leaf' if rand(x,65,z,3)>.45 else 'moss2')
# Arrival-side continuous planters and seating on marked garden soil.
for x,z in [(-9,29),(-12,22),(12,16),(17,-21),(23,-25)]:
 if (x,z) not in land or road[x,z][1]<2.0:continue
 for dx in range(-3,4):
  for dz in range(-2,3):
   if (x+dx,z+dz) in land and road[x+dx,z+dz][1]>1:
    setb(x+dx,64,z+dz,'moss')
    if abs(dx)==3 or abs(dz)==2:setb(x+dx,65,z+dz,'tuff_bricks')
 for dx in (-2,0,2):
  if road.get((x+dx,z),('',-1))[1]>1.5:setb(x+dx,65,z,'leaf')
# CARTAS: a clear plaza with open green pergola, two stand alleys and entry curator/3 pedestals.
# raised service deck Y65, paths enter via gentle slab/step not here a physics proof.
for x in range(-61,-20):
 for z in range(-5,25):
  if (x,z) in land:
   setb(x,65,z,'cream' if z in (1,16) or x in (-59,-29) else 'moss' if z in (0,17) else 'tuff_bricks')
# actual card stands ids/order (11 per side). Each open plinth and headpiece; no wall.
for i in range(22):
 a=i%11;x=-59+3*a;z=8+(13+(a&1)) if i<11 else 8-(11+(a&1))
 box(x,65,z,x,66,z,'cream');setb(x,67,z,'violet');setb(x,68,z,'purplelight')
# narrow shaded garden arcade on outer back of both galleries; keep main exhibit aisles exposed and lower.
for z in (-8,25):
 for x in (-61,-51,-41,-31):
  box(x,65,z,x,71,z,'oak');setb(x,72,z,'cream')
 box(-61,72,z,-29,72,z,'spruce')
 for x in range(-60,-29,3):
  beam((x,71,z),(x,72,z+(-2 if z>0 else 2)),'oak',0)
  if x%3==0:form(x,72,z,1.4,.9,1.7,'leaf',.12)
for z in (4,8,12):
 box(-31,65,z,-31,67,z,'cream');setb(-31,68,z,'purple')
# canopy just above oracle, visible as an open hex-ish pavilion, not blocking NPC at (-24,5).
for x,z in [(-35,1),(-35,15),(-27,1),(-27,15)]:
 box(x,65,z,x,72,z,'oak');box(x-1,65,z-1,x+1,65,z+1,'cream')
for x in range(-36,-25):
 for z in range(0,17):
  if min(abs(x+31),3)+abs(z-8)*.35<5: setb(x,74,z,'spruce' if abs(x+31)>2 else 'copper')
beam((-35,73,1),(-35,73,15),'oak',0);beam((-27,73,1),(-27,73,15),'oak',0)
# WORKSHOP one honest warm factory/hall: two roof slopes, clerestory, two chimneys, open east mouth.
for x in range(-107,-71):
 for z in range(-16,13):
  if (x,z) in land:setb(x,65,z,'tuff_bricks')
for x in (-106,-95,-84,-73):
 for z in (-15,12):
  box(x,66,z,x,77,z,'tuff_bricks');box(x-1,66,z-1,x+1,67,z+1,'cream')
 beam((x,77,-15),(x,77,12),'oak',0)
# wall panels on west and north, east open for clear approach at -74,0
box(-107,66,-15,-105,75,12,'tuff_bricks');box(-107,66,-15,-73,72,-14,'tuff_bricks')
for z in range(-16,13):
 h=77+int((14-abs(z+1))*.55)
 box(-107,h,z,-72,h,z,'copperdark' if z%3 else 'copper')
 if z in (-16,12):box(-107,h-1,z,-72,h-1,z,'oak')
for x in (-98,-78):
 box(x-2,66,-16,x+2,86,-12,'tuff_bricks');box(x-2,85,-16,x+2,86,-12,'copper')
 box(x-2,72,-11,x+2,73,-11,'amber')
# actual forge/module stations remain in open aisle, machine supports and gear racks anchored.
for x in (-96,-80):
 box(x-2,66,1,x+2,67,3,'oak');box(x-1,68,2,x+1,68,2,'iron')
for z in (-10,-7,-2,2,7,10):
 box(-105,66,z,-105,67,z,'oak');setb(-104,68,z,'iron')
# overhead supported crane/press
for x in (-91,-85):box(x,66,5,x,76,5,'tuff_bricks')
box(-91,76,5,-85,76,5,'copperdark');box(-88,70,5,-88,75,5,'iron');box(-89,69,4,-87,69,6,'iron')
# MARKET market marquise instead of repeated pitched roofs: shallow flat cantilever with beams & fabric inset.
for sx in (28,58):
 for z in (41,51,61):
  box(sx-4,65,z,sx-4,71,z,'tuff_bricks');box(sx+4,65,z,sx+4,71,z,'oak')
  beam((sx-4,71,z),(sx+4,71,z),'oak',0)
 for x in range(sx-5,sx+6):
  for z in range(39,65):
   y=72 if abs(x-sx)>=4 else 73
   setb(x,y,z,'cream' if abs(x-sx)==5 else 'spruce' if z%7==0 else 'copper')
 for z in (43,51,59):
  box(sx-1,65,z-1,sx+1,65,z+1,'oak')
# receiving crane and load (actual support to floor).
for x in (35,51):
 box(x-1,65,33,x+1,72,35,'tuff_bricks')
 beam((x,69,34),(x+(2 if x<43 else -2),72,34),'oak',0)
box(35,72,33,51,73,35,'copperdark')
box(42,69,34,42,72,34,'iron');box(40,68,32,44,68,36,'spruce')
box(41,69,33,43,69,35,'ore_iron')
# gate framing of eight portals, mouth open, color only small stripes. Preserve plane ±13.
accent=['ore_iron','ore_crystal','ore_magma','ore_ice','ore_green','ore_abyss','ore_cosmic','ore_flux']
for i in range(8):
 gx=70+(i%4)*12;gz=-13 if i<4 else 13;col=accent[i]
 for side in (-1,1):
  box(gx+side*5,65,gz,gx+side*4,72,gz,'tuff_bricks')
  setb(gx+side*5,68,gz,col);setb(gx+side*5,69,gz,col)
  box(gx+side*4,73,gz,gx+side*3,74,gz,'cream')
  box(gx+side*3,75,gz,gx+side*2,75,gz,'tuff_bricks')
 box(gx-2,76,gz,gx+2,76,gz,'cream');setb(gx,77,gz,col)
 for dx in (-5,5):setb(gx+dx,65,gz+(2 if i<4 else -2),'amber')
# Recanto da Nascente: an intentionally open landscape on the old annex
# island. Main approach enters directly into a resting square, no roof or
# opaque gate. Preserve center feet -61,66,-77 and five-block bridge approach.
# This entirely replaces the virgin blueprint's nonfunctional temple annex.
from recanto import build as build_recanto
build_recanto(V,land,road,rand)
# progression garden, connected clean terrace, five distinct altars, stone rosette at center.
for x,z,m in [(77,-77,'ore_flux'),(66,-92,'ore_green'),(48,-86,'ore_magma'),(48,-68,'ore_iron'),(68,-63,'purple')]:
 for i in range(-2,3):
  for j in range(-2,3):
   if abs(i)+abs(j)<4:setb(x+i,64,z+j,'stone_bricks')
 setb(x,65,z,'cream');setb(x,66,z,m);setb(x,67,z,'archive_glass')
for x in range(52,71):
 for z in range(-86,-67):
  d=math.hypot(x-61,z+77)
  if 6<d<8.5:setb(x,64,z,'cream')

# === v42 structural finalization ===
# Living ground: soil behind retained moss edges and a coherent planted grove across
# the northwest bowl. No evenly spaced flowers. Keep every marked route open.
for x,z in land:
 if land[x,z]=='praça' and road[x,z][1]>1.0:
  # asymmetrical, connected garden patches around Fenda, not a flat plaza of stone
  v=((x+10)/9)**2+((z+12)/11)**2
  w=((x-13)/9)**2+((z+15)/10)**2
  if (v<1 or w<1 or math.dist((x,z),(29,-16))<13) and math.hypot(x,z)>8:
   setb(x,63,z,'soil');setb(x,64,z,'moss' if (x+z)%4 else 'moss2')
   if road[x,z][1]>3 and rand(x//2,64,z//2,18)>.84 and math.dist((x,z),(29,-16))<9:
    setb(x,65,z,'root' if (x-z)%3==0 else 'leaf')
# Remove isolated edge-side dangling architecture by giving decks actual side foundations:
# all foot sockets sit on new anchored rock, even if a diagonal polygon clipped them.
# Roof seams overlap on both heights; the beams are attached to their posts.
for a in range(-107,-71):
 for z in range(-16,12):
  h=77+int((14-abs(z+1))*.55);hn=77+int((14-abs(z+2))*.55)
  if h!=hn:setb(a,min(h,hn),z if h>hn else z+1,'spruce')
# the market canopy's center attaches to the outside wings; workshop roof has continuous beams
for sx in (28,58):
 for z in range(39,65):
  for side in (-1,1):setb(sx+side*3,72,z,'oak')
for x in (-106,-95,-84,-73):
 for z in range(-15,13):
  h=77+int((14-abs(z+1))*.55)
  box(x,77,z,x,h,z,'oak')
# actual rotor axle supports, not front decorative assemblies disconnected from workshop facade.
for x,y in [(-88,81),(-78,79)]:
 box(x-1,66,-15,x+1,y,-15,'tuff_bricks')
 box(x-1,y-1,-16,x+1,y+1,-15,'iron')
# Compact garden altar shrine below existing animated evolution crystal ring; bases not blocking approaches.
box(59,65,-79,63,65,-75,'tuff_bricks')
box(60,66,-78,62,69,-76,'cream')
setb(61,70,-77,'purple')
# No duplicate seed, no extra progression system.
# Static bounded markers from source code: no arbitrary mod block registrations.
A=[]
for line in (P/'anchors.tsv').read_text().splitlines():
 n,x,y,z=line.split();A.append((n,int(x),int(y),int(z)))
C=[]
for line in (P/'contracts.tsv').read_text().splitlines():
 n,x,y,z,*rest=line.split();C.append((n,int(x),int(y),int(z),rest))
def ensure_material(state):
 state=state if ':' in state.split('[')[0] else 'minecraft:'+state
 for a,(_,v) in M.items():
  test=v if ':' in v.split('[')[0] else 'minecraft:'+v
  if state==test:return a
 key='id:'+state
 # arbitrary colors are display approximations only, never generated textures
 color='#a79e89' if state.startswith('mineflux:atelier') else '#9d9dba' if state.startswith('mineflux:district') else '#b6b193'
 if 'glass' in state:color='#81aaa4'
 M[key]=(color,state);return key
def setid(x,y,z,state):setb(x,y,z,ensure_material(state))
def fill_below(x,y,z,m='tuff'):
 # Soil socket integrated into floor at edge; no isolated floating floor.
 for yy in range(61,y+1):
  if (x,yy,z) not in V:setb(x,yy,z,m)
def clear(x,y,z):
 V.pop((x,y,z),None)
def passable(x,y,z):
 fill_below(x,y-1,z)
 if V[x,y-1,z] in ('basin','wall'):setb(x,y-1,z,'tuff_bricks')
 clear(x,y,z);clear(x,y+1,z)
# Restore root pulse at fixed y64 beneath existing renderer; no obstruction on the walking strip.
for n,x,y,z,rest in C:
 if n=='root':
  fill_below(x,y,z);setb(x,y,z,'woodlight' if (x-z)%3==0 else 'bark')
# Sanitize walk-band only at road surfaces, not the entire area. Earlier decorative root surface
# may project one block into the band, so it is carved into the actual walking surface.
for x,z in land:
 if road[x,z][1] <= -.6:
  raised=(-61<=x<=-21 and -5<=z<=24) or (-107<=x<=-72 and -16<=z<=12) or (-78<=x<=-44 and -93<=z<=-61)
  h=66 if raised else 65
  if raised:fill_below(x,65,z)
  passable(x,h,z)
# Nine informational block positions and stable custom physical station models.
for n,x,y,z,rest in C:
 if n=='lore':
  fill_below(x,y,z);setid(x,y,z,rest[0]);clear(x,y+1,z);clear(x,y+2,z)
 if n=='altar':
  fill_below(x,64,z);setb(x,65,z,'cream');setid(x,66,z,rest[0]);setid(x,67,z,rest[1])
 if n=='device':
  fill_below(x,y-1,z);setid(x,y,z,rest[0])
  # keep a clear view over the model; arcade above head-height intentionally retained
  if ('folio_' in rest[0] or rest[0].endswith(('forge','modules','sell','bag','receipt','balance','album','talents'))):clear(x,y+1,z)
# Original R1 service anchors reachable with assigned feet height; actual booth floors distinct from walking level.
for n,x,y,z in A:
 if n.startswith('approach_') or n.startswith('npc') or n.startswith('draw_approach') or n.startswith('altar_approach'):
  passable(x,y,z)
 if n=='drawstand':
  fill_below(x,y-1,z);setb(x,y,z,'tuff_bricks')
 if n=='geardisplay':
  fill_below(x,y-1,z);setb(x-1,y,z,'oak');clear(x,y,z);clear(x,y+1,z)
 if n=='secret':
  passable(x,y,z)
  setid(x,y-1,z,('gilded_blackstone','amethyst_block','gold_block','sea_lantern')[[a[1:] for a in A if a[0]=='secret'].index((x,y,z))])
for n,x,y,z,rest in C:
 if n=='sector':passable(x,y,z)
 if n=='managed' and rest[0]=='SIGN':
  clear(x,y,z);clear(x,y+1,z);clear(x,y+2,z)
# RH: the forge/modules query must be clickable from the marked approach. Keep
# the support at y66, remove the y67 front lip in a three-block aperture.
for sx in (-96,-80):
 for x in range(sx-1,sx+2):clear(x,67,1)
# portal center and approach must never get obstructed by frame, plants or extra machine.
for i in range(8):
 x=70+(i%4)*12;z=-13 if i<4 else 13;step=1 if i<4 else -1
 for a in range(-3,4):
  for d in range(0,5):
   pz=z+step*d
   for y in range(65,74):clear(x+a,y,pz)
   fill_below(x+a,64,pz)
 # actual waxed sign text is supplied by runtime integration exactly once, layout labels().
 setid(x+5,68,z+step,'oak_wall_sign[facing='+('south' if step==1 else 'north')+',waterlogged=false]')
 # Inlaid (not raised) border signals trigger plane at z±11, distinct from decorative gates.
 for a in range(-2,3):setb(x+a,64,z+step*2,'pearl' if abs(a)==2 else 'andesite')
# Finish visible supports (not ghost decorative roofs). Extend select beam ends with columns within designs.
for x,z,h in [(-61,-8,71),(-31,-8,71),(-61,25,71),(-31,25,71),(-35,1,73),(-35,15,73),(-27,1,73),(-27,15,73)]:
 fill_below(x,64,z);box(x,65,z,x,h,z,'oak')
# Historic chapter trace (not a second owner/NPC): interrupted rail and jaws on same stage.
for x in range(-100,-87):
 if x not in (-94,-93):
  for z in (10,12):
   if (x,z)!=(-88,10):setb(x,65,z,'copperdark')
for x in (-100,-94):
 box(x,66,14,x,76,14,'tuff_bricks')
box(-100,76,14,-94,76,14,'oak')
for r,row in enumerate(('#....','##..#','.#..#','.####')):
 for j,c in enumerate(row):
  setb(-95-j,72-r,14,'iron' if c=='#' else 'spruce')
# Connect roof arch seams and foliage branch joints face-by-face (previous maquette was not a support proof).
for x,z,h in [(-35,1,74),(-35,15,74),(-27,1,74),(-27,15,74)]:
 # climb from beam to canopy edge, not free shade in the air
 if (x,74,z) not in V:
  tx=-33 if x< -31 else -29
  tz=4 if z<8 else 12
  beam((x,73,z),(tx,74,tz),'oak')
# 5-wide transitional step at the Recanto bridge mouth. Bottom stairs face
# north into the raised floor. They are vanilla full-width, with immutable
# dry state and two actual .5-block rises. Shape collision checked natively.
for x in range(-63,-58):
 setb(x,65,-60,'temple_stair');clear(x,66,-60);clear(x,67,-60)
# terrain guard rails on new island cliff top; don't add rails inside a station's approach.
ground_xy={(x,z) for x,y,z in V if y==64}
reserved={(x,z) for n,x,y,z in A if n.startswith('approach_') or n.startswith('npc') or n.startswith('draw_approach') or n.startswith('altar_approach') or n=='secret'}
reserved|={(x,z) for n,x,y,z,r in C if n in ('sector','lore')}
for x,z in sorted(ground_xy):
 if all((x+dx,z+dz) in ground_xy for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):continue
 y=66 if (x,65,z) in V and ((-61<=x<=-21 and -5<=z<=24) or (-107<=x<=-72 and -16<=z<=12) or (-78<=x<=-44 and -93<=z<=-61)) else 65
 if (x,z) in reserved or (x,y,z) in V or (x,y+1,z) in V:continue
 setb(x,y,z,'wall')
# A floor map guards exposed falls, including raised service decks. Fence/wall top is
# not a walkable block (collision 1.5 block). Never guard a hidden marker or station feet.
def occupancy(x,y,z):return (x,y,z) in V
def safe_feet(p):
 x,y,z=p
 return (x,y-1,z) in V and V[x,y-1,z] not in ('wall','basin') and not occupancy(x,y,z) and not occupancy(x,y+1,z)
dirs=((1,0),(-1,0),(0,1),(0,-1))
def walk():
 start=(0,65,34);seen={start};todo=deque(seen)
 while todo:
  x,y,z=todo.popleft()
  for dx,dz in dirs:
   for dy in (0,1,-1):
    pos=x+dx,y+dy,z+dz
    if not 64<=pos[1]<=69 or not safe_feet(pos) or (dy>0 and occupancy(x,y+2,z)) or (dy<0 and occupancy(pos[0],pos[1]+2,pos[2])) or pos in seen:continue
    seen.add(pos);todo.append(pos)
 return seen
for attempt in range(4):
 seen=walk();danger=[]
 for x,y,z in sorted(seen):
  for dx,dz in dirs:
   tx,tz=x+dx,z+dz
   if all(not occupancy(tx,yy,tz) for yy in range(y-3,y+2)):
    danger.append((x,y,z));break
 if not danger:break
 for x,y,z in danger:
  if (x,z) in reserved:raise ValueError(f'Guard needed at functional anchor {(x,y,z)}')
  setb(x,y,z,'wall')
 print('Guarded fall edges:',len(danger))
else:raise ValueError('Fall guard iteration did not converge')
# Localized Yggdrasil/Seiva Ancestral slice after routes/service contracts.
# Changes sculpture above the old orbit only; all other changes are tree materials.
from seiva import apply as enrich_tree
enrich_tree(V,tree_origin,[(x,z) for n,x,y,z,_ in C if n=='root'],walk(),road)
# No unconnected voxel island: tiny disconnected decorative leaf/cap tips can be omitted
# safely because this is a virgin layout, never altering a save. Structural components
# larger than 32 blocks fail and must be redesigned, not silently discarded.
neighbors=lambda p:((p[0]+1,p[1],p[2]),(p[0]-1,p[1],p[2]),(p[0],p[1]+1,p[2]),(p[0],p[1]-1,p[2]),(p[0],p[1],p[2]+1),(p[0],p[1],p[2]-1))
start=(0,64,34);todo=deque([start]);seen={start}
while todo:
 for q in neighbors(todo.popleft()):
  if q in V and q not in seen:seen.add(q);todo.append(q)
detached=set(V)-seen
# Only isolated nonfunctional ornamental tips may be removed, and deletion count is recorded.
if detached:
 groups=[]
 while detached:
  cr=detached.pop();c={cr};todo=deque([cr])
  while todo:
   for q in neighbors(todo.popleft()):
    if q in detached:detached.remove(q);c.add(q);todo.append(q)
  groups.append(c)
 for c in groups:
  if len(c)>32 or any(V[q].startswith('id:mineflux:') for q in c):
   raise ValueError(f'Unsupported component {len(c)} at {min(c)} to {max(c)}')
  for q in c:del V[q]
 print('Removed only detached decorative tips:',sum(map(len,groups)))
# Canonical final block states. Foliage is persistent, oxidized copper deliberately waxed.
def state(m):
 b=M[m][1]
 if b.endswith('_leaves'):b+='[persistent=true]'
 if b=='oxidized_copper':b='waxed_oxidized_copper'
 if b=='budding_amethyst':b='amethyst_block' # no chance of ambient growth on static model
 if ':' not in b.split('[')[0]:b='minecraft:'+b
 return b
out=P.parent.parent/'src/main/resources/data/mineflux/geometry'
out.mkdir(parents=True,exist_ok=True)
# Run-length encoding along Y, sorted by X,Z,Y; plain UTF-8 canonical final list for digest.
items=sorted(V,key=lambda p:(p[0],p[2],p[1]))
h=hashlib.sha256();runs=[];prev=None
for x,y,z in items:
 b=state(V[x,y,z]);h.update(f'{x} {y} {z} {b}\n'.encode())
 if prev is not None and prev[:2]==(x,z) and prev[3]+1==y and prev[4]==b:
  prev=(x,z,prev[2],y,b)
 else:
  if prev:runs.append(prev)
  prev=(x,z,y,y,b)
if prev:runs.append(prev)
data=''.join(' '.join(map(str,r))+'\n' for r in runs).encode()
(out/'nexus_raizes_42.rle.gz').write_bytes(gzip.compress(data,compresslevel=9,mtime=0))
manifest={'layout':42,'dimension':'mineflux:nexus_v2','blocks':len(items),'runs':len(runs),'digest':h.hexdigest(),'bounds':[min(p[0] for p in items),min(p[1] for p in items),min(p[2] for p in items),max(p[0] for p in items),max(p[1] for p in items),max(p[2] for p in items)],'chunks':len({(x//16,z//16) for x,y,z in items}),'palette':dict(Counter(state(V[p]) for p in items))}
(out/'nexus_raizes_42_manifest.json').write_text(json.dumps(manifest,indent=2,sort_keys=True)+'\n')
print('Generated',manifest)
if '--mesh' not in sys.argv:sys.exit(0)
import numpy as np
# Geometry export visible all six faces, keyed by material; no authored Minecraft model.
names=list(M);idx={k:i for i,k in enumerate(names)}
verts=[];faces=[];mids=[];cent=[]
sides=[
 ((1,0,0),[(1,0,0),(1,1,0),(1,1,1),(1,0,1)]),
 ((-1,0,0),[(0,0,1),(0,1,1),(0,1,0),(0,0,0)]),
 ((0,1,0),[(0,1,1),(1,1,1),(1,1,0),(0,1,0)]),
 ((0,-1,0),[(0,0,0),(1,0,0),(1,0,1),(0,0,1)]),
 ((0,0,1),[(1,0,1),(1,1,1),(0,1,1),(0,0,1)]),
 ((0,0,-1),[(0,0,0),(0,1,0),(1,1,0),(1,0,0)])]
# subsequent renderer labels dimensions; Blender axes x, -z, y to put +Y Minecraft up.
def emit(x,y,z,mat,cs,off=(0,0,0),scale=(1,1,1)):
 j=len(verts);verts.extend((x+off[0]+a*scale[0],-(z+off[2]+c*scale[2]),y+off[1]+b*scale[1]) for a,b,c in cs)
 faces.append((j,j+1,j+2,j+3));mids.append(idx[mat]);cent.append((x+.5,y+.5,z+.5))
for (x,y,z),mat in V.items():
 if mat=='temple_stair':
  # south low half and north upper riser; shape-only rendering approximation
  for off,scale in (((0,0,0),(1,.5,1)),((0,.5,0),(1,.5,.5))):
   for (_,_,_),cs in sides:emit(x,y,z,mat,cs,off,scale)
  continue
 for (dx,dy,dz),cs in sides:
  if (x+dx,y+dy,z+dz) in V and V[x+dx,y+dy,z+dz]!='temple_stair':continue
  emit(x,y,z,mat,cs)
np.savez_compressed(P/'mesh.npz',verts=np.array(verts,dtype=np.float32),faces=np.array(faces,dtype=np.int32),mids=np.array(mids,dtype=np.int16))
(P/'materials.json').write_text(json.dumps({'names':names,'palette':M},indent=2))
print('voxels',len(V),'faces',len(faces),'dark deepslate and basalt only',sum(v in ('deepslate','basalt') for v in V.values()),'floor columns',len(land))
