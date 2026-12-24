#!/usr/bin/env python3
"""Offline geometry regression for the V3 model, screen and source rods.
Requires NumPy for the conservative chord collision test.
Usage: python tools/verify_video_panel.py assets_path official_sanctuary_path
No Minecraft client or rendering performance claim.
"""
import math,json,pathlib,sys,numpy as np
A=pathlib.Path(sys.argv[1]);V=pathlib.Path(sys.argv[2])
D=json.loads((A/'titan.json').read_text())
J={j['name']:j for j in D['joints']}
offset=np.array([0,.075,0])
anchor=np.array(D['anchors']['reality'])+offset
target=np.array([1.42647,4.23,-.25386])
width=2.75;height=width*416/480
lo=np.array([-3,68,-1.4]);hi=np.array([2.6,75.5,2.9])
def local_world(p):return np.array([.5,68,.5])+p*np.array([-1,1,-1])
def rx(a):
 c,s=np.cos(a),np.sin(a);return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def ry(a):
 c,s=np.cos(a),np.sin(a);return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def rz(a):
 c,s=np.cos(a),np.sin(a);return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def rotation(r):
 a,b,c=np.deg2rad(r);return rz(c)@ry(b)@rx(a)
C=np.array([np.array(c['center'])+offset for c in D['cuboids']])
R=np.array([rotation(c.get('rotation',[0,0,0])) for c in D['cuboids']])
S=np.array([c['size'] for c in D['cuboids']])*.5
# Every V3 cuboid corner stays below screen, including rotation.
corners=np.array([C[i]+R[i]@(np.array([sx,sy,sz])*s) for i,s in enumerate(S) for sx in [-1,1] for sy in [-1,1] for sz in [-1,1]])
assert max(corners[:,1])<target[1]-.025
# Plane's actual world box including rasterization margin.
center=local_world(target)
pl= center-np.array([width*.5+.025,.025,.025])
ph= center+np.array([width*.5+.025,height+.025,.025])
assert np.all(pl>=lo) and np.all(ph<=hi),(pl,ph)
voxels={(int(x),64+int(y),int(z)):b for x,y,z,b in (row.split('\t') for row in (V/'voxels.tsv').read_text().splitlines())}
panel_cells={(x,y,z) for x in range(math.floor(pl[0]),math.ceil(ph[0])) for y in range(math.floor(pl[1]),math.ceil(ph[1])) for z in range(math.floor(pl[2]),math.ceil(ph[2]))}
assert not panel_cells.intersection(voxels)
# 5x5 surface samples from each reachable southern viewing position; the screen
# is above all of the V3 head/helmet, so these rays are also checked against
# the model geometry. Ground-view perspective can hide bottom of display behind
# the statue; measure and report that separately instead of inventing GUI quality.
points=[center+np.array([x*width,y*height,0]) for x in np.linspace(-.5,.5,5) for y in np.linspace(0,1,5)]
occlusion=[]; rays=0;terrain_hits=[]
for z in range(4,15):
 eye=np.array([.5,66.62,z+.5])
 eye_local=(eye-np.array([.5,68,.5]))*np.array([-1,1,-1])
 camera_local_points=[(p-np.array([.5,68,.5]))*np.array([-1,1,-1]) for p in points]
 for p,dest in zip(points,camera_local_points):
  n=math.ceil(np.linalg.norm(p-eye)*128)
  ray=np.linspace(eye,p,n)
  if set(map(tuple,np.floor(ray).astype(int))).intersection(voxels):
   terrain_hits.append((z,tuple(p)))
  # Approximate own-statue occluders using exact oriented boxes + dense samples.
  pts=np.linspace(eye_local,dest,n)
  local=np.einsum('tni,nij->tnj',pts[:,None,:]-C[None,:,:],R)
  if np.any(np.all(np.abs(local)<=S[None,:,:],axis=2)):occlusion.append((z,tuple(p)))
  rays+=1
assert not terrain_hits,terrain_hits[:4]
assert not occlusion,occlusion[:4]
# The display connector is drawn only in held pose. Verify its actual straight chords
# against V3 physical boxes, except the tiny allowed contact on source stone.
bow=np.array([.52,.40,-.42]);t=np.concatenate([np.linspace(i/4,(i+.68)/4,65) for i in range(4)])
curve=anchor[None,:]+(target-anchor)[None,:]*t[:,None]+bow[None,:]*(4*t*(1-t))[:,None]
for i in range(4):
 at=i*65;curve[at:at+65]=np.linspace(curve[at].copy(),curve[at+64].copy(),65)
assert np.all(local_world(curve)-.014*math.sqrt(2)>=lo) and np.all(local_world(curve)+.014*math.sqrt(2)<=hi)
local=np.einsum('tni,nij->tnj',curve[:,None,:]-C[None,:,:],R)
hits=np.all(np.abs(local)<=S[None,:,:]+.014*math.sqrt(2),axis=2)
emitter=np.array([c['name'].startswith('gauntlet_reality') for c in D['cuboids']])
hits[np.ix_(t<.05,emitter)]=False
assert not np.any(hits),np.argwhere(hits)[:5]
print('PASS V3 screen inside old site with 0.025 margin:',pl,'..',ph,'; empty touched voxels:',len(panel_cells))
print('Terrain rays clear:',rays,'/',rays,'; projection blocked by mannequin samples',len(occlusion),'; per viewer distance:', {z:sum(row[0]==z for row in occlusion) for z in range(4,15)})
print('PASS: four actual connecting bars, held pose, no mannequin intersection.')
