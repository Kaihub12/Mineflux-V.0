#!/usr/bin/env python3
"""Local functional checks only: do not confuse JDK instrumentation with Minecraft measurements."""
import datetime,hashlib,json,os,shutil,subprocess,sys,tempfile,unittest,uuid
from pathlib import Path
sys.dont_write_bytecode=True
import campaign as c,strict as s

class FixtureTests(unittest.TestCase):
 def test_end_witness(self):
  # Compile the exact pure state machine that is also compiled beside Driver on the real NeoForge server.
  src=(Path(__file__).with_name('Driver.java')).read_text();key='final class TicketWitness {'
  self.assertEqual(src.count(key),1)
  with tempfile.TemporaryDirectory() as tmp:
   root=Path(tmp);java=root/'TicketWitness.java';java.write_text('package br.com.mineflux.perfqa;\n'+key+src.split(key,1)[1])
   trial=root/'Protocol.java';trial.write_text("""
package br.com.mineflux.perfqa;
import java.util.*;import java.util.concurrent.atomic.*;
class Protocol {
 static int rejects=0;static boolean rejected;
 static TicketWitness w; static final Object dm=new Object(),sim=new Object(),t=new Object();
 static void reset(){w=new TicketWitness(s->{rejected=true;});rejected=false;}
 static void open(){w.open(true,true,dm,sim);}
 static void dm(){w.head(0,dm,t,true);w.before(0,dm,t,true);w.after(0,dm,t,false);}
 static void sim(){w.head(1,sim,t,true);w.before(1,sim,t,true);w.after(1,sim,t,false);}
 static void nope(Runnable r){try{r.run();throw new AssertionError("unsafe witness accepted");}
   catch(IllegalStateException expected){if(!rejected)throw new AssertionError("not latched");rejects++;}}
 static void sample(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  reset();open();dm();sim();w.close(true);w.discard();open();dm();sim();w.close(true);w.discard();sample(!rejected);
  reset();nope(()->w.head(0,dm,t,true));reset();nope(()->w.open(false,true,dm,sim));reset();nope(()->w.open(true,false,dm,sim));
  reset();nope(()->w.open(true,true,dm,dm));reset();open();nope(Protocol::open);
  reset();open();nope(()->w.head(1,sim,t,true));reset();open();nope(()->w.head(0,sim,t,true));
  reset();open();nope(()->w.head(0,dm,t,false));reset();open();nope(()->w.head(0,dm,null,true));
  for(int layer=0;layer<2;layer++){final int l=layer;Object o=l==0?dm:sim;
   reset();open();if(l!=0)dm();w.head(l,o,t,true);nope(()->w.before(l,o,t,false));
   reset();open();if(l!=0)dm();w.head(l,o,t,true);w.before(l,o,t,true);nope(()->w.after(l,o,t,true));
   reset();open();if(l!=0)dm();w.head(l,o,t,true);nope(()->w.before(l,o,new Object(),true));
   reset();open();if(l!=0)dm();w.head(l,o,t,true);w.before(l,o,t,true);nope(()->w.after(l,o,new Object(),false));
  }
  reset();open();dm();nope(()->w.head(1,sim,new Object(),true));
  reset();open();dm();nope(()->w.close(true));reset();open();dm();sim();nope(()->w.close(false));
  reset();open();dm();sim();nope(()->w.head(0,dm,t,true));reset();open();w.discard();nope(()->w.head(0,dm,t,true));
  reset();open();AtomicReference<Throwable> off=new AtomicReference<>();
  Thread th=new Thread(()->{try{w.head(0,dm,t,true);}catch(Throwable e){off.set(e);}});th.start();th.join();
  sample(off.get() instanceof IllegalStateException && rejected);rejects++;
  System.out.println("native trace protocol: 2 legal sequences / "+rejects+" refusals (synthetic)");
 }
}
""")
   subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,str(java),str(trial)],check=True)
   subprocess.run(['java','-cp',tmp,'br.com.mineflux.perfqa.Protocol'],check=True)
 def test_end_accounting(self):
  self.assertEqual(c.endcounts(dict(warmAbsentEndReleases=0,absentEndReleases=0)),(0,0))
  for a,b in [(-1,0),(1201,0),(1,6001),(True,1),(1,False),(1,2.0),(None,0),(1,0),(0,1),(False,0),(0,False),(0,0.0)]:
   with self.assertRaises(ValueError):c.endcounts(dict(warmAbsentEndReleases=a,absentEndReleases=b))
 def test_native_schedule(self):
  # This is the exact pure class in Driver.java; controls test it, not the real world.
  src=(Path(__file__).with_name('Driver.java')).read_text();key='final class EndSchedule {'
  self.assertEqual(src.count(key),1)
  with tempfile.TemporaryDirectory() as tmp:
   root=Path(tmp);java=root/'EndSchedule.java';java.write_text('package br.com.mineflux.perfqa;\n'+key+src.split(key,1)[1])
   trial=root/'ScheduleControl.java';trial.write_text("""
package br.com.mineflux.perfqa;
class ScheduleControl {
 static int rejects,passes; static boolean latched; static EndSchedule x;
 static void reset(){latched=false;x=new EndSchedule(msg->latched=true);}
 static void start(int n){reset();x.begin(n);}
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static void tick(int t){if(t<=300){x.beforeCall(t);x.record(t);}x.finishTick(t);}
 static void to(int t){for(int i=x.start+1;i<=t;i++)tick(i);}
 static void nope(Runnable r){try{r.run();throw new AssertionError("unsafe schedule accepted");}
   catch(IllegalStateException e){ok(latched);rejects++;}}
 public static void main(String[] args){
  for(int n:new int[]{100,108,110,112,113,200}){
   start(n);to(399);ok(!x.done());tick(400);ok(x.done()&&!latched);
   ok(x.releases.size()==300-n && x.quiet.size()==100);
   for(int i=0;i<x.releases.size();i++)ok(x.releases.get(i)==n+1+i);
   for(int i=0;i<100;i++)ok(x.quiet.get(i)==301+i);passes++;
  }
  reset();nope(()->x.begin(99));reset();nope(()->x.begin(201));reset();nope(()->x.beforeCall(201));reset();nope(()->x.finishTick(201));
  start(200);nope(()->x.begin(200));start(200);nope(()->x.beforeCall(200));start(200);nope(()->x.beforeCall(202));
  start(200);nope(()->x.finishTick(201));start(200);nope(()->x.finishTick(202));
  start(200);x.record(201);nope(()->x.record(201));
  start(200);tick(201);nope(()->x.finishTick(201));start(200);to(299);nope(()->x.finishTick(300));
  start(200);to(300);nope(()->x.beforeCall(301));start(200);to(300);nope(()->x.finishTick(302));
  start(200);to(400);nope(()->x.beforeCall(401));start(200);to(400);nope(()->x.finishTick(401));
  System.out.println("Exact End schedule: "+passes+" legal / "+rejects+" refused (synthetic)");
 }
}
""")
   subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,str(java),str(trial)],check=True)
   subprocess.run(['java','-cp',tmp,'br.com.mineflux.perfqa.ScheduleControl'],check=True)
 def test_settling_receipt(self):
  run=str(uuid.uuid4());base=dict(runId=run,postReopenJournalSha256='b'*64)
  def receipt(n):return dict(schema='mineflux-end-settle/v1',runId=run,guardStartTick=n,settleEndTick=400,releaseTicks=list(range(n+1,301)),quietTicks=list(range(301,401)),residentLayoutSha256='c'*64,journalSha256='b'*64)
  for n in (100,108,110,112,113,200):
   self.assertEqual(c.checksettle(receipt(n),run,'c'*64,'b'*64),s.FIXED_SETTLE_SHA256)
  e=receipt(200)
  for k,v in [('guardStartTick',201),('guardStartTick',99),('guardStartTick',True),('settleEndTick',399),('settleEndTick',400.0),('runId',str(uuid.uuid4())),('journalSha256','d'*64),('residentLayoutSha256','d'*64),('schema','v0'),('releaseTicks',[]),('releaseTicks',e['releaseTicks'][1:]),('releaseTicks',e['releaseTicks'][:-1]),('releaseTicks',e['releaseTicks']+[301]),('releaseTicks',[201]+e['releaseTicks']),('releaseTicks',list(reversed(e['releaseTicks']))),('releaseTicks',[201.0]+e['releaseTicks'][1:]),('quietTicks',e['quietTicks'][1:]),('quietTicks',e['quietTicks']+[401]),('quietTicks',[300]+e['quietTicks'][1:])]:
   with self.assertRaises(ValueError):c.checksettle(dict(e,**{k:v}),run,'c'*64,'b'*64)
  with tempfile.TemporaryDirectory() as tmp:
   p=Path(tmp)/'settle.done';p.write_text(json.dumps(e));h,f,n=c.readsettle(p,base,'c'*64)
   self.assertEqual(f,s.FIXED_SETTLE_SHA256);self.assertEqual(n,200);self.assertEqual(h,c.sh(p))
   p.write_text(json.dumps(e)[:-1]+',"settleEndTick":400}')
   with self.assertRaises(ValueError):c.readsettle(p,base,'c'*64)
 def test_window_v4_fixed_pins(self):
  e=expect();e.update(clockToleranceNs=2000,firstAbsoluteTick=1600,javaThreadId=1,osThreadId=1,javaThreadName='main',heapMaxBytes=2000)
  s.expectations(e)
  probe=dict(e,phase='probe',lookupsPerTick=96,firstAbsoluteTick=8800);s.expectations(probe)
  for base in (e,probe):
   for k,v in [('settleFixedSha256','f'*64),('settleSha256','0'*64),('firstAbsoluteTick',base['firstAbsoluteTick']-1),('firstAbsoluteTick',base['firstAbsoluteTick']+1),('firstAbsoluteTick',float(base['firstAbsoluteTick'])),('schema','mineflux-nexus-perf-window/v3')]:
    with self.assertRaises(ValueError):s.expectations(dict(base,**{k:v}))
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
  e=expect();e.update(clockToleranceNs=2000,firstAbsoluteTick=1600,javaThreadId=1,osThreadId=1,javaThreadName='main',heapMaxBytes=2000)
  for key in ('liveJvm','rawJvmSha256','calibrationSha256','fixtureTreeSha256','clockToleranceNs','settleSha256','settleFixedSha256','firstAbsoluteTick'):
   missing=dict(e);missing.pop(key)
   with self.assertRaises((ValueError,KeyError)):s.expectations(missing)
   corrupt=dict(e);corrupt[key]='not-a-pin'
   with self.assertRaises(ValueError):s.expectations(corrupt)
  def v(i,t,start,stop,dur):
   return dict(type=s.EXACT,values=dict(window=e['windowId'],phase='idle',index=i,absoluteTick=1599+i,tickDuration='PT0.000000002S',heapUsed=0,startTime=f'2020-01-01T00:00:00.{t:09}Z',duration=dur,outerStart=start,monoStart=start,monoEnd=stop,outerEnd=stop,eventThread=dict(javaThreadId=1,osThreadId=1,javaName='main',virtual=False)))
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
 return dict(schema='mineflux-nexus-perf-window/v4',baseCommit=c.BASE,qaCommit=c.BASE,arm='A',phase='idle',activeWorld='mineflux:hub',selectedWorld='mineflux:hub',warmupTicks=1200,measuredTicks=6000,lookupsPerTick=0,notBefore='2019-01-01T00:00:00Z',seed='789',runReference='SYNTHETIC TEST ONLY',settleSha256='b'*64,settleFixedSha256=s.FIXED_SETTLE_SHA256,**{k:str(uuid.uuid4()) for k in ['campaignId','runId','windowId']},**{k:'a'*64 for k in ['jarSha256','sourceTreeSha256','cloneTreeSha256','postReopenJournalSha256','planSha256','workloadSpecSha256','residentLayoutSha256','jvmConfigSha256','hostFingerprintSha256','jfrConfigSha256','liveJvm','rawJvmSha256','calibrationSha256','fixtureTreeSha256']})
def jdk_smoke():
 root=Path(__file__).resolve().parent
 with tempfile.TemporaryDirectory() as t:
  p=Path(t);j=p/'Native.java';j.write_text('''
import br.com.mineflux.perfqa.Timed;import jdk.jfr.*;import java.nio.file.*;import java.time.*;
class Native{public static void main(String[] a)throws Exception{Thread th=Thread.currentThread();System.out.println(th.threadId()+"|"+Path.of("/proc/thread-self").toRealPath().getFileName()+"|"+th.getName()+"|"+Runtime.getRuntime().maxMemory());try(Recording r=new Recording()){r.enable(Timed.class).withoutStackTrace().withThreshold(Duration.ZERO);r.start();for(int i=0;i<6000;i++){Timed x=new Timed();x.window=a[0];x.phase="idle";x.index=i+1;x.absoluteTick=1600+i;x.outerStart=System.nanoTime();x.begin();x.monoStart=System.nanoTime();Thread.onSpinWait();x.monoEnd=System.nanoTime();x.end();x.outerEnd=System.nanoTime();x.tickDuration=x.monoEnd-x.monoStart;x.heapUsed=100;x.commit();}r.stop();r.dump(Path.of(a[1]));}}}''')
  subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(root/'Timed.java'),str(j)],check=True)
  e=expect();raw=p/'native.jfr';jtid,otid,name,heap=subprocess.check_output(['java','-cp',t,'Native',e['windowId'],str(raw)],text=True).strip().split('|')
  e.update(clockToleranceNs=2000,firstAbsoluteTick=1600,javaThreadId=int(jtid),osThreadId=int(otid),javaThreadName=name,heapMaxBytes=int(heap));exp=p/'expect.json';exp.write_text(json.dumps(e))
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
