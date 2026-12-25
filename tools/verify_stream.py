#!/usr/bin/env python3
"""Conservative sphere-vs-oriented-cuboid probe for the seven/four dashed source rods.
Radius padding is larger than the actual beam cross section. A short cap may contact
only the emitting Reality gem at the exact mounting position. Requires NumPy for vectorized probe."""
import sys,json,pathlib,numpy as np,itertools
A=pathlib.Path(sys.argv[1])
D=json.loads((A/'titan.json').read_text())
J={j['name']:j for j in D['joints']}
offset=np.array([0,.075,0])
pivot=np.array(J['l_forearm']['pivot'])+offset
anchor=np.array(D['anchors']['reality'])+offset
wrist=np.array(json.loads((A/'gauntlet.json').read_text())['anchors']['wristFace'])
def moves(j):
 while j:
  if j=='l_forearm':return True
  j=J[j]['parent']
 return False
def rx(a):
 c,s=np.cos(a),np.sin(a)
 return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def ry(a):
 c,s=np.cos(a),np.sin(a)
 return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def rz(a):
 c,s=np.cos(a),np.sin(a)
 return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def rotation(r):
 a,b,c=np.deg2rad(r)
 return rz(c)@ry(b)@rx(a)
C=np.array([np.array(c['center'])+offset for c in D['cuboids']])
R=np.array([rotation(c.get('rotation',[0,0,0])) for c in D['cuboids']])
S=np.array([c['size'] for c in D['cuboids']])*.5
F=np.array([moves(c['joint']) for c in D['cuboids']])
emitter=np.array([c['name'].startswith('gauntlet_reality') for c in D['cuboids']])
def count(bow):
 hits=0; first=None
 for n,r in [(7,.010),(4,.014)]:
  t=np.concatenate([np.linspace(i/n,(i+.68)/n,65) for i in range(n)])
  for angle in np.deg2rad(np.arange(0,-22.01,-1)):
   start=rx(angle)@(anchor-pivot)+pivot
   pts=start[None,:]+(wrist-start)[None,:]*t[:,None]+np.array(bow)[None,:]*(4*t*(1-t))[:,None]
   # Actual rods are straight chords; do not test only the imaginary parabolic centerline.
   for i in range(n):
    at=i*65; pts[at:at+65]=np.linspace(pts[at].copy(),pts[at+64].copy(),65)
   rest=np.repeat(pts[:,None,:],len(C),axis=1)
   rest[:,F,:]=(rest[:,F,:]-pivot)@rx(angle)+pivot
   local=np.einsum('tni,nij->tnj',rest-C[None,:,:],R)
   intersects=np.all(np.abs(local)<=S[None,:,:]+r*np.sqrt(2),axis=2)
   intersects[np.ix_(t<.05,emitter)]=False
   if intersects.any() and first is None:
    a,b=np.argwhere(intersects)[0]
    first=(n,float(np.rad2deg(angle)),float(t[a]),D['cuboids'][b]['name'])
   hits+=np.sum(intersects)
 return hits,first
if len(sys.argv)>=5:
 b=[float(x) for x in sys.argv[2:5]]
 hits,first=count(b);print('source curve',b,'intersections',hits,first);assert hits==0
else:
 for y,z in itertools.product([.30,.40,.50,.60,.70],[.35,.40,.45,.55]):
  result=count((.075,y,-z));print(y,z,result,flush=True)
  if result[0]==0:break
