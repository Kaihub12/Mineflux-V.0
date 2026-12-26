import java.util.*;
import br.com.mineflux.core.*;
class GeometryQA {
 record Q(int x,int y,int z) {}
 static Map<NexusRaizes42.Cell,String> m;
 static String b(int x,int y,int z){return m.getOrDefault(new NexusRaizes42.Cell(x,y,z),"air");}
 static boolean air(int x,int y,int z){return b(x,y,z).equals("air");}
 static boolean floor(int x,int y,int z){var a=b(x,y,z);return !a.equals("air")&&!a.contains("_wall")&&!a.contains("waterlogged=true");}
 static boolean safe(Q p){return floor(p.x,p.y-1,p.z)&&air(p.x,p.y,p.z)&&air(p.x,p.y+1,p.z);}
 static Set<Q> walk(Q q, boolean excludePortal){
    var seen=new HashSet<Q>();var open=new ArrayDeque<Q>();if(!safe(q))return seen;
    seen.add(q);open.add(q);int[][] ds={{1,0},{-1,0},{0,1},{0,-1}};
    while(!open.isEmpty()){
      var a=open.remove();for(var d:ds)for(int v:new int[]{0,1,-1}) {
        var p=new Q(a.x+d[0],a.y+v,a.z+d[1]);
        // no collision at higher foot/head level when negotiating one full-block step.
        if(v>0&&!air(a.x,a.y+2,a.z)||v<0&&!air(p.x,p.y+2,p.z))continue;
        if(p.y<64||p.y>69||!safe(p)||excludePortal&&MineLayout.hubPortal(p.x,p.y,p.z)!=null)continue;
        if(seen.add(p))open.add(p);
      }
    }return seen;
 }
 /** Conservative full-cube ray: origin eye/target block are not obstructions.
  * A final NeoForge acceptance test must use the actual registered voxel shapes and hit result. */
 static boolean lineOfSight(Q origin, Q target){
  double ox=origin.x+.5, oy=origin.y+1.62, oz=origin.z+.5;
  double tx=target.x+.5,ty=target.y+.5,tz=target.z+.5;
  double dx=tx-ox,dy=ty-oy,dz=tz-oz;
  int samples=Math.max(1,(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)*128));
  for(int i=0;i<samples;i++){
   double u=(double)i/samples;
   Q cell=new Q((int)Math.floor(ox+dx*u),(int)Math.floor(oy+dy*u),(int)Math.floor(oz+dz*u));
   if(!cell.equals(target)&&!air(cell.x,cell.y,cell.z)){
    System.out.println("LOS obstruction "+cell+" "+b(cell.x,cell.y,cell.z));
    return false;
   }
  }
  return true;
 }
 static int checks=0,fails=0;
 static void check(boolean yes,String label){checks++;if(!yes){fails++;System.out.println("FAIL "+label);}}
 static void reachable(Set<Q> seen,Q p,String s){check(seen.contains(p),"reach "+s+" "+p+" floor="+b(p.x,p.y-1,p.z)+" feet="+b(p.x,p.y,p.z)+" head="+b(p.x,p.y+1,p.z));}
 public static void main(String[] args){
    m=NexusRaizes42.snapshot();var bounds=NexusRaizes42.bounds();
    System.out.println("blocks="+m.size()+" digest="+NexusRaizes42.digest()+" bounds="+bounds+" chunks="+NexusRaizes42.chunks().size());
    Q spawn=new Q(0,65,34);var seen=walk(spawn,true);System.out.println("reachable without portal="+seen.size());
    for(var r:HubLayout.Role.values())reachable(seen,new Q(r.pos.x(),r.pos.y(),r.pos.z()),r.name());
    for(var s:HubLayout.Sector.values())reachable(seen,new Q(s.pos.x(),s.pos.y(),s.pos.z()),s.name());
    for(var s:NexusStations.ALL){
      check(!air(s.x(),s.y(),s.z()),"station "+s);
      var approach=new Q(s.approachX(),s.approachY(),s.approachZ());
      reachable(seen,approach,s.id());
      check(lineOfSight(approach,new Q(s.x(),s.y(),s.z())),"station LOS "+s.id()+" "+s.index());
    }
    for(var s:ArcanaPavilion.drawStands()){
      check(!air(s.x(),s.y(),s.z())&&!air(s.x(),s.y()+1,s.z()),"draw stand "+s);
      reachable(seen,new Q(s.approachX(),s.y(),s.z()),"draw stand");
    }
    for(var d:HubLayout.gearDisplays()){
      check(floor(d.x()-1,d.y(),d.z())&&floor(d.x(),d.y()-1,d.z())&&air(d.x(),d.y(),d.z()),"gear support "+d);
    }
    for(var a:EvolutionSanctuary.ALTARS){check(!air(a.x(),65,a.z())&&!air(a.x(),67,a.z()),"altar "+a);reachable(seen,new Q(a.approachX(),65,a.approachZ()),"altar "+a);}
    for(var s:NexusLore.SITES){check(b(s.x(),s.y(),s.z()).equals("mineflux:"+s.block()),"lore "+s);reachable(seen,new Q(s.x(),s.y()+1,s.z()),"lore "+s.id());}
    for(var a:HubLayout.secretSites())reachable(seen,new Q(a[0],a[1],a[2]),"secret");
    for(var mine:MineLayout.Mine.values()){
      var p=MineLayout.portalCenter(mine);int step=Integer.signum(p[1]);reachable(seen,new Q(p[0],65,p[1]-step),mine.name()+" entry");
      check(safe(new Q(p[0],65,p[1])),"trigger "+mine.name());
      int z=MineLayout.portalPlaneZ(mine);
      for(int x=-3;x<=3;x++)for(int y=65;y<=73;y++)check(air(p[0]+x,y,z),"portal width "+mine.name());
    }
    NexusDevices.build((x,y,z,b)->check(b(x,y,z).equals(b),"exact service device "+b));
    for(var sign:NexusRaizes42.labels()){
      check(b(sign.x(),sign.y(),sign.z()).startsWith("minecraft:oak_wall_sign"),"portal plaque "+sign);
      check(!air(sign.x(),sign.y(),sign.z()+Integer.signum(sign.z())),"plaque backing "+sign);
    }
    for(var a:NexusMaintenance.ANCHORS)if(a.kind()==NexusMaintenance.Kind.SIGN)
      check(air(a.x(),a.y(),a.z()),"service text display clearance "+a);
    int edge=0;for(var q:seen)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
      int x=q.x+d[0],z=q.z+d[1];boolean drop=true;
      for(int y=q.y-3;y<=q.y+1;y++)if(!air(x,y,z)){drop=false;break;}
      if(drop)edge++;
    }check(edge==0,"unprotected falls "+edge);
    check(seen.contains(new Q(-61,66,-77)),"temple center");
    check(seen.contains(new Q(-61,65,-56))||seen.contains(new Q(-61,66,-56)),"temple approach");
    var reachableTree=seen.stream().filter(q->Math.hypot(q.x+0.5-32.5,q.z+0.5+15.5)<13).count();check(reachableTree>30,"tree discovery area "+reachableTree);
    // The existing animation will be enabled via dimension-aware integration. Verify its samples don't clip blocks.
    int clipped=0;
    for(int t=0;t<360;t++){
      var p=TreeArrival.seed(t,-1);
      if(!air((int)Math.floor(p.x()),(int)Math.floor(p.y()),(int)Math.floor(p.z())))clipped++;
      var q=TreeArrival.seed(t,t%96);
      if(!air((int)Math.floor(q.x()),(int)Math.floor(q.y()),(int)Math.floor(q.z())))clipped++;
    }check(clipped==0,"seed path centers clipped="+clipped);
    for(var pose:NexusRaizes42.inspectionPoints()) {
     var q=new Q((int)Math.floor(pose.x()),(int)pose.y(),(int)Math.floor(pose.z()));
     check(Float.isFinite(pose.yaw())&&Float.isFinite(pose.pitch()),"pose direction "+pose);
     reachable(seen,q,"QA pose");
     int hidden=HiddenNexusDiscovery.find(q.x,q.y,q.z,true,HubLayout.secretSites());check(hidden==-1,"QA pose discovery "+q);
     check(MineLayout.hubPortal(q.x,q.y,q.z)==null,"QA poses portal "+q);
    }
    System.out.println("Checks="+checks+" fail="+fails);if(fails>0)System.exit(1);
 }
}
