#!/usr/bin/env python3
"""Only for the exact isolated candidate and fresh historical fixtures. Never run in a player's world."""
from pathlib import Path
import os,sys,subprocess,json,hashlib,shutil,uuid,tempfile,urllib.request,re
assert __debug__ and os.environ.get('PYTHONOPTIMIZE','0')=='0'
HERE=Path(__file__).resolve().parent; pins=json.loads((HERE/'pins.json').read_text())
BASE,STAGE,PRIOR,OUT=[Path(x).resolve(strict=True) for x in sys.argv[1:]]
assert len({BASE,STAGE,PRIOR,OUT})==4 and not any(a.is_relative_to(b) for a in (BASE,STAGE,PRIOR,OUT) for b in (BASE,STAGE,PRIOR,OUT) if a!=b)
assert OUT.is_dir() and not list(OUT.iterdir())
def git(c,*args):return subprocess.check_output(['git','-C',str(c),*args])
sha=lambda b:hashlib.sha256(b).hexdigest()
blob=lambda b:hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()
def pin_checkout(p,rev,scopes):
    assert git(p,'rev-parse','HEAD').decode().strip()==rev
    assert not git(p,'status','--porcelain','--untracked-files=all','--',*scopes)
scopes=['src','gradle','gradlew','build.gradle','settings.gradle','gradle.properties','CHANGELOG.md']
pin_checkout(BASE,pins['candidate'],scopes);pin_checkout(STAGE,pins['stage'],['tools']);pin_checkout(PRIOR,pins['prior'],['tools'])
assert len(pins['paths'])==46 and len({r['path'] for r in pins['paths']})==46
assert set(git(BASE,'diff','--name-only',pins['base'],pins['candidate'],'--',*scopes).decode().splitlines())=={r['path'] for r in pins['paths']}
for r in pins['paths']:
 rel=r['path'];f=BASE/rel;assert rel.startswith('src/main/') and f.is_file() and not f.is_symlink()
 raw=f.read_bytes();assert len(raw)==r['bytes'] and sha(raw)==r['after_sha256'] and blob(raw)==r['after_blob'],rel
 assert git(BASE,'rev-parse',pins['candidate']+':'+rel).decode().strip()==r['after_blob']
 if r['before_blob'] is not None:
    raw=git(BASE,'show',pins['base']+':'+rel);assert blob(raw)==r['before_blob'] and sha(raw)==r['before_sha256'],rel
 else:
    assert subprocess.run(['git','-C',str(BASE),'cat-file','-e',pins['base']+':'+rel],stderr=subprocess.DEVNULL,stdout=subprocess.DEVNULL).returncode!=0
for root,key in ((STAGE,'oracle'),(PRIOR,'prior_file')):
 f=root/pins[key+'_path'];assert f.is_file() and not f.is_symlink() and sha(f.read_bytes())==pins[key+'_sha256'],key
assert sha((HERE/'MaintenanceNativeProbe.java').read_bytes())==pins['probe_sha256']
os.environ.update(PYTHONOPTIMIZE='0',PYTHONDONTWRITEBYTECODE='1',MINEFLUX_MAINT_ORACLE=str(STAGE/pins['oracle_path']),MINEFLUX_REAL_PRIOR=str(PRIOR/pins['prior_file_path']))
print('NEXUS42_REAL_MAINT_46_SOURCE_PINS_OK',flush=True)
subprocess.run([sys.executable,str(HERE/'synthetic_test.py')],check=True,timeout=1800)
assert git(STAGE,'rev-parse','refs/tags/v0.55.0^{commit}').decode().strip()==pins['historical']
h={'Accept':'application/vnd.github+json'}
if os.environ.get('GH_TOKEN'):h['Authorization']='Bearer '+os.environ['GH_TOKEN']
with urllib.request.urlopen(urllib.request.Request('https://api.github.com/repos/Kaihub12/Mineflux-V.0/releases/tags/v0.55.0',headers=h),timeout=60) as response:
 r=json.load(response)
assert r['tag_name']=='v0.55.0' and not r['draft'] and not r['prerelease']
a=[x for x in r['assets'] if x['name']=='mineflux-0.55.0.jar'];assert len(a)==1 and a[0]['state']=='uploaded' and a[0]['size']==10338080 and a[0]['digest']=='sha256:1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010'
(OUT/'release-identity.json').write_text(json.dumps({'tag':r['tag_name'],'asset':a[0]['id'],'size':a[0]['size'],'sha256':a[0]['digest'],'historical':pins['historical']}))
# Generate verified origins using known exact historical fixture, not uploaded player saves.
assert not list(STAGE.glob('build/nexus42-legacy-*/nexus-42-legacy-world'))
with (OUT/'history.log').open('xb') as f:
 subprocess.run(['bash',str(STAGE/'tools/test_nexus42_legacy_upgrade.sh'),str(STAGE)],env=dict(os.environ,MINEFLUX_NEXUS42_BASE_SHA=pins['historical']),stdout=f,stderr=subprocess.STDOUT,check=True,timeout=7200)
origins={}
for layout in ('40','41'):
 w=list(STAGE.glob(f'build/nexus42-legacy-{layout}-*/nexus-42-legacy-world'))
 assert len(w)==1 and (w[0]/'legacy-service-mode').read_text()=='ACTIVE';origins[layout]=w[0]
# Copy the pinned source tree once and add only probe-specific registration + server run.
project=OUT/'project';project.mkdir()
for name in scopes:
 src=BASE/name;dst=project/name
 assert not src.is_symlink() and not any(p.is_symlink() for p in src.rglob('*'))
 if src.is_dir():shutil.copytree(src,dst)
 else:shutil.copy2(src,dst)
 for f in [src] if src.is_file() else [p for p in src.rglob('*') if p.is_file()]:
    assert sha(f.read_bytes())==sha((project/f.relative_to(BASE)).read_bytes())
source=project/'src/main/java/br/com/mineflux/MineFlux.java';anchor=b'        HubEvents.register(NeoForge.EVENT_BUS);'
raw=source.read_bytes();assert raw.count(anchor)==1
source.write_bytes(raw.replace(anchor,anchor+b'\n        br.com.mineflux.hub.MaintenanceNativeProbe.register(NeoForge.EVENT_BUS);',1))
dest=source.parent/'hub/MaintenanceNativeProbe.java';assert not dest.exists();dest.write_bytes((HERE/'MaintenanceNativeProbe.java').read_bytes())
build=project/'build.gradle'
with build.open('ab') as f:f.write(b'\nneoForge.runs.create("nexus42MaintenanceRealSmoke") {\n    server()\n    gameDirectory = project.file(System.getenv("MINEFLUX_REAL_MAINT_WORLD"))\n    programArgument "--nogui"\n    jvmArgument "-Xmx3G"\n}\n')
cmd=[os.environ['GRADLE_BIN']] if os.environ.get('GRADLE_BIN') else ['bash','./gradlew']
cmd+=['--max-workers','2','--no-configuration-cache']
if os.environ.get('MINEFLUX_QA_INIT'):cmd+=['-I',os.environ['MINEFLUX_QA_INIT'],'--offline']
cmd+=['runNexus42MaintenanceRealSmoke']
def run_py(file,*args):subprocess.run([sys.executable,str(file),*map(str,args)],check=True,timeout=1800)
def JVM(side,phase,nonce,d,mode,layout,src):
 world=d/'nexus42-maint-world';env=dict(os.environ,MINEFLUX_REAL_MAINT_WORLD=str(world),MINEFLUX_REAL_MAINT_MODE=mode,MINEFLUX_REAL_MAINT_LAYOUT=layout,MINEFLUX_REAL_MAINT_NONCE=nonce,MINEFLUX_REAL_MAINT_ROLE=side,MINEFLUX_REAL_MAINT_PHASE=phase)
 with (d/f'{phase}.log').open('xb') as f:subprocess.run(cmd,cwd=project,env=env,stdout=f,stderr=subprocess.STDOUT,check=True,timeout=2400)
 assert (world/f'REAL-MAINT-PASS-{phase}').read_text()==f'NEXUS42_REAL_MAINT_PASS {layout} {mode} {side} {phase} {nonce}\n'
 log=(d/f'{phase}.log').read_text(errors='replace')
 assert 'BUILD SUCCESSFUL' in log and 'Stopping server' in log and 'All dimensions are saved' in log,'missing completed native stop/build'
 crash=re.compile(r"exception in server tick loop|encountered an unexpected exception|crash report saved|reportedexception|couldn.t place player in world|failed to save (?:chunk|world)|error while (?:saving|stopping)|\[Server thread/ERROR\]|\[Server thread/FATAL\]",re.IGNORECASE)
 assert not crash.search(log),'native crash/shutdown/save error; marker alone insufficient'
 print('NEXUS42_REAL_MAINT_NATIVE_MARKER_CLEAN',layout,mode,side,phase,nonce,flush=True)
class RecordHold(RuntimeError):pass
def checked_record(side,phase,d,mode,layout,src):
 try:run_py(HERE/'closed_readback.py','record',src,d,layout,mode,side,phase)
 except Exception as ex:raise RecordHold(f'{layout} {mode} {side} {phase}: closed evidence HOLD') from ex
results=[];targets={}
for layout,src in origins.items():
 try:run_py(HERE/'closed_readback.py','anchor',src,OUT,layout)
 except Exception:
    print('REAL_MAINT_ORIGIN_PRESERVATION_HOLD',layout,'before any native probe',flush=True);raise
for layout,src in origins.items():
 for mode in ('admission-before','busy','plan','control','hold'):
    run_py(HERE/'closed_readback.py','check-original',src,OUT,layout)
    status='PASS'; a,b=[Path(tempfile.mkdtemp(prefix=f'nexus42-maint-{side}-{layout}-{mode}-',dir=OUT)) for side in ('probe','passive')]
    na,nb=str(uuid.uuid4()),str(uuid.uuid4())
    for d,n,side in ((a,na,'probe'),(b,nb,'passive')):
        world=d/'nexus42-maint-world'
        run_py(Path(os.environ['MINEFLUX_REAL_PRIOR']),'copy',src,world,layout,d)
        (world/'real-maint.guard').write_text(f'{n}\n{layout}\n{mode}\n{side}\n')
    for phase in ('exercise','reopen'):
      try:
        JVM('probe',phase,na,a,mode,layout,src)
        checked_record('probe',phase,a,mode,layout,src)
        try:run_py(HERE/'closed_readback.py','goal',a,b,layout,mode,phase)
        except Exception as e:raise RecordHold(f'{layout} {mode} {phase}: evidence pairing HOLD') from e
        JVM('passive',phase,nb,b,mode,layout,src)
        checked_record('passive',phase,b,mode,layout,src)
      except RecordHold as e:
        print(f'REAL_MAINT_RECORD_HOLD {e}',flush=True);status='PRESERVATION_HOLD';break
      except (Exception,subprocess.SubprocessError) as e:
        print(f'REAL_MAINT_NATIVE_FAIL {layout} {mode} {phase} {e}',flush=True);status='NATIVE_FAIL';break
      if phase=='exercise' and mode in ('control','hold'):
        target=(a/'nexus42-maint-world'/'REAL-MAINT-WITNESS').read_text().splitlines()[4:]
        if mode=='control':targets[layout]=target
        elif targets.get(layout)!=target:status='TARGET_MISMATCH'
      try:run_py(HERE/'closed_readback.py','compare',src,a,b,layout,mode,phase)
      except Exception as e:print(f'REAL_MAINT_PRESERVATION_HOLD {layout} {mode} {phase} {e}',flush=True);status='PRESERVATION_HOLD'
    run_py(HERE/'closed_readback.py','check-original',src,OUT,layout)
    results.append({'layout':layout,'mode':mode,'status':status,'probe':a.name,'passive':b.name})
    (OUT/'matrix.json').write_text(json.dumps(results,indent=2)+'\n')
    print('REAL_MAINT_OUTCOME',layout,mode,status,flush=True)
assert len(results)==10 and all(r['status']=='PASS' for r in results),results
print('NEXUS42_REAL_MAINT_MATRIX_PASS 40 JVMs, 5 modes x 2 layouts x 2 sides x 2 phases. Scoped QA only. NO ACTIVATION.')
