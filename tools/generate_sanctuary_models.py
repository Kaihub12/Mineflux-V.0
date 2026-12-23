#!/usr/bin/env python3
"""Opaque native baked maquettes. Every geometry unit is 1/16 block."""
from pathlib import Path
from collections import deque
import hashlib,json
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'src/main/resources/assets/mineflux/models/sanctuary'
SCENARIOS=('plug','seam','span','relay','barrier','floor','lost','choir','strain','ruin','aperture','dark')
TEXTURE={'stone':'polished_deepslate','rim':'deepslate_tiles','pale':'polished_andesite','gold':'yellow_terracotta',
 'power':'amethyst_block','space':'blue_ice','reality':'red_nether_bricks','soul':'orange_terracotta',
 'time':'dark_prismarine','mind':'chiseled_quartz_block','wood':'dark_oak_planks','rust':'cracked_stone_bricks',
 'lamp':'ochre_froglight_side','sea':'sea_lantern','moss':'moss_block','dark':'polished_blackstone','bone':'calcite'}
PALETTE={'stone':'#4c5058','rim':'#30313a','pale':'#a9aaa9','gold':'#bb934b',
 'power':'#a17cc9','space':'#7fa7dd','reality':'#a9483c','soul':'#db8035','time':'#3d927e',
 'mind':'#e1d6b3','wood':'#745535','rust':'#858078','lamp':'#e3c27f','sea':'#c1e9e2','moss':'#617c46',
 'dark':'#34343e','bone':'#dfd8ca'}
PHASES=('challenge','progress','success','failed')
class Model:
 def __init__(self):self.b=[]
 def box(self,x,y,z,X,Y,Z,mat):
  assert 0<=x<X<=16 and 0<=y<Y<=16 and 0<=z<Z<=16 and mat in TEXTURE
  self.b.append((x,y,z,X,Y,Z,mat))
 def base(self,gem):
  self.box(0,0,0,16,1,16,'rim');self.box(1,1,1,15,2,15,'stone');self.box(2,2,1,14,3,2,gem)
 def bank(self,x,X,mat='pale'):self.box(x,2,4,X,4,12,mat)
 def token(self,x,y,z,mat='gold'):self.box(x,y,z,x+2,y+2,z+2,mat)
 def path(self,x,X,z=7,mat='pale'):self.box(x,2,z,X,3,z+2,mat)
 def scene(self,key,p):
  good=p in (1,2);done=p==2;fail=p==3
  if key=='plug':
   self.base('power')
   for x in (2,12):self.box(x,2,7,x+2,12,10,'stone')
   self.box(2,12,7,14,14,10,'stone')
   if good:
    self.box(4,2,7,6,9,10,'power');self.box(10,2,7,12,8,10,'power')
    self.box(6,2,5,8,4,7,'rust');self.box(9,2,10,11,4,12,'power')
   else:
    self.box(4,2,7,12,10,11,'rust');self.box(6,4,6,10,8,7,'power')
    if fail:self.box(4,2,4,6,4,6,'dark')
   self.token(7,2,12 if done else 3)
  elif key=='seam':
   self.base('power')
   for x in (2,7,12):
    self.box(x,2,7,x+2,10,10,'stone')
    if not good and (not fail or x!=7):self.box(x,5,6,x+2,8,7,'power')
    else:self.box(x,2,5,x+2,3,7,'power')
   self.box(2,10,7,14,12,10,'rim');self.token(7,2,12 if done else 3)
  elif key=='span':
   self.base('space');self.bank(1,5);self.bank(11,15)
   for x in (2,12):
    self.box(x,4,4,x+2,9,6,'stone');self.box(x,9,4,x+2,11,6,'space')
   if good and not done:
    for x in (4,11):self.box(x,4,8,x+1,9,10,'bone')
   elif fail:self.box(4,4,8,5,5,10,'rust')
   self.token(12 if done else 2,4,8)
  elif key=='relay':
   self.base('space');self.bank(1,6);self.bank(10,15)
   if good:
    self.box(6,3,6,10,4,10,'space');self.box(6,2,6,7,3,10,'bone');self.box(9,2,6,10,3,10,'bone')
   elif fail:self.box(6,2,6,7,4,10,'rust')
   for z in (4,7,10):self.token(12 if done else 3,4,z,'wood')
  elif key=='barrier':
   self.base('reality');self.box(2,2,7,4,13,9,'reality');self.box(12,2,7,14,13,9,'reality')
   self.box(4,11,7,12,13,9,'reality')
   if p==1:
    self.box(4,2,7,6,11,9,'reality');self.box(10,2,7,12,11,9,'reality')
   else:self.box(4,2,7,12,11,9,'reality')
   self.token(7,2,11 if done else 4)
   if fail:self.box(6,2,6,7,4,7,'rust')
  elif key=='floor':
   self.base('reality');self.bank(1,5,'bone');self.bank(11,15,'bone')
   if good:
    self.box(5,3,5,11,4,11,'reality')
    for x in (5,10):self.box(x,2,5,x+1,3,11,'stone')
   else:
    for x,z,h in [(5,5,3),(6,8,4),(9,6,3),(10,9,4)]:self.box(x,2,z,x+1,h,z+2,'rust')
    if fail:self.box(7,2,7,9,3,9,'reality')
   self.token(12 if done else 2,4,8)
  elif key=='lost':
   self.base('soul');self.box(2,2,6,5,10,10,'dark');self.box(5,2,6,6,6,10,'stone')
   self.box(11,2,9,14,5,12,'wood');self.box(10,2,10,11,3,11,'soul')
   if p==0 or fail:self.token(3,10,7,'soul')
   elif p==1:
    self.path(6,11,8,'soul');self.token(7,3,8,'soul')
   else:self.token(11,5,10,'lamp')
   if fail:self.box(6,2,8,7,4,10,'rust')
  elif key=='choir':
   self.base('soul')
   for z in (4,7,10):
    self.box(11,2,z,14,4,z+2,'wood')
    if good:
     self.path(2,11,z,'soul');self.token(11 if done else 5,4 if done else 3,z,'lamp' if done else 'soul')
    else:self.token(2+(z%3),2,z,'soul')
   if fail:self.box(7,2,7,9,4,9,'rust')
  elif key in ('strain','ruin'):
   self.base('time');self.bank(1,5,'stone');self.bank(11,15,'stone')
   fallen=(key=='ruin' and not good) or fail
   if not fallen:
    self.box(5,3,5,11,4,11,'wood' if good else 'rust')
    self.box(5,2,5,6,3,11,'stone');self.box(10,2,5,11,3,11,'stone')
    if p==1 and key=='strain':self.box(7,2,5,9,3,11,'time')
    if p==1 and key=='ruin':
     self.box(6,4,5,7,5,6,'time');self.box(9,4,10,10,5,11,'time')
   else:
    self.box(5,2,5,8,3,8,'rust');self.box(8,2,8,11,3,11,'wood')
   x=11 if done else (7 if fail and key=='strain' else 2);y=3 if x==7 else 4
   self.box(x,y,6,x+3,y+1,10,'dark');self.box(x,y+1,6,x+3,y+3,10,'wood')
   self.box(x+1,y+3,7,x+2,y+5,9,'power' if key=='strain' else 'pale')
  elif key=='aperture':
   self.base('mind')
   for x in (2,12):self.box(x,2,8,x+2,13,10,'stone')
   self.box(2,13,8,14,15,10,'mind')
   if not good:
    self.box(4,2,8,12,13,10,'mind')
    if fail:
     for x in (4,7,10):self.box(x,11,6,x+1,13,8,'gold')
   else:
    self.box(4,2,8,6,8,10,'mind');self.box(10,2,8,12,8,10,'mind')
    self.box(6,11,8,10,13,10,'mind');self.box(7,11,6,9,13,8,'lamp')
   self.token(7,2,11 if done else 4)
  elif key=='dark':
   self.base('mind');self.box(2,2,4,14,3,12,'dark')
   for x,z,h in [(3,5,5),(7,10,6),(11,5,7)]:
    self.box(x,3,z,x+2,h,z+2,'stone')
    self.box(x,h,z,x+2,h+(2 if good or (fail and x==7) else 1),z+2,'lamp' if good or (fail and x==7) else 'dark')
   if good:self.box(3,3,7,13,4,8,'gold')
   self.token(12 if done else 2,3,9)
  else:raise ValueError(key)
  return self
def occupied(model):
 v={}
 for x,y,z,X,Y,Z,mat in model.b:
  for a in range(x,X):
   for b in range(y,Y):
    for c in range(z,Z):
     assert (a,b,c) not in v,('overlap',a,b,c,v.get((a,b,c)),mat)
     v[a,b,c]=mat
 seen={p for p in v if p[1]==0};q=deque(seen)
 while q:
  x,y,z=q.popleft()
  for p in [(x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)]:
   if p in v and p not in seen:seen.add(p);q.append(p)
 assert len(seen)==len(v),('float',sorted(set(v)-seen)[:20]);assert len(model.b)<=24
 return v
def json_model(m):
 faces=('north','south','east','west','up','down')
 return {'ambientocclusion':True,'gui_light':'side','textures':{'particle':'minecraft:block/polished_deepslate',**{b:'minecraft:block/'+TEXTURE[b] for b in sorted({e[-1] for e in m.b})}},
         'elements':[{'from':[x,y,z],'to':[X,Y,Z],'faces':{f:{'texture':'#'+mat} for f in faces}} for x,y,z,X,Y,Z,mat in m.b]}
def main():
 OUT.mkdir(parents=True,exist_ok=True);report={}
 for k in SCENARIOS:
  models=[]
  for p in range(4):
   m=Model().scene(k,p)
   try:v=occupied(m)
   except AssertionError as e:raise AssertionError((k,p,e)) from e
   spec=json_model(m);file=OUT/(k+'_'+str(p)+'.json')
   body=json.dumps(spec,indent=2)+'\n';file.write_text(body)
   models.append((p,m,v));report[k+'_'+str(p)]={'elements':len(m.b),'quads':len(m.b)*6,'voxels':len(v),'sha256':hashlib.sha256(body.encode()).hexdigest()}
  assert set(models[0][2])!=set(models[2][2]),k
 print(json.dumps(report,indent=2))
 (ROOT/'tools/sanctuary-models-report.json').write_text(json.dumps({'models':report,'maxElements':max(v['elements'] for v in report.values()),'maxQuads':max(v['quads'] for v in report.values()),'entities':0,'particles':0},indent=2)+'\n')
if __name__=='__main__':main()
