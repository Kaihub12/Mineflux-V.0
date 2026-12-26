import os,sys,subprocess,json,tempfile,shutil,uuid,hashlib,time,sqlite3
from pathlib import Path
src=Path(sys.argv[1]).resolve(); tested_sha="1639400dc045008f9b418d0e7a8927f162d341825ccbcd52395b9dc78f6066e3"
module=src.read_bytes(); print("REVIEW_SHA",hashlib.sha256(module).hexdigest(),flush=True)
assert hashlib.sha256(module).hexdigest()==tested_sha
worker=r"""
import sys,os,json,pathlib,importlib.util
q=json.loads(sys.stdin.read())
sp=importlib.util.spec_from_file_location('candidate',q['mod'])
m=importlib.util.module_from_spec(sp); sp.loader.exec_module(m)
a=m.Authority(q['root'])
try:
 op=q['op']; w=q['w']
 if op=='init': a.bootstrap(q['root'],w);out='OK'
 elif op=='issue': out=a.issue(w,*a.observe(),q.get('scope',m.SCOPE),q.get('ttl',60),expected_epoch=q.get('epoch',0),request_id=q['rid'],_fault=lambda phase: os._exit(73) if q.get('fail')==phase else None)
 elif op=='status': out=a.status(w)
 elif op=='transition':
  g=q['g']; observed=q.get('input') or a.observe()
  def f(stage):
   if stage==q.get('fail'): os._exit(73)
  out=a.step(g,q['v'],*observed,_fault=f)
 elif op=='crash-issue':
  def fail(p): os._exit(74)
  m.syncdir=fail
  out=a.issue(w,*a.observe(),m.SCOPE,60,expected_epoch=0,request_id=q['rid'])
 elif op=='recover': out=a.recover_issue(w,q['rid'],q.get('epoch',0),*(q.get('input') or a.observe()),q.get('scope',m.SCOPE))
 else: raise AssertionError(op)
 print(json.dumps(out));sys.exit(0)
except Exception as e: print(json.dumps({'held':type(e).__name__,'reason':str(e)}));sys.exit(3)
"""
tmp=tempfile.TemporaryDirectory(dir=sys.argv[2] if len(sys.argv)>2 else None,prefix='sol-only-authority-rh-'); tmpdir=Path(tmp.name); tested=tmpdir/'authority.py';tested.write_bytes(module)
roots=('source','candidate','plan','backup')
env=os.environ.copy();env['PYTHONDONTWRITEBYTECODE']='1'
def start(q):
 q={'rid':str(uuid.uuid4())}|q
 p=subprocess.Popen([sys.executable,'-B','-I','-c',worker],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True,env=env)
 p.stdin.write(json.dumps(q));p.stdin.close();p.stdin=None;return p
def end(p):
 out,err=p.communicate(timeout=10); assert p.returncode in (0,3,73,74),(p.returncode,out,err)
 return p.returncode,(json.loads(out) if out else None)
def step(q,op,code=0,**kw):
 result=end(start(q|{'op':op}|kw)); assert result[0]==code,(op,kw,result); return result[1]
def mk(k):
 p=tmpdir/k;p.mkdir();(p/'.synthetic-authority-fixture-v1').write_text('synthetic only; no Minecraft data\n')
 for n in roots:
  (p/n).mkdir(); (p/n/'visual.json').write_text(json.dumps([n,k]))
 q={'mod':str(tested),'root':str(p),'w':str(uuid.uuid4())}; step(q,'init');return q,p
qa,pa=mk('a'); qb,pb=mk('b')
# independent concurrent ISSUE and cross-instance/identity controls
issued=[end(x) for x in [start(qa|{'op':'issue'}) for _ in range(9)]]
assert sum(c==0 for c,_ in issued)==1
g=next(x for c,x in issued if c==0); state=lambda q:step(q,'status')['state']
assert state(qa)=='ISSUED'
step(qa|{'w':qb['w']},'status',3)
gb=step(qb,'issue');step(qa,'transition',3,v='intent',g=gb)
for k in g:
 val=g[k]
 alt=(val+1 if type(val)==int else val+'x')
 step(qa,'transition',3,v='intent',g=g|{k:alt})
step(qa,'transition',3,v='admit',g=g)
print('PASS contention 9 fresh issue processes, foreign world/authority and each of',len(g),'grant fields')
# kill before and after durable commit across each stage, reject late stale parameter
for verb,before,after in [('intent','ISSUED','INTENT'),('commit','INTENT','COMMITTED'),('ack','COMMITTED','ACK'),('admit','ACK','ADMITTED')]:
 for n in ('source','candidate','plan'):
  p=pa/n/'visual.json'; orig=p.read_bytes();p.write_bytes(orig+b'\n');step(qa,'transition',3,v=verb,g=g,input=[g[k] for k in ('source','candidate','plan')]);p.write_bytes(orig)
 step(qa,'transition',73,v=verb,g=g,fail='before_commit'); assert state(qa)==before
 step(qa,'transition',73,v=verb,g=g,fail='after_sync'); assert state(qa)==after
 step(qa,'transition',3,v=verb,g=g)
print('PASS 8 process exits (4 pre-commit / 4 post-sync), 12 changed digest refusals, 4 duplicate deliveries')
# restore content without replacing external authority
for n in roots[:3]:
 beforebytes=(pa/n/'visual.json').read_bytes()
 (pa/n/'second.tmp').write_bytes(b'new')
 archived=pa/'backup'/n; shutil.copytree(pa/n,archived); (archived/'second.tmp').unlink()
 dest=pa/n;shutil.rmtree(dest);shutil.copytree(archived,dest)
 assert (dest/'visual.json').read_bytes()==beforebytes
assert state(qa)=='ADMITTED';step(qa,'issue',3,epoch=1)
for verb in ('intent','commit','ack','admit','revoke'):step(qa,'transition',3,v=verb,g=g)
print('PASS content restore cannot revive any old phase; no re-issuance after admitted')
# expiry across untouched vs intent, with concurrent expired workers
qc,pc=mk('clock'); gc=step(qc,'issue',ttl=1);time.sleep(1.05);step(qc,'transition',3,v='intent',g=gc);assert state(qc)=='EXPIRED'
step(qc,'issue',3,epoch=0);gc2=step(qc,'issue',epoch=1,ttl=1);step(qc,'transition',v='intent',g=gc2);time.sleep(1.05)
step(qc,'transition',3,v='commit',g=gc2);assert state(qc)=='UNCERTAIN_EXPIRED';step(qc,'issue',3,epoch=2)
print('PASS expiry + irreversible uncertainty after intent')
# journal sidecar deliberate boundary and ordinary crashes, without modifying any production path
qd,pd=mk('d'); rid=str(uuid.uuid4()); step(qd,'issue',73,rid=rid,fail='before_commit'); assert state(qd)=='EMPTY'
step(qd,'recover',3,rid=rid);step(qd,'crash-issue',74,rid=rid); lost=step(qd,'status'); assert lost['state']=='ISSUED'
dbd=pd/'authority'/'journal.sqlite3'; snap=dbd.read_bytes()
recovered=step(qd,'recover',rid=rid);assert recovered['epoch']==1 and recovered['request']==rid
assert step(qd,'recover',rid=rid)==recovered and dbd.read_bytes()==snap
for name,value in [('scope','unrelated'),('epoch',1),('rid',str(uuid.uuid4())),('w',qa['w'])]:
 bad=qd|{'rid':rid,name:value};step(bad,'recover',3)
for i in range(3):
 ds=[recovered[k] for k in ('source','candidate','plan')];ds[i]='1'*64
 step(qd,'recover',3,rid=rid,input=ds)
step(qd,'issue',3,epoch=1,rid=rid);step(qd,'transition',v='revoke',g=recovered)
step(qd,'recover',3,rid=rid);step(qd,'issue',3,epoch=1,rid=rid)
r2=str(uuid.uuid4());step(qd,'issue',73,epoch=1,rid=r2,fail='after_sync')
rgen=step(qd,'recover',rid=r2,epoch=1);assert rgen['epoch']==2 and rgen['nonce']!=recovered['nonce']
step(qd,'transition',v='intent',g=rgen);step(qd,'recover',3,rid=r2,epoch=1)
qf,pf=mk('f'); rf=str(uuid.uuid4());step(qf,'issue',73,ttl=1,rid=rf,fail='after_sync')
time.sleep(1.05); fgen=step(qf,'recover',rid=rf);step(qf,'transition',3,v='intent',g=fgen);assert state(qf)=='EXPIRED'
print('PASS lost issuance (pre-COMMIT, SQL COMMIT but no directory-sync return, post-sync); byte-identical repeat recover; 7 mismatches refused; no old request reuse; recovered expired grant does not act')
qe,pe=mk('e'); ge=step(qe,'issue')
journal=pe/'authority'/'journal.sqlite3'; archived=pe/'backup'/'qa-only-db';shutil.copyfile(journal,archived);s0=state(qe)
for v in ('intent','commit','ack','admit'):step(qe,'transition',v=v,g=ge)
assert state(qe)=='ADMITTED'
shutil.copyfile(archived,journal); assert state(qe)==s0=='ISSUED'
print('SCOPE control: replacing ONLY the journal with its old consistent copy restores ISSUED, witness unchanged; independent trusted anchor required')
journal.write_bytes(b'invalid native layout');step(qe,'status',3);journal.unlink();step(qe,'status',3);assert not journal.exists()
shutil.rmtree(pe/'authority');step(qe,'init',3);assert not (pe/'authority').exists()
print('PASS missing/corrupt DB fail closed and static witness prevents accidental bootstrap')
tmp.cleanup()
