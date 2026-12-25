#!/usr/bin/env python3
"""Independent synthetic closed-reader tests. No Minecraft process, no real save."""
from pathlib import Path
from tempfile import TemporaryDirectory
import struct,gzip,hashlib,uuid,json,os,sys,subprocess
here=Path(__file__).resolve().parent
assert os.environ.get('MINEFLUX_MAINT_ORACLE') and os.environ.get('MINEFLUX_REAL_PRIOR')
runner=here/'closed_readback.py'
prior=Path(os.environ['MINEFLUX_REAL_PRIOR'])
def i(v):return struct.pack('>i',v)
def l(v):return struct.pack('>q',v)
def tag(t,k,b):
 k=k.encode() if isinstance(k,str) else k
 return bytes([t])+struct.pack('>H',len(k))+k+b
def st(v):
 b=v.encode() if isinstance(v,str) else v
 return struct.pack('>H',len(b))+b
def compound(*x):return b''.join(x)+b'\0'
def nbt(*x):return b'\x0a\x00\x00'+compound(*x)
def dat(*x):return gzip.compress(nbt(*x),mtime=0)
def lst(t,values):
 return bytes([t])+i(len(values))+b''.join(values)
def write(p,b):p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b if isinstance(b,bytes) else b.encode())
def chunk_file(b):
 data=gzip.compress(b,mtime=0);payload=i(len(data)+1)+b'\x01'+data
 n=(len(payload)+4095)//4096
 loc=bytearray(8192);loc[:4]=(2*256+n).to_bytes(4,'big')
 return bytes(loc)+payload+bytes(n*4096-len(payload))
def terrain(active=False,extra=False,schedule=False):
 props=compound(tag(8,'active',st('true' if active else 'false')))
 stone=compound(tag(8,'Name',st('minecraft:stone')))
 dev=compound(tag(8,'Name',st('mineflux:test_device')),tag(10,'Properties',props))
 palette=tag(9,'palette',lst(10,[stone,dev]))
 cells=[1]+[0]*255
 if extra:cells[1]=1
 raw=i(len(cells))+b''.join(l(v) for v in cells)
 sec=compound(tag(1,'Y',b'\x04'),tag(10,'block_states',compound(palette,tag(12,'data',raw))))
 xt=[]
 if schedule:xt.append(compound(tag(3,'x',i(0)),tag(3,'y',i(64)),tag(3,'z',i(0))))
 return chunk_file(nbt(tag(3,'xPos',i(0)),tag(3,'zPos',i(0)),tag(4,'LastUpdate',l(100)),tag(9,'sections',lst(10,[sec])),tag(9,'block_ticks',lst(10,xt))))
generation=1;guide=str(uuid.UUID(bytes=hashlib.md5(b'mineflux:hub:1:mineflux_anchor_npc_0').digest(),version=3))
history_nonce=str(uuid.uuid4())
def ents(gen=1,missing=False,foreign=False,extra=False):
 def e(uid,typ,tag_name,g):
    a=[tag(11,'UUID',i(4)+uuid.UUID(uid).bytes),tag(8,'id',st(typ)),tag(9,'Tags',lst(8,[st(tag_name)])),tag(11,'qa_legacy42_opaque',i(4)+uuid.UUID(history_nonce).bytes),tag(3,'HubGeneration',i(g)),tag(3,'Role',i(0))]
    if extra and uid==guide:a.append(tag(3,'unrelated',i(123)))
    return compound(*a)
 arr=[] if missing else [e(guide,'mineflux:hub_npc','mineflux_anchor_npc_0',gen)]
 arr.append(e(str(uuid.uuid5(uuid.NAMESPACE_DNS,'foreign')),'minecraft:item_display','qa_foreign_display',2 if foreign else 1))
 return chunk_file(nbt(tag(11,'Position',i(2)+i(0)+i(0)),tag(9,'Entities',lst(10,arr))))
def raid(t,bad=False):
 return dat(tag(3,'DataVersion',i(3955)),tag(10,'data',compound(tag(3,'Tick',i(t)),tag(3,'NextAvailableID',i(3 if bad else 2)),tag(9,'Raids',lst(0,[])))))
def level(t):return dat(tag(10,'Data',compound(tag(4,'Time',l(t)))))
old='2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29'
R='world/dimensions/mineflux/hub/region/r.0.0.mca'
E='world/dimensions/mineflux/hub/entities/r.0.0.mca'
D='world/dimensions/mineflux/hub/data/raids.dat'
C='world/dimensions/mineflux/nexus_v2/data/raids.dat'
P='world/dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat'
def call(file,*args,success=True):
 r=subprocess.run([sys.executable,str(file),*map(str,args)],capture_output=True,text=True,env=os.environ)
 if success and r.returncode:raise RuntimeError('expected PASS',args,r.stderr[-4000:])
 return r.returncode==0
def make(src,layout):
 write(src/'disposable.guard',f'{old}\n{layout}\n{history_nonce}\n');write(src/'legacy-service-mode','ACTIVE')
 for phase in ('seed','verify','reopen'):write(src/f'PASSED-{phase}',f'NEXUS42_LEGACY_OK layout={layout} phase={phase} old={old} nonce={history_nonce}\n')
 for k,b in [('world/session.lock',b''),('world/level.dat',level(100)),(R,terrain()),(E,ents()),(D,raid(20)),(C,raid(20)),(P,dat(tag(10,'data',compound())))]:
    write(src/k,b)
def test(mode,problem='',phase_bad='exercise',layout='40'):
 with TemporaryDirectory() as d:
    p=Path(d);src=p/f'nexus42-legacy-{layout}'/'nexus-42-legacy-world';make(src,layout)
    out=p/'out';out.mkdir();call(runner,'anchor',src,out,layout)
    targets=(mode in ('hold','control'));coords='0 64 0' if targets else '-';dev='mineflux:test_device' if targets else '-'
    a,b=[out/f'nexus42-maint-{side}' for side in ('probe','passive')];na,nb=str(uuid.uuid4()),str(uuid.uuid4())
    for d,n,side in ((a,na,'probe'),(b,nb,'passive')):
        d.mkdir();w=d/'nexus42-maint-world';call(prior,'copy',src,w,layout,d)
        write(w/'real-maint.guard',f'{n}\n{layout}\n{mode}\n{side}\n')
        write(w/'REAL-MAINT-WITNESS',f'{n}\n{mode}\n{side}\n1\n{guide}\n{coords}\n{dev}\n')
    start=100
    for phase in ('exercise','reopen'):
      ticks=20 if phase=='reopen' else 0 if mode in ('busy','admission-before') else 32 if mode=='hold' else 24
      arm=0 if phase=='reopen' else 6 if mode=='hold' else ticks if mode=='plan' else -1
      end=start+ticks;fail=problem if phase==phase_bad else ''
      for d,n,side in ((a,na,'probe'),(b,nb,'passive')):
        w=d/'nexus42-maint-world';probe=side=='probe'
        write(w/'world/level.dat',level(end))
        write(w/D,raid(20+end-100+(fail=='raid-time' and probe),bad=fail=='raid-schema'))
        write(w/C,raid(20+end-100+(fail=='raid-time' and probe),bad=fail=='raid-schema'))
        write(w/R,terrain(active=mode=='hold' and probe and fail!='wrong-active',extra=fail=='extra-cell' and probe,schedule=fail=='pending-tick' and probe))
        write(w/E,ents(gen=2 if mode=='hold' and probe and fail!='guide-generation' else 1,missing=mode=='control' and probe or fail=='missing-guide' and probe,foreign=fail=='foreign' and probe,extra=fail=='guide-extra' and probe))
        if fail=='protected' and probe:write(w/P,dat(tag(10,'data',compound(tag(3,'x',i(1))))))
        if fail=='new-root' and probe:write(w/'world/dimensions/mineflux/mines_v2/data/raids.dat',raid(20))
        write(w/f'REAL-MAINT-PASS-{phase}',f'NEXUS42_REAL_MAINT_PASS {layout} {mode} {side} {phase} {n}\n')
        write(w/f'REAL-MAINT-CLOCK-{phase}',f'{n}\n{mode}\n{side}\n{phase}\n{layout}\n{ticks}\n{start}\n{end}\n{arm}\n')
        call(runner,'record',src,d,layout,mode,side,phase)
        if probe:
            call(runner,'goal',a,b,layout,mode,phase)
            if fail=='wrong-nonce':write((b/'nexus42-maint-world'/f'REAL-MAINT-GOAL-{phase}'),(b/'nexus42-maint-world'/f'REAL-MAINT-GOAL-{phase}').read_text().replace(na,str(uuid.uuid4())))
      if fail=='late-write':write(a/'nexus42-maint-world'/P,b'after record change')
      result=call(runner,'compare',src,a,b,layout,mode,phase,success=not fail)
      if fail:assert not result,problem;return
      start=end
    call(runner,'check-original',src,out,layout)
for mode in ('plan','hold','control','busy','admission-before'):test(mode)
for err in ('raid-time','raid-schema','extra-cell','pending-tick','guide-generation','guide-extra','foreign','protected','new-root','wrong-nonce','late-write','wrong-active','missing-guide'):test('hold',err)
test('hold','raid-time','reopen',layout='41');test('control','protected','reopen')
print('PASS 5 synthetic paired exercise/reopen modes + 15 independent negative cases; no native server claim')
