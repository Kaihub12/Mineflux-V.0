#!/usr/bin/env python3
"""Static parity test of the renderer's geometry envelope, support, rays and budget.
No graphics API or Minecraft runtime is emulated.
"""
import math,json,pathlib,sys
A=pathlib.Path(sys.argv[1])
V=pathlib.Path(sys.argv[2])
def read(n):return json.loads((A/(n+'.json')).read_text())
def add(a,b):return tuple(x+y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def scale(a,s):return tuple(x*s for x in a)
def cross(a,b):return(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def unit(a):return scale(a,1/math.sqrt(sum(x*x for x in a)))
def lerp(a,b,t):return add(a,scale(sub(b,a),t))
def rx(p,angle):
 x,y,z=p;c=math.cos(angle);s=math.sin(angle);return x,y*c-z*s,y*s+z*c
def rotate(p,r):
 a,b,c=[math.radians(x) for x in r];x,y,z=rx(p,a)
 x,z=x*math.cos(b)+z*math.sin(b),-x*math.sin(b)+z*math.cos(b)
 return x*math.cos(c)-y*math.sin(c),x*math.sin(c)+y*math.cos(c),z
def world(p):return .5-p[0],68+p[1],.5-p[2]
lo=(-3,68,-1.4);hi=(2.6,75.5,2.9)
def inside(p):
 return all(l-1e-5<=x<=h+1e-5 for l,x,h in zip(lo,world(p),hi))
def assert_inside(points,which):
 for p in points:
  assert inside(p),(which,p,world(p))
def tilt(p,pivot,angle):return add(rx(sub(p,pivot),angle),pivot)
D=read('titan');S=read('stage');J={j['name']:j for j in D['joints']}
pivot=add(J['l_forearm']['pivot'],(0,.075,0))
angles=[math.radians(-i*.5) for i in range(45)]
def moves(j):
 while j is not None:
  if j=='l_forearm':return True
  j=J[j]['parent']
 return False
character=[]
for doc,offset in [(D,.075),(S,0)]:
 for box in doc['cuboids']:
  center=add(box['center'],(0,offset,0));size=scale(box['size'],.5)
  corners=[add(rotate(tuple(m*s for m,s in zip((dx,dy,dz),size)),box.get('rotation',[0,0,0])),center)
           for dx in [-1,1] for dy in [-1,1] for dz in [-1,1]]
  assert_inside(corners,box['name'])
  if moves(box.get('joint')):
   for angle in angles:
    assert_inside([tilt(p,pivot,angle) for p in corners],box['name'])
  character.extend(corners)
def rod(a,b,r):
 axis=unit(sub(b,a));guide=(1,0,0) if abs(axis[1])>.95 else (0,1,0)
 u=scale(unit(cross(axis,guide)),r);v=scale(unit(cross(axis,unit(u))),r)
 return [add(p,add(scale(u,s),scale(v,t))) for p in [a,b] for s in [-1,1] for t in [-1,1]]
def curve(a,b,t):return add(lerp(a,b,t),(2.08*t*(1-t),1.6*t*(1-t),-1.68*t*(1-t)))
from_anchor=add(D['anchors']['reality'],(0,.075,0))
count=len(D['cuboids'])+len(S['cuboids'])
print('character + stage',count,'cuboids')
for low,n in [(False,'gauntlet'),(True,'gauntlet_min')]:
 h=read(n);to=h['anchors']['wristFace']
 for dash in h['segments']:
  radius=max(dash['radius'],.029 if low else .017) if dash['role'] in ['shell','rim'] else dash['radius']
  assert_inside(rod(dash['a'],dash['b'],radius),n+' segment')
 assert {s['bit'] for s in h['stones']}=={1,2,4,8,16,32}
 for stone in h['stones']:
  r=stone['radius']*.85
  assert_inside([add(stone['center'],scale(p,r)) for p in [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]],n+' core')
 for angle in angles:
  frm=tilt(from_anchor,pivot,angle)
  num=4 if low else 7
  for i in range(num):
   assert_inside(rod(curve(frm,to,i/num),curve(frm,to,(i+.68)/num),.014 if low else .010),n+' moving connecting stroke')
 total=count*6+len(h['segments'])*6+6*8+(4 if low else 7)*6
 print(n,'max quads',total,'vertices',total*4,'POSITION_COLOR byte budget',total*4*16)
 assert total*4*16<384*1024
 # Fresh sightlines: physical gem, projected 6 stones, wrist, head and tallest tip.
 targets=[world(from_anchor),world((0,3.392+.075,-.383)),world(to)]+[world(s['center']) for s in h['stones']]
 targets.append(world(max([p for d in h['segments'] for p in [d['a'],d['b']]],key=lambda x:x[1])))
 v={(int(x),64+int(y),int(z)):b for x,y,z,b in (i.split('\t') for i in (V/'voxels.tsv').read_text().splitlines())}
 blocked=[]
 for z in range(3,15):
  eye=(.5,66.62,z+.5)
  for p in targets:
   step=math.ceil(math.dist(eye,p)*128)
   places={tuple(math.floor(x) for x in lerp(eye,p,i/step)) for i in range(step+1)}
   if places.intersection(v):blocked.append((z,p,sorted(places.intersection(v))))
 print(n,'clear rays',120-len(blocked),'/120','blocked',len(blocked))
 print('blocked paths',blocked[:5])
 assert not blocked
print('PASS: final geometry, animated swing/connector, six cores in both LODs, actual manifest sightlines and fixed quad budget.')
