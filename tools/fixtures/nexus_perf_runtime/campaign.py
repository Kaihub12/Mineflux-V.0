#!/usr/bin/env python3
"""Offline disposable source -> six isolated real NeoForge JVMs; no source checkout modified."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,platform,re,shutil,signal,stat,struct,subprocess,sys,tarfile,tempfile,time,uuid,zipfile
sys.dont_write_bytecode=True
import strict
HERE=Path(__file__).resolve().parent
BASE='bade9a55c2094cd6e631218a58c297f440b3e143'
PR83='0f2f593e5c99920244ee2a6b547196b684d25924'
ORDER='ABBAAB'
CFG=['-Xms2G','-Xmx2G','-XX:+UseG1GC','-XX:ActiveProcessorCount=2']
def ck(x,m):
 if not x:raise ValueError(m)
def write(p,s):
 with p.open('x') as f:f.write(s)
def payload(o):return json.dumps(o,sort_keys=True,separators=(',',':'))
def digest(b):return hashlib.sha256(b).hexdigest()
def sh(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(p):
 ck(p.is_dir() and not p.is_symlink(),'unsafe tree root');h=hashlib.sha256()
 for f in sorted(p.rglob('*')):
  st=f.lstat();rel=f.relative_to(p).as_posix()
  if stat.S_ISDIR(st.st_mode):row=['d',rel]
  else:
   ck(stat.S_ISREG(st.st_mode) and st.st_nlink==1,'symlink/hardlink/special file: '+rel);row=['f',rel,st.st_size,sh(f)]
  h.update((payload(row)+'\n').encode())
 return h.hexdigest()
def seed(p):
 ck(p==p.resolve() and p.name=='nexus42-stage-world' and re.fullmatch('nexus42-stage-[A-Za-z0-9]+',p.parent.name),'not a disposable staging world')
 hashed=tree(p);nonce=(p/'stage.guard').read_text().strip();uuid.UUID(nonce)
 ck((p/'STAGE-reopen').read_text()==f'NEXUS42_STAGE_OK phase=reopen nonce={nonce}\n','missing matching REOPEN receipt')
 ck((p/'disposable.guard').read_text().splitlines()[:2]==[PR83,'41'] and (p/'REVIEWED_PR83_SEED_ONLY').read_text()==PR83+'\n','invalid source identity')
 ck((p/'eula.txt').read_text().strip()=='eula=true','fixture EULA marker absent')
 props=dict(x.split('=',1) for x in (p/'server.properties').read_text().splitlines() if '=' in x)
 ck(all(props.get(k)==v for k,v in {'server-ip':'127.0.0.1','server-port':'0','online-mode':'false','level-name':'world','generate-structures':'false'}.items()),'unexpected/nonloopback server properties')
 return hashed
def preflight(repo,src):
 # Verify already-saved native FULL terrain, coordinates and data version BEFORE requesting bootstrap pins.
 # An unexpected lower-status native generation step additionally fails in the runtime hook itself.
 sys.path.insert(0,str(repo/'tools/fixtures/nexus42_stage'));import anvil_oracle as a
 for dim in ('hub','nexus_v2'):
  for x in range(-2,3):
   for z in range(-2,3):
    p=src/'world/dimensions/mineflux'/dim/'region'/f'r.{x//32}.{z//32}.mca'
    with p.open('rb') as f:
     f.seek(4*((x&31)+32*(z&31)));loc=int.from_bytes(f.read(4),'big');ofs,sz=loc>>8,loc&255
     ck(ofs>=2 and sz>=1 and (ofs+sz)*4096<=p.stat().st_size,'missing pinned disk chunk')
     f.seek(4096*ofs);n=int.from_bytes(f.read(4),'big');ck(2<=n<=4096*sz-4,'invalid Anvil extent')
     c=f.read(1)[0];raw=f.read(n-1);ck(len(raw)==n-1,'truncated disk chunk')
     tag=a.compound(a.decode(a.inflate(raw,c))[1]);ck(a.field(tag,b'Status',8)[1]==b'minecraft:full' and a.iv(a.field(tag,b'xPos',3))==x and a.iv(a.field(tag,b'zPos',3))==z and a.iv(a.field(tag,b'DataVersion',3))==3955,'need real saved 1.21.1 FULL chunk')
def install(project):
 ck(project.name=='candidate' and project.parent.name.startswith('nexus-perf-') and (project.parent/'overlay.guard').read_text()=='MINEFLUX_NEXUS_PERF_QA\n','unsafe overlay path')
 r=project/'src/main';p=r/'java/br/com/mineflux';dst=p/'perfqa';(dst/'mixin').mkdir(parents=True,exist_ok=False)
 for name in ('Timed','ClockCalibration','Driver','Hooks','ChunkInventory'):shutil.copyfile(HERE/(name+'.java'),(dst/'mixin' if name in ('Hooks','ChunkInventory') else dst)/(name+'.java'))
 m=p/'MineFlux.java';s=m.read_text();anchor='TrialService.register(NeoForge.EVENT_BUS);';ck(s.count(anchor)==1,'entrypoint drift');m.write_text(s.replace(anchor,anchor+''.join('\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.perfqa.Driver::'+f+');' for f in ('start','join','leave','move','chunkIn','chunkOut'))))
 with (r/'resources/META-INF/neoforge.mods.toml').open('a') as f:f.write('\n[[mixins]]\nconfig="mineflux.perfqa.mixins.json"\n')
 write(r/'resources/mineflux.perfqa.mixins.json',payload(dict(required=True,minVersion='0.8',package='br.com.mineflux.perfqa.mixin',compatibilityLevel='JAVA_21',mixins=['ServerClock','Tickets','SimulationTickets','NativeDragonRelease','ChunkInventory$SimulationMap','Residency','Writes','Generation','ChunkInventory','Journal','StagePrep','StagePlan','NativeFlush','NativeExpiry','ChunkInventory$TicketMap','ChunkInventory$TicketKey'],injectors={'defaultRequire':1})))
 with (project/'build.gradle').open('a') as f:f.write('''\nneoForge.runs.create("nexusPerfRuntime") {
    server()
    gameDirectory = project.file(System.getenv("MF_PERF_DIR"))
    programArgument "--nogui"
    systemProperty "mineflux.perf.fixture", "true"
    systemProperty "mineflux.nexus42.staging.qa", "true"
'''+''.join("    jvmArgument '"+p+"'\n" for p in CFG)+'}\n')
def checkwork(phase,receipt,ids):
 ck(len(ids)==96 and all(type(k)is int and k>=0 for k in ids) and len(set(ids))>1,'bad pre-sample block ids')
 n=0 if phase=='idle' else 6000*96;v=0xcbf29ce484222325
 if n:
  for t in range(6000):
   for j in range(96):
    k=(j*37+t)%96;v=((v^((k<<32)|ids[k]))*0x100000001b3)&0xffffffffffffffff
 ck(all(type(receipt.get(k)) is int for k in ('attempts','successes','ticks')),'receipt fields must be integers')
 ck(receipt['attempts']==receipt['successes']==n and receipt['checksum']==format(v,'x') and receipt['ticks']==6000,'independent receipt rejected')
def endcounts(receipt):
 vals=[receipt.get(k) for k in ('warmAbsentEndReleases','absentEndReleases')]
 ck(all(type(v) is int and v==0 for v in vals),'native End call in matched warm/measurement')
 return tuple(vals)
def checksettle(receipt,run,layout,journal):
 ck(set(receipt)=={'schema','runId','guardStartTick','settleEndTick','releaseTicks','quietTicks','residentLayoutSha256','journalSha256'},'invalid settling receipt keys')
 ck(receipt['schema']=='mineflux-end-settle/v1' and receipt['runId']==run and receipt['residentLayoutSha256']==layout and receipt['journalSha256']==journal,'settling identity drift')
 start=receipt['guardStartTick'];end=receipt['settleEndTick']
 ck(type(start) is int and 100<=start<=200 and type(end) is int and end==400,'resident alignment/cutoff mismatch')
 # Validate every actual post-readiness callback index, including the variable prefix.
 # 201..300 and 301..400 are mandatory shared exact sequences.
 for k,wanted in [('releaseTicks',list(range(start+1,301))),('quietTicks',list(range(301,401)))]:
  seq=receipt[k];ck(isinstance(seq,list) and all(type(i) is int for i in seq) and seq==wanted,'missing/extra/out-of-order settle tick: '+k)
 fixed={'nativeReleaseTicks':receipt['releaseTicks'][200-start:],'quietTicks':receipt['quietTicks']}
 ck(fixed['nativeReleaseTicks']==list(range(201,301)),'vacuous/misaligned fixed native window')
 raw=digest(payload(fixed).encode());ck(raw==strict.FIXED_SETTLE_SHA256,'fixed native settling pin mismatch');return raw
def readsettle(path,base,layout):
 raw=sh(path);receipt=strict.strict_json(path,raw)
 fixed=checksettle(receipt,base['runId'],layout,base['postReopenJournalSha256'])
 return raw,fixed,receipt['guardStartTick']
def execute(argv,project,d,env,base):
 log=d/'server.log'
 with log.open('x') as out:
  p=subprocess.Popen(argv+['runNexusPerfRuntime'],cwd=project,env=env,stdout=out,stderr=subprocess.STDOUT,start_new_session=True)
  try:
   sealed={};pid=None;settle=None;end=time.monotonic()+2100
   while time.monotonic()<end and p.poll() is None:
    for ph in ('idle','probe'):
     marker=d/(ph+'.arm')
     if ph in sealed or not marker.is_file():continue
     facts=json.loads(marker.read_text());ck(facts.get('firstAbsoluteTick')==(1600 if ph=='idle' else 8800),'wrong aligned first absolute tick')
     observed=readsettle(d/'settle.done',base,facts['residentLayoutSha256']);ck(settle is None or settle==observed,'settling evidence changed between windows');settle=observed
     ck(type(facts['pid']) is int and facts['pid']>0 and (pid is None or pid==facts['pid']),'server PID drift');pid=facts.pop('pid')
     runtime=facts.pop('runtime');args=runtime['arguments'];ck(all(x.lower() in [v.lower() for v in args] for x in CFG) and runtime['heap']==facts['heapMaxBytes']==2147483648 and runtime['processors']==2,'wrong JVM/heap settings')
     actual_java=Path(f'/proc/{pid}/exe').resolve(strict=True);ck(actual_java==Path(runtime['javaHome'],'bin','java').resolve(strict=True),'different executable vs reported Java home');runtime['javaSha256']=sh(actual_java);runtime['cpuAffinity']=sorted(os.sched_getaffinity(pid));ck(runtime['viewDistance']>=2 and runtime['simulationDistance']>=2,'invalid effective distances')
     # Only normalize the known, unique disposable game directory; any other unexplained difference blocks.
     jvm=digest(payload(runtime).replace(str(d),'<DISPOSABLE_DIR>').encode())
     write(d/(ph+'.runtime.json'),payload(runtime));raw_jvm=sh(d/(ph+'.runtime.json'))
     layout=d/('layout-'+facts['residentLayoutSha256']+'.txt');ck(sh(layout)==facts['residentLayoutSha256'],'layout artifact mismatch')
     cal=d/'calibration.jfr';raw_cal=sh(cal);records=json.loads(subprocess.check_output(['jfr','print','--json','--events','mineflux.QAClockCalibration',str(cal)]))['recording']['events']
     ck(len(records)==96,'missing calibration');errs=[]
     for event in records:
      v=event['values'];lo,hi,span=v['inner'],v['outer'],strict.nanos(v['duration']);ck(0<=lo<=hi,'invalid calibration bounds');errs.append(max(0,lo-span,span-hi))
     ck(max(errs)<=25000 and facts['clockToleranceNs']==max(2000,4*max(errs)),'calibration mismatch')

     ck(set(facts)=={'firstAbsoluteTick','javaThreadId','osThreadId','javaThreadName','heapMaxBytes','seed','planSha256','residentLayoutSha256','clockToleranceNs'},'unknown arm data')
     # Independently tie reported Linux TID/name to the live server JVM.
     task=Path(f'/proc/{pid}/task/{facts["osThreadId"]}/comm');ck(task.read_text().strip()==facts['javaThreadName'][:15] and facts['javaThreadName']=='Server thread','OS/Java thread mismatch')
     expect={**base,**facts,'settleSha256':settle[0],'settleFixedSha256':settle[1],'liveJvm':jvm,'rawJvmSha256':raw_jvm,'calibrationSha256':raw_cal,'windowId':env['MF_PERF_'+ph.upper()],'phase':ph,'lookupsPerTick':96 if ph=='probe' else 0,'notBefore':datetime.datetime.now(datetime.timezone.utc).isoformat()}
     strict.expectations(expect);q=d/(ph+'.expected.json');write(q,payload(expect))
     pin=sh(q);sealed[ph]=pin
     tmp=d/(ph+'.go.tmp');write(tmp,pin+'\n');tmp.rename(d/(ph+'.go'))
    time.sleep(.06)
   ck(p.poll()==0 and len(sealed)==2 and (d/'passed').read_text()==env['MF_PERF_RUN']+'\n','JVM timeout/failure/incomplete; see '+str(log))
  finally:
   if p.poll() is None:
    os.killpg(p.pid,signal.SIGTERM)
    try:p.wait(15)
    except subprocess.TimeoutExpired:os.killpg(p.pid,signal.SIGKILL);p.wait()
  ids=json.loads((d/'state-ids.json').read_text());ret=[]
  for ph,pin in sealed.items():
   rec=json.loads((d/(ph+'.done')).read_text());checkwork(ph,rec,ids)
   expect=json.loads((d/(ph+'.expected.json')).read_text());ck(rec['postLayout']==expect['residentLayoutSha256'],'residency changed')
   ck(expect['firstAbsoluteTick']==(1600 if ph=='idle' else 8800),'wrong aligned absolute tick')
   observed=readsettle(d/'settle.done',base,expect['residentLayoutSha256'])
   ck(observed==settle and (expect['settleSha256'],expect['settleFixedSha256'])==observed[:2],'settle receipt/pin drift')
   raw=d/(ph+'.jfr');rawpin=sh(raw)
   actual=json.loads(subprocess.check_output([sys.executable,str(HERE/'strict.py'),str(raw),'--strict','--expectation',str(d/(ph+'.expected.json')),'--expectation-sha256',pin,'--raw-sha256',rawpin]))
   write(d/(ph+'.summary.json'),payload(actual));ret.append(dict(phase=ph,pid=pid,window=expect['windowId'],run=expect['runId'],arm=expect['arm'],nativeEnd=endcounts(rec),settle=settle[0],settleFixed=settle[1],guardStartTick=settle[2],firstAbsoluteTick=expect['firstAbsoluteTick'],layout=rec['postLayout'],plan=expect['planSha256'],seed=expect['seed'],jvm=expect['liveJvm'],states=sh(d/'state-ids.json'),checksum=rec['checksum'],raw=rawpin,expected=pin))
  return ret
def main():
 a=argparse.ArgumentParser();a.add_argument('--repo',required=True,type=Path);a.add_argument('--source',required=True,type=Path);a.add_argument('--output-parent',required=True,type=Path);a.add_argument('--qa-commit',required=True);arg=a.parse_args()
 repo=arg.repo.resolve(strict=True);src=arg.source.absolute();parent=arg.output_parent.resolve(strict=True)
 ck(not parent.is_relative_to(src) and not src.is_relative_to(parent) and not parent.is_relative_to(repo),'output parent must be outside source and checkout trees')
 qa=strict.digest(arg.qa_commit,strict.HEX40)
 ck(subprocess.check_output(['git','-C',str(repo),'rev-parse',BASE+'^{commit}'],text=True).strip()==BASE,'base missing')
 ck(subprocess.check_output(['git','-C',str(repo),'rev-parse','HEAD'],text=True).strip()==qa,'head differs from CI pin')
 ck(HERE==repo/'tools/fixtures/nexus_perf_runtime','run committed QA fixture from its exact checkout path')
 files=['README.md','ClockCalibration.java','Driver.java','Timed.java','ChunkInventory.java','Hooks.java','strict.py','campaign.py','check_local.py']
 ck(set(files)=={p.name for p in HERE.iterdir()} and all(p.is_file() and not p.is_symlink() for p in HERE.iterdir()),"unexpected/untracked file, symlink or subdirectory in fixture")
 fixture_sha=tree(HERE)
 for name in files:
  b=subprocess.check_output(['git','-C',str(repo),'show',qa+':tools/fixtures/nexus_perf_runtime/'+name])
  ck(b==(HERE/name).read_bytes(),'fixture differs from pinned CI commit: '+name)
 subprocess.run(['git','-C',str(repo),'merge-base','--is-ancestor',BASE,qa],check=True)
 # Validate exact benchmark inputs from a clean, isolated git archive of BASE, never modify the repository.
 root=Path(tempfile.mkdtemp(prefix='nexus-perf-',dir=parent));project=root/'candidate';project.mkdir();write(root/'overlay.guard','MINEFLUX_NEXUS_PERF_QA\n')
 print('QA output:',root,flush=True);bundle=root/'input.tar'
 with bundle.open('xb') as f:subprocess.run(['git','-C',str(repo),'archive',BASE,'src','gradle','gradlew','gradle.properties','build.gradle','settings.gradle','CHANGELOG.md','tools/fixtures/nexus42_stage/anvil_oracle.py'],stdout=f,check=True)
 with tarfile.open(bundle) as f:
  for x in f.getmembers():ck((x.isfile() or x.isdir()) and not x.name.startswith('/') and '..' not in Path(x.name).parts,'unsupported input tree')
  f.extractall(project,filter='data')
 install(project)
 # Keep a POSIX read lock from a separate process (same fcntl family as Java FileChannel).
 # This refuses an open fixture and prevents reopening the source during every clone/run.
 global LOCK
 import atexit
 seed(src)
 LOCK=subprocess.Popen([sys.executable,'-c',"import fcntl,sys;f=open(sys.argv[1],'rb');fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB);print('locked',flush=True);sys.stdin.buffer.read()",str(src/'world/session.lock')],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
 ck(LOCK.stdout.readline()==b'locked\n','snapshot currently active: cannot lock original session.lock')
 def unlock():
  LOCK.stdin.close();LOCK.wait(10)
 atexit.register(unlock)
 origin=seed(src);preflight(project,src);journal=sh(src/'world/data/mineflux_nexus_v2_migration.journal')
 env=os.environ.copy();env.update(MF_PERF_DIR=str(root/'never-used-by-build'))
 argv=[env['GRADLE_BIN']] if env.get('GRADLE_BIN') else ['bash','./gradlew']
 argv+=['--no-daemon','--max-workers','2']
 if env.get('MINEFLUX_QA_INIT'):argv+=['-I',env['MINEFLUX_QA_INIT'],'--offline']
 subprocess.run(argv+['jar'],cwd=project,env=env,check=True)
 jars=[p for p in (project/'build/libs').glob('*.jar') if not p.name.endswith(('-sources.jar','-javadoc.jar'))];ck(len(jars)==1,'ambiguous QA jar')
 with zipfile.ZipFile(jars[0]) as z:ck(all(k in z.namelist() for k in ['br/com/mineflux/perfqa/Driver.class','mineflux.perfqa.mixins.json','br/com/mineflux/perfqa/mixin/ServerClock.class']),'jar lacks fixture')
 campaign=str(uuid.uuid4());results=[];host=[platform.platform(),platform.machine(),platform.node(),Path('/proc/sys/kernel/random/boot_id').read_text().strip(),os.sched_getaffinity(0).__str__()]
 cfg={'args':CFG,'properties':sh(src/'server.properties'),'java':subprocess.run(['java','-version'],capture_output=True,text=True,check=True).stderr}
 reference=env.get('GITHUB_RUN_ID','local')+'/'+env.get('GITHUB_RUN_ATTEMPT','1')+'/'+campaign;driver_sha=sh(HERE/'Driver.java')
 common=dict(schema='mineflux-nexus-perf-window/v4',baseCommit=BASE,qaCommit=qa,campaignId=campaign,activeWorld='mineflux:hub',warmupTicks=1200,measuredTicks=6000,runReference=reference,jarSha256=sh(jars[0]),sourceTreeSha256=origin,cloneTreeSha256=origin,postReopenJournalSha256=journal,fixtureTreeSha256=fixture_sha,workloadSpecSha256=driver_sha,jvmConfigSha256=digest(payload(cfg).encode()),hostFingerprintSha256=digest(payload(host).encode()),jfrConfigSha256=digest((sh(HERE/'Timed.java')+driver_sha).encode()))
 write(root/'common.json',payload(common))
 for i,arm in enumerate(ORDER):
  rid=str(uuid.uuid4());d=root/('run-'+rid);ck(seed(src)==origin,'source changed before clone');shutil.copytree(src,d,symlinks=True);ck(tree(d)==origin,'not exact separate clone');write(d/'perf.guard',rid+'\n')
  env.update(MF_PERF_DIR=str(d),MF_PERF_RUN=rid,MF_PERF_ARM=arm,MF_PERF_IDLE=str(uuid.uuid4()),MF_PERF_PROBE=str(uuid.uuid4()),MF_PERF_JOURNAL_SHA=journal)
  try:
   ck(LOCK.poll() is None,'source snapshot lock lost');results+=execute(argv,project,d,env,dict(common,runId=rid,arm=arm,selectedWorld='mineflux:hub' if arm=='A' else 'mineflux:nexus_v2'))
  finally:ck(LOCK.poll() is None and seed(src)==origin,'source changed while clone active')
  write(root/f'run-{i+1}-receipt.json',payload(results[-2:]))
 ck(len(results)==12 and len({r['pid'] for r in results})==6 and len({r['run'] for r in results})==6 and len({r['window'] for r in results})==12,'not twelve windows/six fresh JVMs')
 for k in ('layout','plan','seed','jvm'):ck(len({r[k] for r in results})==1,'unmatched across six real JVMs: '+k)
 # Each of six distinct runs has a receipt with 100 exact native witnesses and 100 quiet ticks.
 ck(len({r['settle'] for r in results})==6 and len({r['settleFixed'] for r in results})==1,'unmatched/missing native settling sequence')
 ck(all(r['nativeEnd']==(0,0) for r in results),'native End call in compared windows or warmups')
 for ph in ('idle','probe'):
  ck(len({r['nativeEnd'] for r in results if r['phase']==ph})==1,'unmatched native End release counts across JVM arms')
 for arm in 'AB':
  for ph in ('idle','probe'):
   rows=[r for r in results if (r['arm'],r['phase'])==(arm,ph)]
   ck(len(rows)==3 and all(len({r[k] for r in rows})==1 for k in ('states','checksum')),'replica workload disagreement')
 write(root/'campaign-receipt.json',payload({'windows':results,'order':ORDER,'scope':'read-only dedicated workload; not FPS, production activation or independent global safety gate'}))
 print('NEXUS_PERF_READ_ONLY_COLLECTION_COMPLETE',root)
if __name__=='__main__':main()
