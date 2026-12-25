#!/usr/bin/env python3
"""Independent conservative voxel/AABB oracle; no registry or NeoForge physics."""
import csv,sys,math,json,collections,hashlib
from pathlib import Path
D=((1,0),(-1,0),(0,1),(0,-1))
FACES={"east":(1,0),"west":(-1,0),"south":(0,1),"north":(0,-1)}
E=1e-7;HALF=.299;HEIGHT=1.8
checks=0
def req(b,msg):
    global checks
    checks+=1
    if not b:raise AssertionError(msg)
def loadmap(path):
    with path.open() as f:return {(int(r['x']),int(r['y']),int(r['z'])):r['state'] for r in csv.DictReader(f,delimiter='\t')}
def loadposes(path):
    q=collections.defaultdict(list)
    with path.open() as f:
        for r in csv.DictReader(f,delimiter='\t'):
            q[r['group']].append((int(r['x']),int(r['feet2']),int(r['z'])))
    return q
def loadhatches(path):
    with path.open() as f:return [(int(r['x']),int(r['z']),int(r['base_y']),int(r['top_y']),r['facing']) for r in csv.DictReader(f,delimiter='\t')]
def box(p,state):
    x,y,z=p
    if state=="minecraft:air":return None
    if "_slab[" in state:
        req("type=bottom" in state and "waterlogged=false" in state,"unsupported slab")
        return x,y,z,x+1,y+.5,z+1
    if "ladder[" in state:
        f=state.split("facing=")[1].split("]")[0].split(",")[0]
        if f=="east":return x,y,z,x+.1875,y+1,z+1
        if f=="west":return x+.8125,y,z,x+1,y+1,z+1
        if f=="south":return x,y,z,x+1,y+1,z+.1875
        if f=="north":return x,y,z+.8125,x+1,y+1,z+1
        raise AssertionError("bad ladder state")
    if any(x in state for x in ("stairs","wall[","fence","pane","snow[","carpet","door","water","fluid")):
        raise AssertionError("block shape unknown "+state)
    return x,y,z,x+1,y+1,z+1
def intersect(a,b):
    return b is not None and all(a[i+3]>b[i]+E and b[i+3]>a[i]+E for i in range(3))
class Graph:
    def __init__(self,static,ore,variant):
        self.static=static;self.mask=set(ore)
        self.world=dict(static)
        for p,s in ore.items():
            if variant=="full" or variant=="partial" and (p[0]*7+p[1]*3+p[2]*5)%5 in (0,1):
                self.world[p]=s
        self.boxes={}
        for p,s in self.world.items():
            b=box(p,s)
            if b is not None:self.boxes[p]=b
        self.edges={};self.safes={}
    def clearbody(self,a):
        for x in range(math.floor(a[0]),math.ceil(a[3])):
            for y in range(math.floor(a[1]),math.ceil(a[4])):
                for z in range(math.floor(a[2]),math.ceil(a[5])):
                    if intersect(a,self.boxes.get((x,y,z))):return False
        return True
    @staticmethod
    def body(f,y=None):
        x,feet2,z=f;y=feet2/2 if y is None else y
        return x+.5-HALF,y+E,z+.5-HALF,x+.5+HALF,y+HEIGHT,z+.5+HALF
    def clear(self,f):
        x,h,z=f
        if abs(x)>15 or abs(z)>15 or h/2<45 or h/2+HEIGHT>89:return False
        return self.clearbody(self.body(f))
    def safe(self,f):
        v=self.safes.get(f)
        if v is not None:return v
        x,h,z=f;y=h/2;p=(x,math.floor(y-E),z);base=self.boxes.get(p);body=self.body(f)
        # Deliberately refuse ore support even if it would shorten the route.
        # No reliance on a mined or hot ore floor.
        v=(p not in self.mask and base is not None and abs(base[4]-y)<E
                and base[0]<=body[0]+E and base[3]>=body[3]-E
                and base[2]<=body[2]+E and base[5]>=body[5]-E and self.clear(f))
        self.safes[f]=v;return v
    def step(self,a,b):
        if abs(a[0]-b[0])+abs(a[2]-b[2])!=1 or abs(a[1]-b[1])>1 or not self.safe(a) or not self.safe(b):return False
        y=max(a[1],b[1])/2;u=self.body(a,y);v=self.body(b,y)
        return self.clearbody(tuple(min(u[i],v[i]) if i<3 else max(u[i],v[i]) for i in range(6)))
    def adjacent(self,a):
        if a not in self.edges:
            self.edges[a]=[(a[0]+dx,a[1]+dh,a[2]+dz) for dx,dz in D for dh in (-1,0,1)
                      if self.step(a,(a[0]+dx,a[1]+dh,a[2]+dz))]
        return self.edges[a]
    def dist(self,a):
        if not self.safe(a):return {}
        d={a:0};q=collections.deque((a,))
        while q:
            p=q.popleft()
            for f in self.adjacent(p):
                if f not in d:d[f]=d[p]+1;q.append(f)
        return d
    def ladder(self,x,y,z,facing):
        dx,dz=FACES[facing];s=self.world.get((x,y,z));back=(x-dx,y,z-dz)
        return s=="minecraft:ladder[facing="+facing+"]" and self.clear((x,2*y,z)) and self.boxes.get(back)==(back[0],y,back[2],back[0]+1,y+1,back[2]+1) and back not in self.mask

def prove(id,static,ore,poses,hatches,variant):
    g=Graph(static,ore,variant);spawn=poses["spawn"][0];peer=poses["peer"][0];quick=poses["quick"][0];lower=poses["lower"][0];ramp=poses["ramp"]
    for group,fs in poses.items():
        for f in fs:
            if group.startswith("hatch_top"):
                req(g.clear(f),f"{id}/{variant} hatch top {f}")
            else:req(g.safe(f),f"{id}/{variant} unsafe {group} {f}")
    side=-1 if id==2 else 1
    alt=[(f[0]+side,f[1],f[2]) for f in ramp]
    for f,v in zip(ramp,alt):req(g.step(f,v),f"{id}/{variant} two lanes {f} {v}")
    for seq in (ramp,alt):
        for a,b in zip(seq,seq[1:]): req(g.step(a,b),f"{id}/{variant} step {a}->{b}")
    req(g.step(ramp[-1],lower),f"{id}/{variant} lower lip")
    S=g.dist(spawn);P=g.dist(peer);L=g.dist(lower)
    req(quick in S and lower in S and lower in P,"stage disconnected")
    req(all(f in S for f in poses["rim"]+poses["exit"]),"rim/exit disconnected")
    req(all(f in L for f in poses["working_face"]),"face disconnected")
    # Every carved static floor at lower level in the intended corridor.
    lo=lower[1];xrange=range(-11,-8) if id==2 else range(7,12)
    useful=[]
    for x in xrange:
        for z in range(-11,11):
            f=(x,lo,z)
            if g.safe(f):useful.append(f)
    req(all(f in L for f in useful),f"{id}/{variant} isolated lower pocket {[f for f in useful if f not in L]}")
    # Full-body approach and static backing independent of ore; each return
    # counts climb and mouth; exactly two accessible hatch mouths.
    H=[];returns=[];details=[];allowed=set()
    for x,z,base_y,top_y,face in hatches:
        dx,dz=FACES[face];base=(x,2*base_y,z);top=(x,2*top_y,z);approach=(x+dx,2*top_y,z+dz)
        req(g.safe(base) and g.clear(top) and g.safe(approach),"bad hatch foot")
        for y in range(base_y,top_y):req(g.ladder(x,y,z,face),f"hatch backing {x,y,z,face}")
        req(base in L and approach in S,"hatch inaccessible")
        U=g.dist(approach);up=min((U.get(e,999) for e in poses["exit"]))
        climb=top_y-base_y+1;low=L[base];cost=climb+up
        H.append((g.dist(base),cost));returns.append(low+cost);details.append((low,climb,up))
        allowed.add((approach,(x,z)))
    for f in useful+poses["working_face"]:
        req(min(d.get(f,999)+c for d,c in H)<=45,f"{id}/{variant} face return {f}")
    worst=max(min(d.get(f,999)+c for d,c in H) for f in useful+poses["working_face"])
    # Distinct adjacent work body lanes in main gallery and passing bays.
    # At least two adjacent clear working nodes in each independent bay.
    bays=((-7,-5),(-2,1),(5,7)) if id==2 else ((-9,-8),(-2,1),(5,7))
    passing=[]
    for z0,z1 in bays:
        count=0
        for f in useful:
            if z0<=f[2]<=z1 and any(v in useful and v[2]==f[2] and v[1]==f[1] for v in g.adjacent(f)):
                count+=1
        req(count>=4,f"{id}/{variant} no two-wide bay {z0,z1}")
        passing.append(count)
    for z in (-8,8):
        req(g.safe((0,106,z)) and g.clear((0,130,z)),"old ladder base/top")
        for y in range(53,65):req(g.ladder(0,y,z,"south" if z<0 else "north"),"old ladder backing")
    drops=set()
    # Only marked hatch approaches can expose a deep chute OUTSIDE the intentional pit.
    for a in S:
        if a[1]<129:continue
        for dx,dz in D:
            x,z=a[0]+dx,a[2]+dz
            if max(abs(x),abs(z))<=8:continue
            f=(x,a[1],z)
            if not g.clear(f) or any(g.safe((x,a[1]+d,z)) for d in (-1,0,1)):continue
            # Lower support >3b below or no safe support.
            delta=next((a[1]-h for h in range(a[1]-2,103,-1) if g.safe((x,h,z))),99)
            if delta<=6:continue
            pair=(a,(x,z));drops.add(pair)
            req(pair in allowed,f"{id}/{variant} unmarked deep drop {pair} {delta/2:g}")
    req(drops==allowed,f"{id}/{variant} hatch approach count {drops} expected={allowed}")
    M={"quick":S[quick],"lower":S[lower],"peer":P[lower],"returns":returns,"worst_useful":worst,
       "hatch_details_low_climb_upper":details,"useful_nodes":len(useful),"passing_nodes":passing,"deep_approaches":len(drops)}
    print(f"ROUTE {id} {variant} {json.dumps(M)}",flush=True)
    req(M["quick"]<=12 and M["lower"]<=32 and M["peer"]<=45 and max(returns+[worst])<=45,"hard route gate")
    req(M["lower"]<=29,"RH entry margin target")
    req(worst<=40 and max(returns)<=40,"RH return margin target")
    return M

def main():
    out=Path(sys.argv[1]);result={}
    for id in (2,3):
        stem=f"mine-{id}";static=loadmap(out/(stem+"-static.tsv"));ore=loadmap(out/(stem+"-ore.tsv"))
        poses=loadposes(out/(stem+"-poses.tsv"));hatches=loadhatches(out/(stem+"-hatches.tsv"))
        req(len(ore)==3444 and not set(ore)&set(static),"ore disjoint")
        nonair={k for k,v in static.items() if v!="minecraft:air"}
        # Every solid is part of one six-neighbour foundation component.
        root=next(iter(nonair));seen={root};q=collections.deque((root,))
        while q:
            x,y,z=q.popleft()
            for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                n=(x+dx,y+dy,z+dz)
                if n in nonair and n not in seen:seen.add(n);q.append(n)
        req(seen==nonair,f"{id} floating static cells "+str(sorted(nonair-seen)[:10]))
        hist=collections.defaultdict(lambda:[0,0,0])
        for x,y,z in static:
            k=(x//16,z//16);hist[k][0]+=1;hist[k][1]+=int((x,y,z) in nonair)
        for x,y,z in ore:hist[(x//16,z//16)][2]+=1
        req(len(hist)==16,"16 reserved sectors")
        result[str(id)]={"static_cells":len(static),"static_nonair":len(nonair),"ore":len(ore),"theoretical_nonair_placement_cap":len(nonair)+len(ore),"sectors":{f"{x},{z}":v for (x,z),v in sorted(hist.items())},"routes":{}}
        for mode in ("full","partial","empty"):
            result[str(id)]["routes"][mode]=prove(id,static,ore,poses,hatches,mode)
    (out/"geometry-proof.json").write_text(json.dumps({"checks":checks,"scope":"pure conservative AABB; NOT NeoForge or gameplay","results":result},indent=2)+"\n")
    print("MG_SYNTHETIC_AABB_PASS",checks)
if __name__=="__main__":main()
