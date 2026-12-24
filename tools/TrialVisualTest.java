package br.com.mineflux.client.trial;

import br.com.mineflux.core.trial.ConfluenceBoard;
import br.com.mineflux.core.trial.ConfluenceTrial;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Pure geometry and concealment tests against actual core rules and authored voxel map. */
public final class TrialVisualTest {
    private static long assertions=0;
    private static int normalMax=0,minimalMax=0;
    private static final Set<TrialMesh.Quad> CHECKED=new HashSet<>();
    private static final Set<String> SOLID=new HashSet<>();
    private static void ok(boolean yes,String msg){assertions++;if(!yes)throw new AssertionError(msg);}
    private static TrialVisualPlan.State state(String phase,String route,String shelter,String style,boolean used,
             List<Integer> p,int mask,int destinations,boolean dissipator,String avail,boolean valid,boolean lp,boolean rp,
             int ex,int ez,int progress,int pressure,boolean returning){
        return new TrialVisualPlan.State(phase,route,shelter,style,used,p,mask,destinations,dissipator,avail,valid,lp,rp,
                ex,ez,15,41,progress,pressure,returning);
    }
    private static double area(TrialMesh.Point a,TrialMesh.Point b,TrialMesh.Point c){
        double x=b.x()-a.x(),y=b.y()-a.y(),z=b.z()-a.z();
        double u=c.x()-a.x(),v=c.y()-a.y(),w=c.z()-a.z();
        return Math.hypot(Math.hypot(y*w-z*v,z*u-x*w),x*v-y*u);
    }
    private static TrialMesh.Point blend(TrialMesh.Point a,TrialMesh.Point b,double t){
        return new TrialMesh.Point(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t,a.z()+(b.z()-a.z())*t);
    }
    private static double distance(TrialMesh.Point a,TrialMesh.Point b){return Math.hypot(Math.hypot(a.x()-b.x(),a.y()-b.y()),a.z()-b.z());}
    private static String cell(int x,int y,int z){return x+","+y+","+z;}
    private static void collision(TrialMesh.Quad q){
        // All quads in this presentation are parallelogram/trapezoid; sample their complete
        // surface at up to .20 block strides. Real voxel map check, not gameplay/raytrace.
        if(SOLID.isEmpty()||!CHECKED.add(q))return;
        int a=Math.max(1,(int)Math.ceil(Math.max(distance(q.a(),q.b()),distance(q.d(),q.c()))/.20));
        int b=Math.max(1,(int)Math.ceil(Math.max(distance(q.a(),q.d()),distance(q.b(),q.c()))/.20));
        for(int i=0;i<=a;i++)for(int j=0;j<=b;j++){
            var p=blend(blend(q.a(),q.b(),i/(double)a),blend(q.d(),q.c(),i/(double)a),j/(double)b);
            int x=(int)Math.floor(p.x()),y=(int)Math.floor(p.y()),z=(int)Math.floor(p.z());
            ok(!SOLID.contains(cell(x,y,z)),"mesh intersects authored solid at "+cell(x,y,z)+" quad="+q);
            ok(SOLID.contains(cell(x,64,z)),"mesh detached from floor at "+cell(x,64,z));
        }
    }
    private static List<TrialMesh.Quad> check(TrialVisualPlan.State s,boolean detail){
        var mesh=TrialVisualPlan.build(s,detail);
        ok(mesh.size()<=TrialMesh.MAX_QUADS,"vertex budget");
        if(detail)normalMax=Math.max(normalMax,mesh.size());else minimalMax=Math.max(minimalMax,mesh.size());
        for(var q:mesh){
            ok(area(q.a(),q.b(),q.c())>1e-10&&area(q.a(),q.c(),q.d())>1e-10,"degenerate quad "+q);
            for(var v:List.of(q.a(),q.b(),q.c(),q.d())){
                ok(v.x()>=0&&v.x()<32&&v.z()>=0&&v.z()<64&&v.y()>=65&&v.y()<67,"mesh outside layout "+v);
            }
            collision(q);
        }
        return mesh;
    }
    private static TrialVisualPlan.State board(String route,List<Integer> p,String style,boolean used,int mask,boolean left,boolean right){
        var pv=ConfluenceBoard.evaluate(ConfluenceTrial.Route.valueOf(route),p);
        return state("TEAR",route,"NONE",style,used,p,mask,pv.destinations(),pv.dissipator(),pv.availableShelter().name(),pv.valid(),left,right,15,23,0,0,false);
    }
    private static void export(String[] args) throws Exception{
        if(args.length<2)return;
        Path out=Path.of(args[1]);Files.createDirectories(out);
        // Scenarios from actual solver, one intermediate and one solved board; no fabricated powers.
        List<Integer> p=null;
        for(int code=0;code<256;code++){
            List<Integer> trial=List.of(code&3,(code>>2)&3,(code>>4)&3,(code>>6)&3);
            if(ConfluenceBoard.evaluate(ConfluenceTrial.Route.A,trial).valid()){p=trial;break;}
        }
        if(p==null)throw new AssertionError("no solved board");
        var pv=ConfluenceBoard.evaluate(ConfluenceTrial.Route.A,p);
        List<TrialVisualPlan.State> frames=List.of(
                state("CARTOGRAPHY","NONE","NONE","NONE",false,List.of(0,0,0,0),0,0,false,"NONE",false,false,false,15,7,0,0,false),
                board("A",p,"FOCO",true,pv.poweredMask(),false,false),
                state("EXODUS","A",pv.availableShelter().name(),"NONE",false,p,0,pv.destinations(),pv.dissipator(),pv.availableShelter().name(),pv.valid(),false,false,
                        pv.availableShelter()==ConfluenceTrial.Shelter.A?7:23,50,1,34,false));
        for(int i=0;i<frames.size();i++){
            var output=new StringBuilder();
            for(var q:TrialVisualPlan.build(frames.get(i),true)){
                output.append(Integer.toHexString(q.rgb()));
                for(var point:List.of(q.a(),q.b(),q.c(),q.d()))output.append('\t').append(point.x()).append('\t').append(point.y()).append('\t').append(point.z());
                output.append('\n');
            }
            Files.writeString(out.resolve("trial-visual-"+(i+1)+".tsv"),output.toString());
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length==0)throw new AssertionError("Pass TrialPlan voxels.tsv");
        for(String row:Files.readAllLines(Path.of(args[0]))){
            String[] a=row.split("\t");if(a.length!=4)throw new AssertionError("Malformed voxel row");
            SOLID.add(cell(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])));
        }
        for(int i=0;i<4;i++){
            var p=ConfluenceTrial.target(ConfluenceTrial.Action.valueOf("PLATE_"+i));
            ok(TrialVisualPlan.PLATES[i][0]==p.x()&&TrialVisualPlan.PLATES[i][1]==p.z(),"plate mismatch");
        }
        for(String route:List.of("NONE","A","B"))for(boolean detail:new boolean[]{true,false})
            ok(!check(state("CARTOGRAPHY",route,"NONE","NONE",false,List.of(0,0,0,0),0,0,false,"NONE",false,false,false,15,7,0,0,false),detail).isEmpty(),"cartography invisible");
        for(boolean detail:new boolean[]{true,false})ok(!check(state("CARTOGRAPHY","NONE","NONE","TRAVESSIA",false,List.of(0,0,0,0),0,0,false,"NONE",false,false,false,15,7,0,0,false),detail).isEmpty(),"optional route telegraph");
        for(String route:List.of("A","B"))for(int code=0;code<256;code++){
            var p=List.of(code&3,(code>>2)&3,(code>>4)&3,(code>>6)&3);
            var pv=ConfluenceBoard.evaluate(ConfluenceTrial.Route.valueOf(route),p);
            var base=board(route,p,"NONE",false,0,false,false);
            for(int i=0;i<4;i++)for(int d=0;d<4;d++)ok(TrialVisualPlan.open(base,i,d)==((ConfluenceBoard.ports(p.get(i))&(1<<d))!=0),"port mismatch");
            for(boolean detail:new boolean[]{true,false}){
                var mesh=check(base,detail);
                ok(mesh.equals(TrialVisualPlan.build(board(route,p,"NONE",false,15,true,true),detail)),"hidden base advantage leaked");
                ok(mesh.equals(TrialVisualPlan.build(board(route,p,"FOCO",false,15,true,true),detail)),"unactivated focus leaked");
                ok(mesh.equals(TrialVisualPlan.build(board(route,p,"PERCEPCAO",false,15,true,true),detail)),"unactivated perception leaked");
                var focus=check(board(route,p,"FOCO",true,pv.poweredMask(),false,false),detail);
                ok(focus.equals(TrialVisualPlan.build(board(route,p,"FOCO",true,pv.poweredMask(),true,true),detail)),"focus leaked individual outputs");
                if(pv.poweredMask()!=0)ok(focus.size()!=mesh.size(),"focus signal depends on color alone");
                var perception=check(board(route,p,"PERCEPCAO",true,0,pv.leftPowered(),pv.rightPowered()),detail);
                ok(perception.equals(TrialVisualPlan.build(board(route,p,"PERCEPCAO",true,15,pv.leftPowered(),pv.rightPowered()),detail)),"perception leaked mask");
                if(!pv.valid()&&(pv.leftPowered()||pv.rightPowered()))ok(perception.size()!=mesh.size(),"perception signal depends on color alone");
            }
        }
        // All branches/checkpoints, selected side, pressure values, no-motion detail.
        for(String shelter:List.of("A","B"))for(int progress=0;progress<=2;progress++)for(int pressure: new int[]{0,1,8,26,59,60,61,180,220}){
            int x=shelter.equals("A")?7:23,z=progress==0?48:progress==1?54:58;
            var s=state("EXODUS","A",shelter,"NONE",false,List.of(0,1,2,3),0,2,false,shelter,true,false,false,x,z,progress,pressure,false);
            for(boolean detail:new boolean[]{true,false})ok(!check(s,detail).isEmpty(),"no physical echo or shelter telegraph");
        }
        // A warning must not signal the exit as safe, even after the second shelter.
        for(boolean detail:new boolean[]{true,false})for(String shelter:List.of("A","B")){
            int x=shelter.equals("A")?7:23;
            var warning=state("EXODUS","A",shelter,"NONE",false,List.of(0,1,2,3),0,2,false,shelter,true,false,false,x,54,2,59,false);
            var calm=state("EXODUS","A",shelter,"NONE",false,List.of(0,1,2,3),0,2,false,shelter,true,false,false,x,54,2,61,false);
            ok(TrialVisualPlan.build(warning,detail).stream().noneMatch(q->q.z()>59),"false safe exit during warning");
            ok(TrialVisualPlan.build(calm,detail).stream().anyMatch(q->q.z()>60),"missing exit marker after pressure");
        }
        // Every passable block in exodus: echo must not intersect wall, column or shelter roof.
        for(int z=40;z<63;z++)for(int x=1;x<31;x++)if(!SOLID.contains(cell(x,65,z))&&!SOLID.contains(cell(x,66,z))){
            var s=state("EXODUS","A","A","NONE",false,List.of(0,1,2,3),0,2,false,"A",true,false,false,x,z,1,30,false);
            check(s,false);
        }
        for(String phase:List.of("FAILED","CANCELLED"))ok(TrialVisualPlan.build(state(phase,"A","B","NONE",false,List.of(0,1,2,3),0,2,false,"B",true,false,false,7,48,1,25,false),true).isEmpty(),"terminal ghost");
        ok(TrialVisualPlan.build(state("EXODUS","A","B","NONE",false,List.of(0,1,2,3),0,2,false,"B",true,false,false,7,48,1,25,true),true).isEmpty(),"returning ghost");
        ok(TrialVisualPlan.build(state("EXODUS","A","B","NONE",false,List.of(0,1,2,3),0,2,false,"B",true,false,false,9999,48,1,25,false),true).isEmpty(),"out-of-bounds accepted");
        ok(TrialVisualPlan.build(state("TEAR","NONE","B","NONE",false,List.of(0,1,2,3),0,2,false,"B",true,false,false,7,48,1,25,false),true).isEmpty(),"missing route accepted");
        export(args);
        System.out.printf("TrialVisualTest: %,d checks; %,d unique quad surfaces in %d voxels; max %d detail / %d minimal quads (%d/%d vertices incl double-sided). No gameplay or FPS test.%n",assertions,CHECKED.size(),SOLID.size(),normalMax,minimalMax,normalMax*8,minimalMax*8);
    }
}
