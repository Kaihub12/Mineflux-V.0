#!/usr/bin/env python3
"""Read shipped JSON independently of generator; reject fake/unattached meshes and excessive budgets."""
from pathlib import Path
from collections import deque
import os,json,zipfile,hashlib
BASE=Path(__file__).resolve().parents[1]
P=BASE/'src/main/resources/assets/mineflux/models/sanctuary'
CASES=('plug','seam','span','relay','barrier','floor','lost','choir','strain','ruin','aperture','dark')
expected={f'{c}_{p}.json' for c in CASES for p in range(4)}
assert {f.name for f in P.glob('*.json')}==expected
official=None
if os.getenv('MINEFLUX_LAB_CLIENT'):
 official=zipfile.ZipFile(os.environ['MINEFLUX_LAB_CLIENT']);official=set(official.namelist())
total=0;max_faces=0;occupancies={};refs=set()
for f in sorted(P.glob('*.json')):
 d=json.loads(f.read_text());assert set(d)=={'ambientocclusion','gui_light','textures','elements'}
 assert 1<=len(d['elements'])<=24;occupied=set();boxes=d['elements']
 assert len(d['textures'])<=24
 for material in d['textures'].values():
  assert material.startswith('minecraft:block/') and 'copper' not in material;refs.add(material)
  assert official is None or 'assets/minecraft/textures/'+material.split(':')[-1]+'.png' in official,material
 for e in boxes:
  assert set(e)=={'from','to','faces'}
  a,b=e['from'],e['to'];assert len(a)==len(b)==3 and all(type(n)==int for n in a+b)
  assert all(0<=v<u<=16 for v,u in zip(a,b))
  assert set(e['faces'])=={'north','south','east','west','up','down'}
  for face in e['faces'].values():assert set(face)=={'texture'} and face['texture'].startswith('#') and face['texture'][1:] in d['textures']
  for x in range(a[0],b[0]):
   for y in range(a[1],b[1]):
    for z in range(a[2],b[2]):
     assert (x,y,z) not in occupied,(f.name,x,y,z);occupied.add((x,y,z))
 base={v for v in occupied if v[1]==0};assert len(base)==256,(f.name,'support base')
 q=deque(base);seen=set(base)
 while q:
  x,y,z=q.popleft()
  for p in [(x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)]:
   if p in occupied and p not in seen:seen.add(p);q.append(p)
 assert seen==occupied,(f.name,'floating geometry')
 occupancies[f.stem]=occupied;total+=len(boxes);max_faces=max(max_faces,len(boxes)*6)
for c in CASES:assert occupancies[c+'_0']!=occupancies[c+'_2'],c
assert total==492 and max_faces<=78
print(f'48 JSONs; {total} cubes; max {max_faces} quads; {len(refs)} texture IDs; registry via official JAR={official is not None}')
