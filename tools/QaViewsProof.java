import br.com.mineflux.core.*;
import br.com.mineflux.core.qa.QaViews;
import java.util.*;
import java.nio.file.*;

/** Exact generator geometry; conservative full-block occupancy and sampled ray, not client runtime. */
public class QaViewsProof {
 record P(int x,int y,int z){}
 static void ok(boolean v,String why){if(!v)throw new AssertionError(why);}
 static Map<P,String> build(java.util.function.Consumer<HubLayout.Sink> f){
  Map<P,String> m=new HashMap<>();f.accept((x,y,z,b)->{var p=new P(x,y,z);if(b.equals("air")||b.equals("minecraft:air"))m.remove(p);else m.put(p,b);});return m;
 }
 static Map<P,String> read(Path f,int dy)throws Exception{
  var m=new HashMap<P,String>();for(String l:Files.readAllLines(f)){if(l.isBlank())continue;var a=l.split("\t");m.put(new P(Integer.parseInt(a[0]),Integer.parseInt(a[1])+dy,Integer.parseInt(a[2])),a[3]);}return m;
 }
 static int fl(double a){return (int)Math.floor(a);}
 static int trace(Map<P,String> w,double x,double y,double z,double tx,double ty,double tz){
  double dx=tx-x,dy=ty-y,dz=tz-z,n=Math.sqrt(dx*dx+dy*dy+dz*dz);var obs=new HashSet<P>();
  for(int i=1;i<(int)((n-2)*20);i++){double t=i/(n*20);var p=new P(fl(x+dx*t),fl(y+dy*t),fl(z+dz*t));if(w.containsKey(p))obs.add(p);}return obs.size();
 }
 public static void main(String[] args)throws Exception{
  var res=Path.of(args[0]).resolve("src/main/resources/data/mineflux");
  Map<String,Map<P,String>> worlds=new HashMap<>();worlds.put("v40",build(HubLayout::build));worlds.put("v41",build(NexusGallery41::build));
  var s=read(res.resolve("sanctuary/voxels.tsv"),64);s.put(new P(9,65,-53),"polished_deepslate");worlds.put("sanctuary runtime",s);
  worlds.put("trial",read(res.resolve("trial/voxels.tsv"),0));
  for(var mine:MineLayout.Mine.values())worlds.put("mine"+(mine.ordinal()+1),build(sink->{
   MineLayout.buildRoom(mine,(x,y,z,b)->sink.set(x-mine.originX(),y,z,b));MineLayout.fillPit(mine,42,(x,y,z,b)->sink.set(x-mine.originX(),y,z,b));
  }));
  Map<String,QaViews.View> views=new HashMap<>();int tps=0,manual=0;
  for(var v:QaViews.all()){
   ok(views.put(v.id(),v)==null&&QaViews.find(v.id()).orElseThrow()==v,v.id());
   ok(Float.isFinite(v.pitch())&&Float.isFinite(v.yaw())&&Math.abs(v.pitch())<=90&&Math.abs(v.yaw())<=180,v.id()+" angle");
   boolean blocked=v.zone()==QaViews.Zone.MINE||v.zone()==QaViews.Zone.TRIAL||v.zone()==QaViews.Zone.MANUAL;
   ok(v.manual()==blocked,v.id()+" manual boundary");
   if(v.manual())manual++;else tps++;
   if(v.zone()==QaViews.Zone.HUB){
    ok(MineLayout.hubPortal(fl(v.x()),fl(v.y()),fl(v.z()))==null,v.id()+" portal");
    ok(HiddenNexusDiscovery.find(fl(v.x()),fl(v.y()),fl(v.z()),true,HubLayout.secretSites())==-1,v.id()+" secret");
   }
  }
  ok(QaViews.find(null).isEmpty()&&QaViews.find("return").isEmpty()&&QaViews.find("..").isEmpty(),"bad lookup");
  var lines=Files.readAllLines(Path.of(args[1]));Set<String> covered=new HashSet<>();int proofs=0,obstructed=0;
  for(String row:lines.subList(1,lines.size())){
   var a=row.split("\t");var v=views.get(a[0]);var w=worlds.get(a[1].equals("mine-local")?"mine"+v.mine():a[1]);
   int x=Integer.parseInt(a[2]),y=Integer.parseInt(a[3]),z=Integer.parseInt(a[4]);
   ok(v.x()==x+.5&&v.y()==y&&v.z()==z+.5,v.id()+" coordinate");
   ok(Objects.equals(w.get(new P(x,y-1,z)),a[5])&&!w.containsKey(new P(x,y,z))&&!w.containsKey(new P(x,y+1,z)),v.id()+" floor/head");
   double tx=Double.parseDouble(a[6]),ty=Double.parseDouble(a[7]),tz=Double.parseDouble(a[8]);
   double dx=tx-v.x(),dy=ty-v.y()-1.62,dz=tz-v.z();
   ok(Math.abs(Math.toDegrees(Math.atan2(-dx,dz))-v.yaw())<.001&&Math.abs(-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)))-v.pitch())<.001,v.id()+" aim");
   int n=trace(w,v.x(),v.y()+1.62,v.z(),tx,ty,tz);
   ok(n==Integer.parseInt(a[9])&&(v.manual()||n==0),v.id()+" ray");if(n>0)obstructed++;
   ok(covered.add(v.id()+"/"+a[1]),"duplicate proof");proofs++;
  }
  for(var v:views.values())if(v.zone()!=QaViews.Zone.MANUAL){
   if(v.zone()==QaViews.Zone.HUB)ok(covered.contains(v.id()+"/v40")&&covered.contains(v.id()+"/v41"),"hub proof");
   else ok(covered.stream().anyMatch(k->k.startsWith(v.id()+"/")),"missing proof "+v.id());
  }
  System.out.println("PASS "+tps+" catalog teleports, "+manual+" manual entries, "+proofs+" floor/angle proofs; "+obstructed+" manual-only obstructed rays.");
 }
}
