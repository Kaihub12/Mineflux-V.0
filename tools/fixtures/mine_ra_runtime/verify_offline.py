#!/usr/bin/env python3
"""Real Java 21 parser + executable floor-spec/negatives and complete ordered pure ore stream;
NOT a Minecraft/NeoForge classpath or native physics test. No external dependencies."""
from pathlib import Path
import hashlib, os, shutil, subprocess, sys, tempfile
from prepare_overlay import prepare, sha, NEW, RUNTIME
ROOT=Path(__file__).resolve().parent
base=Path(sys.argv[1]).resolve();draft=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else ROOT/'pure'
with tempfile.TemporaryDirectory(prefix="mineflux-ra-runtime-offline-") as tmp:
 w=Path(tmp);proj=w/'project';prepare(base,draft,proj)
 smoke=proj/(RUNTIME+'MineDepthsRuntimeSmoke.java')
 def run(*args):subprocess.run(args,check=True,cwd=w)
 # Parse generated Java files (check syntax even without NEOFORGE jars). Typechecking remains a CI gate.
 (w/'Parse.java').write_text("""
import java.util.*;import java.io.*;import javax.tools.*;import com.sun.source.util.*;
class Parse{public static void main(String[] paths)throws Exception{
 var compiler=ToolProvider.getSystemJavaCompiler();var ds=new DiagnosticCollector<JavaFileObject>();
 try(var fm=compiler.getStandardFileManager(ds,null,null)){
 var task=(JavacTask)compiler.getTask(null,fm,ds,List.of("-source","21","-proc:none"),null,fm.getJavaFileObjects(paths));
 int count=0;for(var unit:task.parse())count++;
 for(var err:ds.getDiagnostics())if(err.getKind()==Diagnostic.Kind.ERROR)throw new AssertionError(err.toString());
 if(count!=paths.length)throw new AssertionError();System.out.println("RA_JAVA21_PARSE_ONLY "+count);
 }}}""")
 run('java',str(w/'Parse.java'),str(smoke),str(proj/NEW),str(proj/(RUNTIME+'MinePilotLease.java')),str(proj/(RUNTIME+'MinePilotPlan.java')),str(proj/'src/main/java/br/com/mineflux/MineFlux.java'))
 source=smoke.read_text()
 for token in ('Comparator.<BlockPos>comparingInt(BlockPos::getY)','require(total==returns[costs.size()]','b.feet2()<p.manifest().lowerEntry().feet2()','getMessage().equals(message)','case -20 -> { tickReadback(); }','case "full" ->','case "half" ->','case "empty" ->','comparisons==(id==4?196:483)','verifyOrderedFill(p,0);verifyOrderedFill(p,1);','require(job==null,','require(job.lastOperations()<=MinePilotWorld.CELL_BUDGET','MinePilotWorld.CELL_BUDGET==192&&MinePilotWorld.WRITE_BUDGET==32','require(q.nativeSafe(),'):
  if token not in source:raise AssertionError(token)
 def part(a,b):
  if source.count(a)!=1 or source.count(b)!=1:raise AssertionError((a,b))
  return source[source.index(a):source.index(b)]
 methods=part('    private static List<MinePilotLayout.Foot> reviewedGalleryFeet','    // Direct native-state shapes')+part('    private static void deckRejects','    private static List<MinePilotLayout.Foot> usefulFeet')
 harness=r"""
import java.util.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;
import br.com.mineflux.core.MineLayout;import br.com.mineflux.core.mapdraft.*;
class RAOffline {
 static int n;static void require(boolean x,String m){n++;if(!x)throw new IllegalStateException(m);}
 METHODS
 static String hash(byte[] v)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(v));}
 public static void main(String[] args)throws Exception{
  for(int id:new int[]{4,5}){
    int y=id==4?116:110;var primary=reviewedGalleryFeet(id,y);var lips=reviewedRampLips(id,y);
    var all=new ArrayList<>(primary);all.addAll(lips);
    all.sort(Comparator.comparingInt(MinePilotLayout.Foot::x).thenComparingInt(MinePilotLayout.Foot::z));
    var buf=new StringBuilder();for(var f:all)buf.append(f.x()).append(',').append(f.feet2()).append(',').append(f.z()).append('\n');
    String digest=hash(buf.toString().getBytes(StandardCharsets.UTF_8));
    require(digest.equals(id==4?"61dac4e35ce181230f2de3a0446c64b946b049d2c099fe2ec3efb0ddc0da2e5c":"3b2cdb6ca00e84309dc4dcbb778510a339da318b84e2e67ce8319bc257431cf8"),"frozen independent topology digest");
    verifyDeckGuards(y,primary,lips);
    // Execute the actual complete callback sequence, not map equality; seven fixed seeds.
    var m=MineLayout.Mine.byId(id);
    for(long seed:new long[]{0,1,42,-1,123456789L,Long.MIN_VALUE,Long.MAX_VALUE}){
       var a=new ArrayList<String>();var b=new ArrayList<String>();
       MineLayout.fillPit(m,seed,(x,h,z,s)->a.add((x-m.originX()+1024)+","+h+","+z+"="+s));
       MineDepthsDraftLayout.fill(id,1024,seed,(x,h,z,s)->b.add(x+","+h+","+z+"="+s));
       require(a.size()==3444&&a.equals(b),"historic ordered callback positions/states");
    }
    System.out.println("RA_OFFLINE_FROZEN_OK id="+id+" deck="+all.size()+" sha256="+digest);
  }
  System.out.println("RA_OFFLINE_OK assertions="+n+" NOT_NEOFORGE");
 }
}
""".replace(' METHODS',methods)
 (w/'RAOffline.java').write_text(harness)
 dirs=proj/'src/main/java/br/com/mineflux/core'
 classes=w/'classes';classes.mkdir()
 javac=[shutil.which('javac')] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
 run(*javac,'-source','21','-encoding','UTF-8','-d',str(classes),*(str(p) for p in dirs.rglob('*.java')),str(w/'RAOffline.java'))
 run('java','-cp',str(classes),'RAOffline')
