"""Deterministic, virgin-only Seiva Ancestral art pass.
Applies ONLY to provenance-tagged tree cells, bounded adjacent tree growth
outside the original walk clearance, and contiguous garden floor inlays. No gameplay, no world I/O, no activation of Nexus 42."""
import math, heapq
from collections import deque, Counter
N=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
WOOD={'bark','woodlight','darkoak'}
LEAF={'leaf','leafsun','leafdark','leafbloom'}
def adj(p):
 return ((p[0]+a,p[1]+b,p[2]+c) for a,b,c in N)
def noise(x,y,z):
 return .50+.26*math.sin(x*.79+y*.35+z*.38)+.17*math.sin(z*.87+x*.27-y*.46)
def apply(V, tree_orig, root_path, walking, road):
 old=set(tree_orig)
 tree={p for p in old if V.get(p) in WOOD|LEAF}
 virgin=set((x//16,z//16) for x,y,z in V)
 # Preserve all floor, routes, chamber entrances, seed envelope, and fixed
 # anchors. Keep sculpture above Y79 except for grounded flutes outside all walk headspace.
 oldleaf={p for p in tree if p[1]>=80 and V[p] in LEAF}
 obsolete=oldleaf|{p for p in tree if V[p] in WOOD and (p[1]>=80 or p[1]>=77 and math.hypot(p[0]-33,p[2]+16)>4.3)}
 for p in obsolete:del V[p];tree.discard(p)
 # Structural buttresses over the existing woody base, NOT over reachable headspace.
 # Widen the lower trunk toward its native roots to avoid the 'stick + balls' look.
 clearance={(x,y+i,z) for x,y,z in walking for i in (0,1,2)}
 for y in range(65,80):
  cx=32.0+.055*(y-65);cz=-16.0
  radius=4.35-.065*(y-65) if y<70 else 3.28-.035*(y-70)
  for x in range(27,39):
   for z in range(-22,-10):
    p=(x,y,z)
    r=math.hypot(x-cx,z-cz)
    if r>radius*(1+.095*math.sin(math.atan2(z-cz,x-cx)*4+y*.11)):continue
    if p in V and p not in tree or p in clearance:continue
    if (x,y-1,z) not in V:continue
    V[p]='woodlight' if (x+2*z)%7==0 else 'bark';tree.add(p)
 # Broad asymmetric root fluting in previously nonwalkable columns.
 # Do not fill clearance or create floating additions. Avoid the seed
 # envelope entirely beneath Y71. These are short wood ribs, not straight walls.
 for ax,az in ((-4,-1),(3,-3),(4,2),(-1,4)):
  for i in range(7):
   t=i/6;y=65+i;cx=32+ax*(1-t);cz=-16+az*(1-t)
   for x,z in ((round(cx),round(cz)),(round(cx+.3),round(cz+1)),(round(cx-1),round(cz))):
    q=(x,y,z)
    if q in clearance or q in V and q not in tree or (x,y-1,z) not in V:continue
    V[q]='woodlight' if i%4==0 else 'bark';tree.add(q)
 # Every placement remains in the exact old chunk footprint, within local crown
 # envelope. Never overwrite an unrelated existing cell, including station.
 def put(p,mat):
  x,y,z=p
  if not (10<=x<=57 and 80<=y<=116 and -43<=z<=11 and (x//16,z//16) in virgin):return
  if p in V and p not in tree:return
  if V.get(p) in WOOD and mat in LEAF:return
  V[p]=mat;tree.add(p)
 def ellipsoid(center,radii,mat,rough=.16):
  x,y,z=center;rx,ry,rz=radii
  for a in range(math.floor(x-rx-1),math.ceil(x+rx+1)+1):
   for b in range(math.floor(y-ry-1),math.ceil(y+ry+1)+1):
    for c in range(math.floor(z-rz-1),math.ceil(z+rz+1)+1):
     d=((a-x)/rx)**2+((b-y)/ry)**2+((c-z)/rz)**2
     q=noise(a,b,c)
     if d>1+rough*(q-.5):continue
     m=mat
     if mat=='leaf':
      light=(b-y)/ry*.46+.48*math.sin(a*.29+c*.25)+.25*math.cos(b*.35-a*.31)+.13
      m='leafdark' if light<-.45 else 'leafsun' if light>.50 else 'leaf'
      if light>.80 and math.sin(a*.44-c*.37)>.76: m='leafbloom'
     put((a,b,c),m)
 # Distinct asymmetrical crowns with open vertical spaces. Top leader is not a
 # stack of spheres; smaller shoulders introduce extensions on each bough.
 # Massive lower fluting: two off-axis curved stems grow from the real
 # root bed, joining the bifurcated upper crown. The seed's annular envelope
 # remains entirely clear. Existing paved circulation is protected;
 # incidental clamberable root-top cells may change inside this art box.
 walk_clear={(x,y+i,z) for x,y,z in walking for i in (0,1,2)}
 def in_seed_annulus(x,y,z):
  if not 70<=y<=77:return False
  # Conservative radial shell containing all AABB samples, including diagonals.
  mn=math.hypot(max(0,x-32.5,32.5-(x+1)),max(0,z+15.5,-15.5-(z+1)))
  mx=max(math.hypot(x+u-32.5,z+w+15.5) for u in (0,1) for w in (0,1))
  return mn<=5.26 and mx>=4.34
 def rootstem(points):
  for (a,ra),(b,rb) in zip(points,points[1:]):
   n=max(1,math.ceil(math.dist(a,b)*3))
   for i in range(n+1):
    t=i/n;cx,cy,cz=(a[j]+(b[j]-a[j])*t for j in range(3));r=ra+(rb-ra)*t
    for x in range(math.floor(cx-r),math.ceil(cx+r)+1):
     for y in range(max(65,math.floor(cy-r)),min(89,math.ceil(cy+r))+1):
      for z in range(math.floor(cz-r),math.ceil(cz+r)+1):
       q=(x,y,z)
       if (x-cx)**2+(y-cy)**2+(z-cz)**2>r*r*(1+.12*math.sin(x*.9+z*.6+y*.3)):continue
       if not (10<=x<=57 and -43<=z<=11 and (x//16,z//16) in virgin) or in_seed_annulus(x,y,z):continue
       if q in V and q not in tree:continue
       if y<=71 and q in walk_clear and (road.get((x,z),('',-9))[1]<=1.2 or V.get((x,65,z)) not in WOOD|{'root','moss','moss2'}):continue
       if y<=67 and (x,y-1,z) not in V:continue
       V[q]='woodlight' if math.sin(x*.85+z*.45+y*.12)>.72 else 'bark';tree.add(q)
 rootstem([((27,66,-20),2.7),((25,71,-20),2.25),((24,76,-18),1.95),((26,81,-17),1.8),((28,86,-19),1.6),((24,89,-21),1.1)])
 rootstem([((38,66,-19),2.65),((41,71,-19),2.35),((41,76,-20),2.0),((38,81,-19),1.8),((39,88,-22),1.4)])
 rootstem([((32,66,-23),2.1),((34,71,-24),1.65),((35,77,-26),1.5),((32,83,-24),1.25)])
 # Long westward and eastward canopy tier extensions read as asymmetric
 # broad boughs rather than a central pillar with detached decorative balls.
 # Each bough carries a lopsided primary canopy, and multiple smaller
 # foliage fans at staggered heights. Adjacent masses overlap; leaf tips break
 # the silhouette, instead of seven isolated balls.
 crowns=[
  ((20,89,-23),(9,4.1,7.5), [((14,91,-19),(4.8,2.8,4.8)),((18,92,-28),(5,3.0,4.6)),((26,91,-19),(4.9,3.1,5.0)),((13,90,-12),(4.1,3.1,5.0)),((18,92,-9),(5.9,3.1,5.2))]),
  ((25,98,-27),(8.4,4.4,7.2), [((19,99,-25),(5.3,2.6,4.5)),((23,102,-31),(4.8,2.8,4.4)),((30,99,-24),(6.0,2.8,5.0))]),
  ((31,109,-23),(8.8,5.0,8.1), [((26,109,-18),(5,3.7,4.8)),((28,112,-25),(5,3.2,5.0)),((35,110,-19),(5.4,3.0,4.9))]),
  ((43,101,-25),(9.2,4.7,8.0), [((41,105,-28),(5.5,3.2,4.7)),((49,101,-21),(5.5,2.8,5.4)),((37,103,-22),(5.6,3.6,4.8))]),
  ((46,90,-8),(8.9,4.1,7.4), [((51,93,-10),(4.9,2.8,4.3)),((45,95,-14),(5.5,3.0,5.6)),((43,90,-2),(5.3,2.9,4.5)),((52,97,-18),(4.2,3.2,4.7))]),
  ((29,97,-8),(7.6,4.8,7.0), [((26,99,-6),(4.8,3.0,4.4)),((33,101,-13),(5.6,3.2,5.0)),((25,94,-12),(4.7,3.0,4.5))]),
  ((36,86,-2),(7.2,4.1,5.5), [((29,88,-2),(4.8,3.0,4.3)),((40,90,-4),(4.8,3.0,4.7)),((34,89,2),(4.0,2.9,4.0))]),
 ]
 for center,radii,lobes in crowns:
  ellipsoid(center,radii,'leaf',rough=.46)
  for shoulder,rr in lobes:ellipsoid(shoulder,rr,'leaf',rough=.36)
 # Face-connected taper along curved centreline. Continuous branched skeleton;
 # fills missing corner contacts instead of diagonal-only decorative tips.
 def limb(points):
  for (p0,r0),(p1,r1) in zip(points,points[1:]):
   n=max(1,math.ceil(math.dist(p0,p1)*2.25));prev=None
   for i in range(n+1):
    t=i/n;pos=tuple(round(a+(b-a)*t) for a,b in zip(p0,p1));r=r0+(r1-r0)*t
    if prev:
     bridge=list(prev)
     for k in range(3):
      while bridge[k]!=pos[k]:
       bridge[k]+=1 if pos[k]>bridge[k] else -1;put(tuple(bridge),'bark')
    ellipsoid(pos,(max(.75,r),max(.75,r),max(.75,r)), 'bark',rough=.12)
    prev=pos
 # The main trunk forks into a leaning leader, a broad right crown and
 # lower flared arms. The first flare starts above the seed orbit.
 limb([((33,80,-17),2.45),((30,87,-19),2.1),((29,95,-21),1.8),((30,103,-23),1.4),((31,109,-23),.8)])
 limb([((33,80,-17),2.2),((37,85,-18),2.0),((39,91,-22),1.6),((43,97,-25),1.2),((43,102,-25),.8)])
 limbs=[
  [((33,80,-16),1.55),((27,85,-18),1.35),((22,88,-21),1.05),((20,90,-23),.9),((14,91,-19),.7)],
  [((30,88,-19),1.55),((26,92,-23),1.4),((25,98,-27),1.1),((23,102,-31),.72)],
  [((39,91,-22),1.2),((42,96,-23),1.0),((46,100,-24),.8),((49,101,-21),.68)],
  [((36,84,-15),1.45),((39,86,-11),1.22),((44,90,-8),.95),((51,93,-10),.68)],
  [((31,89,-18),1.45),((31,92,-13),1.2),((29,97,-8),.9),((26,99,-6),.68)],
  [((33,80,-16),1.3),((34,83,-9),1.1),((36,86,-2),.85),((29,88,-2),.68)],
 ]
 for p in limbs:limb(p)
 limb([((26,84,-17),1.8),((22,86,-14),1.5),((17,89,-12),1.2),((13,90,-12),.75)])
 limb([((39,89,-22),1.5),((45,93,-20),1.2),((52,97,-18),.8)])
 # Sap networks: real contiguous voxels, not new objects or painted sky.
 # Prioritize southern/western bark surfaces visible from spawn and lookouts.
 wood={p for p in tree if V.get(p) in WOOD}|{p for p in old if p[1]<=65 and V.get(p) in {'moss','moss2','soil','tuff','tuff_bricks','basalt'}}
 # Reinclude the preserved y64 trace only as a routing endpoint, never repaint it.
 def is_surface(p):return any(q not in V for q in adj(p))
 surface={p for p in wood if is_surface(p)}
 def find(goal):
  return min(wood,key=lambda p:(sum((a-b)**2 for a,b in zip(p,goal))+(0 if p in surface else 2.2),p))
 def path(a,b):
  h=lambda q:sum(abs(x-y) for x,y in zip(q,b))
  queue=[(h(a),0.,a)];d={a:0.};prev={}
  while queue:
   _,cost,p=heapq.heappop(queue)
   if cost>d[p]+1e-8:continue
   if p==b:break
   for q in adj(p):
    if q not in wood:continue
    # Front-visible faces preferred. Interior connects a fork only if needed.
    front=(q[0]-1,q[1],q[2]) not in V or (q[0],q[1],q[2]+1) not in V
    nc=cost+1+(0 if q in surface else 3.4)+(0 if front else .5)
    if nc+1e-8<d.get(q,1e99):
     d[q]=nc;prev[q]=p;heapq.heappush(queue,(nc+h(q),nc,q))
  else:raise ValueError(('unconnected sap target',a,b))
  out=[b]
  while out[-1]!=a:out.append(prev[out[-1]])
  return out[::-1]
 junction=find((32,82,-13))
 base=find((31,67,-13))
 forks=[
  [find((25,65,-11)),find((29,66,-12)),base,find((30,72,-14)),find((34,76,-13)),find((32,79,-13)),junction],
  [find((37,65,-10)),find((35,66,-12)),base],
  # Descending original wooden roots expose the same mineral channel in rock
  # (evokes the worlds beneath the Nexus). No new dimension or fluids.
  [find((19,57,-25)),find((22,63,-23)),find((29,65,-18)),base],
  [find((36,57,-28)),find((33,63,-26)),find((32,66,-19)),base],
  [junction,find((32,91,-17)),find((33,101,-20)),find((34,107,-23))],
  [junction,find((28,85,-18)),find((24,89,-24)),find((21,94,-28))],
  [junction,find((39,85,-11)),find((44,88,-8))],
  [base,find((27,65,-20)),find((25,72,-19)),find((24,78,-17)),find((26,83,-16)),find((21,88,-14)),find((17,89,-12))],
  [find((38,65,-18)),find((41,72,-18)),find((42,78,-20)),find((39,84,-18)),junction],
 ]
 traces=[]
 for points in forks:
  route=[]
  for a,b in zip(points,points[1:]):route+=path(a,b)
  traces.append(route)
 network=set(q for t in traces for q in t)
 if not network:raise AssertionError('sap empty')
 seen={base};todo=deque(seen)
 while todo:
  p=todo.popleft()
  for q in adj(p):
   if q in network and q not in seen:seen.add(q);todo.append(q)
 if seen!=network:raise AssertionError('sap disconnected')
 visible=network&surface
 protected={(x,64,z) for x,z in root_path}
 # Mineral bank is contiguous with sap, not independent random blocks.
 bank={q for p in visible for q in adj(p) if q in surface and q not in network and q[1]>=56 and q[1]!=64 and V.get(q) in WOOD}
 for p in sorted(bank):
  x,y,z=p
  if p in protected:continue
  if y<=68 and noise(x,y,z)>.33:
   V[p]='mineral_tuff' if noise(x,y,z)<.52 else 'mineral_slate' if noise(x,y,z)>.69 else 'woodlight'
 # Continuous verdigris threads; restrained light nodes at separation >=5
 # blocks on exposed faces. With exact full-cube states, collision is unchanged.
 lights=[]
 main_mid={q for q in traces[0] if q in surface and 70<=q[1]<=79}
 # Select one exposed bark cell per middle Y slice, preserving the narrow
 # material appearance; the existing underlying route remains connected.
 midline=set()
 for y in range(70,80):
  candidates=[q for q in main_mid if q[1]==y]
  if candidates:midline.add(min(candidates,key=lambda q:(abs(q[0]-(31.2+.75*math.sin((y-69)*.51)))+.25*abs(q[2]+13),q)))
 midlights=set()
 for height in (72,78):
  if midline:midlights.add(min(midline,key=lambda q:(abs(q[1]-height),q)))
 for p in sorted(network,key=lambda p:(p[1],p[0],p[2])):
  if p in protected or p[1]==64 or p[1]==65 and V.get(p) not in WOOD:continue
  x,y,z=p
  if p in midlights:
   V[p]='seiva_light';lights.append(p);continue
  if 70<=y<=79 and p in visible and p not in midline:
   V[p]='woodlight';continue
  if p in visible and ((p[0]-1,p[1],p[2]) not in V or (p[0],p[1],p[2]+1) not in V) and 56<=y<=109 and len([q for q in lights if (q[1]>=88)==(y>=88) and q not in midlights])<(3 if y>=88 else 5) and all(math.dist(p,q)>=8 for q in lights) and noise(x,y,z)>.50:
   V[p]='seiva_light';lights.append(p)
  else:V[p]='seiva' if noise(x,y,z)>.46 else 'mineral_jade' if p in visible else 'woodlight'
 fruits=[]
 for cx,cy,cz in ((20,89,-23),(25,98,-27),(31,109,-23),(43,101,-25),(46,90,-8),(29,97,-8),(36,86,-2)):
  options=[q for q in tree if V.get(q) in LEAF and (q[0],q[1]-1,q[2]) not in V
     and all((q[0]+dx,q[1],q[2]+dz) in V for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
     and math.dist(q,(cx,cy,cz))<=7 and all(math.dist(q,f)>=5 for f in fruits)]
  if not options:continue
  # Choose low underside toward visible west/south. Embedded leaves remain as
  # supports, no additional entity or floating gold block.
  q=min(options,key=lambda p:(abs(p[0]-(cx-2))+abs(p[2]-(cz+2))*.8+(p[1]-cy),p))
  V[q]='amber';fruits.append(q)
 # Dark grain follows long strata, not salt-and-pepper decor.
 for p in sorted(tree&surface):
  if V.get(p)!='bark':continue
  x,y,z=p
  if math.sin(x*.85+z*.49+y*.13)>.72 and noise(x//2,y//6,z//2)>.37:
   V[p]='woodlight'
 # Trace shallow root strands into the garden near Fenda. Existing full floors
 # only, and never alter the established root pulse or paving. The branches
 # terminate under stone paths instead of drawing lines across circulation.
 touched=set()
 for line in (((30,-15),(26,-16),(22,-14),(18,-13),(15,-10)),
              ((33,-14),(36,-11),(39,-9),(41,-6)),
              ((34,-20),(36,-22),(40,-25))):
  for (xa,za),(xb,zb) in zip(line,line[1:]):
   n=max(1,math.ceil(math.hypot(xa-xb,za-zb)*2))
   for i in range(n+1):
    u=i/n;x=round(xa+(xb-xa)*u);z=round(za+(zb-za)*u);q=(x,64,z)
    if q in protected or q in touched or road.get((x,z),('',-9))[1]<=.7 or V.get(q) not in ('moss','moss2'):continue
    V[q]='bark' if noise(x,64,z)>.45 else 'mineral_jade';touched.add(q)
 # Two short fanning root ribs and small vegetation clusters in non-walk
 # pockets where prior floor was already occupied by decorative growth/root.
 # Do not turn accessible floor into a flower obstacle.
 ribs=0
 for route in (((30,67,-15),(28,66,-14),(26,65,-13),(24,65,-12)),
               ((34,67,-16),(36,66,-14),(38,65,-12),(40,65,-10)),
               ((33,67,-19),(34,66,-22),(37,65,-25))):
  for a,b in zip(route,route[1:]):
   n=max(1,math.ceil(math.dist(a,b)*2))
   for i in range(n+1):
    q=tuple(round(a[j]+(b[j]-a[j])*i/n) for j in range(3))
    x,y,z=q
    if q in clearance or road.get((x,z),('',-9))[1]<=.7 or (x,y-1,z) not in V:continue
    if q in V and V[q] not in WOOD|{'root','moss','moss2','mineral_jade','seiva'}:continue
    if q not in V:ribs+=1
    V[q]='woodlight' if (x-z)%4==0 else 'bark';tree.add(q)
 # On top of the existing moss shrubs/roots outside the walk strip grow
 # small clusters: already inaccessible platforms, not a walkable grove fence.
 buds=set()
 for (cx,cz) in ((22,-17),(37,-23),(40,-15),(24,-9),(17,-12)):
  options=[]
  for x in range(cx-2,cx+3):
   for z in range(cz-2,cz+3):
    if road.get((x,z),('',-9))[1]<=1.4:continue
    q=(x,65,z)
    if V.get(q) not in {'leaf','leafdark','leafsun','root','moss','moss2'}:continue
    options.append(q)
  for q in sorted(options,key=lambda p:math.dist((p[0],p[2]),(cx,cz)))[:3]:
   x,y,z=q;u=(x,y+1,z)
   V[q]='leaf' if noise(x,y,z)>.30 else 'leafdark';buds.add(q)
   if u not in V and u not in clearance and math.dist((x,z),(cx,cz))<1.7:
    V[u]='leafbloom' if (cx+cz)%3==0 else 'leafsun';tree.add(u);buds.add(u)
 # Purposeful ground clusters, only in moss cells beside the root court.
 # Plants are contiguous shrubs in three uneven pockets, not scattered cubes.
 planted=0
 for cx,cz in ((14,-10),(16,-16),(20,-10)):
  for x in range(cx-2,cx+3):
   for z in range(cz-2,cz+3):
    q=(x,65,z);d=math.hypot(x-cx,z-cz)
    if d>1.7 or road.get((x,z),('',-9))[1]<2.4 or V.get((x,64,z)) not in ('moss','moss2') or q in V:continue
    if noise(x,65,z)<.18:continue
    V[q]='leafdark' if d>1 else 'leaf';planted+=1
    if d<.8 and (x,66,z) not in V:V[x,66,z]='leafbloom';planted+=1
 print('Coherent root-court garden cells',planted)
 # These two newly reachable root ledges border a 3+ block fall on the initial
 # V4 pure audit; preserve the existing safe route with 1.5-block wall rims.
 for q in ((31,69,-24),(37,69,-20)):
  assert q not in V and (q[0],q[1]-1,q[2]) in V
  V[q]='wall'
 print('Root ribs added',ribs,'existing garden pockets enriched',len(buds),'mid sap lights',len(midlights))
 print('Garden root-floor inlays',len(touched))
 print('Sacred crown fruit nodes:',len(fruits))
 print('Seiva paths',len(network),'surface',len(visible),'banks',len(bank),'lights',len(lights),'tree cells',len(tree),'old leaves removed',len(oldleaf))
