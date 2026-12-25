#!/usr/bin/env python3
"""Local functional checks only: do not confuse JDK instrumentation with Minecraft measurements."""
import datetime,hashlib,json,os,shutil,subprocess,sys,tempfile,unittest,uuid
from pathlib import Path
sys.dont_write_bytecode=True
import campaign as c,strict as s

class FixtureTests(unittest.TestCase):
 def test_order(self):self.assertEqual([c.ORDER[i:i+2] for i in [0,2,4]],['AB','BA','AB'])
 def test_tree_identical_clone(self):
  with tempfile.TemporaryDirectory() as t:
   d=Path(t);a=d/'a';a.mkdir();(a/'a.txt').write_text('x');(a/'empty').mkdir()
   b=shutil.copytree(a,d/'b');self.assertEqual(c.tree(a),c.tree(b));(b/'empty').rmdir();self.assertNotEqual(c.tree(a),c.tree(b))
 def test_tree_symlink(self):
  with tempfile.TemporaryDirectory() as t:
   d=Path(t);(d/'a').symlink_to('/dev/null')
   with self.assertRaises(ValueError):c.tree(d)
 def test_tree_hardlink(self):
  with tempfile.TemporaryDirectory() as t:
   d=Path(t);(d/'a').write_text('x');os.link(d/'a',d/'b')
   with self.assertRaises(ValueError):c.tree(d)
 def test_reject_real_world(self):
  with tempfile.TemporaryDirectory() as t:
   with self.assertRaises(ValueError):c.seed(Path(t))
 def test_wrong_overlay_never_written(self):
  with tempfile.TemporaryDirectory() as t:
   d=Path(t)
   with self.assertRaises(ValueError):c.install(d)
   self.assertEqual(list(d.iterdir()),[])
 def test_idle_and_bad_work(self):
  ids=list(range(96));r=dict(attempts=0,successes=0,ticks=6000,checksum='cbf29ce484222325')
  c.checkwork('idle',r,ids)
  for r2 in [dict(r,attempts=1),dict(r,checksum='0'),dict(r,successes=1),dict(r,ticks=5999),dict(r,ticks=6000.0),dict(r,attempts=False)]:
   with self.assertRaises(ValueError):c.checkwork('idle',r2,ids)
  with self.assertRaises(ValueError):c.checkwork('probe',r,ids)
 def test_overlap_and_inconsistent_duration(self):
  e=expect();e.update(clockToleranceNs=2000,firstAbsoluteTick=1,javaThreadId=1,osThreadId=1,javaThreadName='main',heapMaxBytes=2000)
  for key in ('liveJvm','rawJvmSha256','calibrationSha256','fixtureTreeSha256','clockToleranceNs'):
   missing=dict(e);missing.pop(key)
   with self.assertRaises((ValueError,KeyError)):s.expectations(missing)
   corrupt=dict(e);corrupt[key]='not-a-pin'
   with self.assertRaises(ValueError):s.expectations(corrupt)
  def v(i,t,start,stop,dur):
   return dict(type=s.EXACT,values=dict(window=e['windowId'],phase='idle',index=i,absoluteTick=i,tickDuration='PT0.000000002S',heapUsed=0,startTime=f'2020-01-01T00:00:00.{t:09}Z',duration=dur,outerStart=start,monoStart=start,monoEnd=stop,outerEnd=stop,eventThread=dict(javaThreadId=1,osThreadId=1,javaName='main',virtual=False)))
  def reject(a,b,why):
   with self.assertRaisesRegex(ValueError,why):s.parse([a,b],strict=True,expectation=e)
  a=v(1,10,10,12,'PT0.000000004S')
  reject(a,v(2,12,13,15,'PT0.000000003S'),'overlapping/invalid JFR')
  reject(a,v(2,15,11,13,'PT0.000000003S'),'overlapping/invalid monotonic')
  reject(a,v(2,15,15,18,'PT0.000000003S'),'overlapping/invalid monotonic')
  reject(a,v(2,14,12,14,'PT0.000000003S'),'missing/mixed/partial')
  b=v(2,15,15,17,'PT0.000000003S');b['values'].update(outerEnd=100000015,monoEnd=100000015,tickDuration='PT0.1S');reject(a,b,'cross-clock span')
  reject(a,v(2,20,1000020,1000022,'PT0.000000003S'),'cross-clock cadence')
def expect():
 return dict(schema='mineflux-nexus-perf-window/v3',baseCommit=c.BASE,qaCommit=c.BASE,arm='A',phase='idle',activeWorld='mineflux:hub',selectedWorld='mineflux:hub',warmupTicks=1200,measuredTicks=6000,lookupsPerTick=0,notBefore='2019-01-01T00:00:00Z',seed='789',runReference='SYNTHETIC TEST ONLY',**{k:str(uuid.uuid4()) for k in ['campaignId','runId','windowId']},**{k:'a'*64 for k in ['jarSha256','sourceTreeSha256','cloneTreeSha256','postReopenJournalSha256','planSha256','workloadSpecSha256','residentLayoutSha256','jvmConfigSha256','hostFingerprintSha256','jfrConfigSha256','liveJvm','rawJvmSha256','calibrationSha256','fixtureTreeSha256']})
def jdk_smoke():
 root=Path(__file__).resolve().parent
 with tempfile.TemporaryDirectory() as t:
  p=Path(t);j=p/'Native.java';j.write_text('''
import br.com.mineflux.perfqa.Timed;import jdk.jfr.*;import java.nio.file.*;import java.time.*;
class Native{public static void main(String[] a)throws Exception{Thread th=Thread.currentThread();System.out.println(th.threadId()+"|"+Path.of("/proc/thread-self").toRealPath().getFileName()+"|"+th.getName()+"|"+Runtime.getRuntime().maxMemory());try(Recording r=new Recording()){r.enable(Timed.class).withoutStackTrace().withThreshold(Duration.ZERO);r.start();for(int i=0;i<6000;i++){Timed x=new Timed();x.window=a[0];x.phase="idle";x.index=i+1;x.absoluteTick=100+i;x.outerStart=System.nanoTime();x.begin();x.monoStart=System.nanoTime();Thread.onSpinWait();x.monoEnd=System.nanoTime();x.end();x.outerEnd=System.nanoTime();x.tickDuration=x.monoEnd-x.monoStart;x.heapUsed=100;x.commit();}r.stop();r.dump(Path.of(a[1]));}}}''')
  subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(root/'Timed.java'),str(j)],check=True)
  e=expect();raw=p/'native.jfr';jtid,otid,name,heap=subprocess.check_output(['java','-cp',t,'Native',e['windowId'],str(raw)],text=True).strip().split('|')
  e.update(clockToleranceNs=2000,firstAbsoluteTick=100,javaThreadId=int(jtid),osThreadId=int(otid),javaThreadName=name,heapMaxBytes=int(heap));exp=p/'expect.json';exp.write_text(json.dumps(e))
  env=os.environ.copy()
  if not shutil.which('jfr'):
   jfr=p/'jfr';jfr.write_text('#!/bin/sh\nexec java -m jdk.jfr/jdk.jfr.internal.tool.Main "$@"\n');jfr.chmod(0o755);env['PATH']=t+':'+env['PATH']
  args=[sys.executable,str(root/'strict.py'),str(raw),'--strict','--expectation',str(exp),'--expectation-sha256',c.sh(exp),'--raw-sha256',c.sh(raw)]
  report=json.loads(subprocess.check_output(args,env=env));c.ck(report['measuredWholeTickMs']['n']==6000,'native 6000 not complete')
  bad=subprocess.run([*args[:-1],'1'*64],capture_output=True,env=env);c.ck(bad.returncode!=0,'bad raw pin accepted')
  print('PASS 6000 actual JDK JFR event intervals + rejected bad raw pin; SYNTHETIC workload, not Minecraft.')
if __name__=='__main__':
 res=unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(FixtureTests))
 if not res.wasSuccessful():raise SystemExit(1)
 jdk_smoke()
