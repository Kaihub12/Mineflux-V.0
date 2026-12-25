import br.com.mineflux.core.*;
import java.util.*;
import static br.com.mineflux.core.SnapWire.*;
import static br.com.mineflux.core.Infinity.*;

/** Headless fixture of production pure geometry against the agreed validated S2C ledger.
 * A fake logical connection, not Minecraft/NeoForge, render pixels, FPS or gameplay. */
public final class SnapFieldTest {
    static long checks;
    static void ok(boolean b,String desc){if(!b)throw new AssertionError(desc);checks++;}
    record Stroke(double a,double b,double c,double d,double e,double f,double r,int rgb,double alpha,int kind){}
    static final class Capture implements PowerField.Sink {
        final List<Stroke> strokes=new ArrayList<>();
        public void sprite(double x,double y,double z,double r,int rgb,double a,int kind,double angle){strokes.add(new Stroke(x,y,z,x,y,z,r,rgb,a,kind));}
        public void beam(double x,double y,double z,double x1,double y1,double z1,double r,int rgb,double a,int kind){strokes.add(new Stroke(x,y,z,x1,y1,z1,r,rgb,a,kind));}
    }
    static Capture field(SnapField.V h,SnapField.V aim,double age,int mask,int q,boolean reduced,boolean low){
        var c=new Capture();int n=SnapField.draw(h,aim,age,mask,q,reduced,low,c);
        ok(n==c.strokes.size()&&n<=Math.max(0,Math.min(q,low?SnapField.LOW:SnapField.MAX)),"field cap");
        double dist=Math.sqrt((aim.x()-h.x())*(aim.x()-h.x())+(aim.y()-h.y())*(aim.y()-h.y())+(aim.z()-h.z())*(aim.z()-h.z()));
        for(var s:c.strokes){
            ok(Double.isFinite(s.a)&&Double.isFinite(s.b)&&Double.isFinite(s.c)&&Double.isFinite(s.d)&&Double.isFinite(s.e)&&Double.isFinite(s.f),"vertices finite");
            ok(s.r>0&&s.r<=.30&&s.alpha>0&&s.alpha<=1,"alpha/size bounded");
            ok(s.kind==PowerField.GLOW||s.kind==PowerField.LIGHTNING,"no fake ash or fracture in ceremony");
            ok(Math.abs(s.a-h.x())<=dist+.65&&Math.abs(s.b-h.y())<=dist+.65&&Math.abs(s.c-h.z())<=dist+.65,"start near cast");
            ok(Math.abs(s.d-h.x())<=dist+.65&&Math.abs(s.e-h.y())<=dist+.65&&Math.abs(s.f-h.z())<=dist+.65,"end near cast");
        }
        return c;
    }
    static void geometry(){
        var h=new SnapField.V(-10,64,18);var aims=List.of(new SnapField.V(-8,65,25),new SnapField.V(-10,75,18),new SnapField.V(-10,53,18),new SnapField.V(-21,64,18));
        for(var target:aims)for(int spent:new int[]{0,SPACE,TIME,SPACE|TIME})for(int i=0;i<128;i++){
            double age=.25*i;int mask=ALL&~spent;
            for(int q:new int[]{0,1,3,7,22,96})for(boolean low:new boolean[]{true,false}){
                var a=field(h,target,age,mask,q,false,low);
                ok(a.strokes.equals(field(h,target,age,mask,q,false,low).strokes),"deterministic per frame");
                ok(field(h,target,age,mask,q,true,low).strokes.isEmpty(),"reduced has no world field");
                for(var s:a.strokes){
                    if((spent&SPACE)!=0)ok(s.rgb!=0x548AFF,"no spent Space lane");
                    if((spent&TIME)!=0)ok(s.rgb!=0x4DE59B,"no spent Time lane");
                }
            }
        }
        var impact=field(h,aims.getFirst(),18,ALL,3,false,false).strokes.getFirst();
        var hit=aims.getFirst(); double dx=impact.a-hit.x(),dy=impact.b-hit.y(),dz=impact.c-hit.z();
        ok(dx*dx+dy*dy+dz*dz<=.0025,"crest aligned at target at exact contact tick");
        ok(field(h,h,18,ALL,96,false,false).strokes.isEmpty(),"no invented aim at zero reach");
        ok(field(h,new SnapField.V(100,64,18),18,ALL,96,false,false).strokes.isEmpty(),"no target fabricated beyond 12");
        ok(field(h,new SnapField.V(Double.NaN,1,2),18,ALL,96,false,false).strokes.isEmpty(),"invalid anchor inert");
        for(double age:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,32,100})ok(field(h,aims.getFirst(),age,ALL,96,false,false).strokes.isEmpty(),"invalid age inert");
    }
    static void lifecycle(){
        var ledger=new SnapClientLedger();var conn=new Object();var level=new Object();
        UUID player=UUID.randomUUID(), round=UUID.randomUUID();var scope=new Key(1,player,round);
        long now=1000;
        var origin=new Point(22,53,-7);
        ledger.bind(conn,level,player,round,true,true,now);
        ok(ledger.receiveFrom(new Start(scope,origin,1,ALL),conn,level,now),"scope begin");
        ok(!ledger.receiveFrom(new Batch(scope,18,new int[]{offset(0,-1,2)}),conn,level,now),"premature packet rejected");
        Set<String> expected=new HashSet<>();
        for(int age=1;age<53;age++){
            long tick=now+age;ledger.bind(conn,level,player,round,true,true,tick);
            if(age>=18 && age<=46 && age%2==0){
                int x=-5+(age/2)%11;int y=-1+(age/11);int z=age%5;
                var message=new Batch(scope,age,new int[]{offset(x,y,z)});
                // This position originates in the accepted test fixture packet, not ceremony.
                ok(ledger.receiveFrom(message,conn,level,tick),"accepted receipt");
                expected.add((origin.x()+x)+","+(origin.y()+y)+","+(origin.z()+z));
                ok(!ledger.receiveFrom(message,conn,level,tick),"replay blocked");
            }
            if(age==47)ok(ledger.receiveFrom(new End(scope,47,false),conn,level,tick),"natural end");
            for(int budget:new int[]{0,1,12,24,96}){
                var capture=new Capture();
                int spent=ledger.draw(tick,.4,budget,(x,y,z,t,q)->{
                    ok(expected.contains(x+","+y+","+z),"receipt location must be in verified batch");
                    return SnapMotion.acceptedAsh(x,y,z,t,q,true,false,capture);
                });
                ok(spent<=budget&&spent==capture.strokes.size(),"one residual pool");
                if(age<18)ok(spent==0,"no ash before server receipts");
            }
        }
        // Abort and transitions preserve high water, with no old-world callbacks.
        var key2=new Key(2,player,round);long t=now+55;
        ledger.bind(conn,level,player,round,true,true,t);
        ok(ledger.receiveFrom(new Start(key2,origin,1,ALL),conn,level,t),"next sequence");
        ledger.bind(conn,level,player,round,true,true,t+20);
        ok(ledger.receiveFrom(new Batch(key2,20,new int[]{offset(1,2,3)}),conn,level,t+20),"proven cells before abort");
        ok(ledger.liveCount()==1,"first cell alive");
        ok(ledger.receiveFrom(new End(key2,20,true),conn,level,t+20),"abort");
        ok(ledger.liveCount()==0&&ledger.ceremony(t+20)==null,"no visuals survive abort");
        var key3=new Key(3,player,round);var anotherLevel=new Object();
        ledger.bind(conn,anotherLevel,player,round,true,true,t+21);
        ok(!ledger.receiveFrom(new Start(key3,origin,1,ALL),conn,level,t+21),"stale level identity");
        ok(ledger.receiveFrom(new Start(key3,origin,1,ALL),conn,anotherLevel,t+21),"valid new world");
        ledger.bind(conn,anotherLevel,player,round,true,false,t+42);
        ok(ledger.receiveFrom(new Batch(key3,21,new int[]{offset(1,2,3)}),conn,anotherLevel,t+42),"receipt reduced");
        ok(ledger.liveCount()==0&&ledger.draw(t+42,.5,96,(x,y,z,a,q)->{throw new AssertionError("reduced");})==0,"reduced no queue/draw");
        ledger.bind(conn,anotherLevel,player,round,true,true,t+43);
        ok(ledger.liveCount()==0,"reenable never replays missed cells");
        ledger.bind(conn,anotherLevel,player,UUID.randomUUID(),true,true,t+44);
        ok(ledger.liveCount()==0&&ledger.ceremony(t+44)==null,"round change resets");
        ok(!ledger.receiveFrom(new Start(key2,origin,1,ALL),conn,anotherLevel,t+44),"old round not resurrected");
        var newRound=UUID.randomUUID();var key4=new Key(4,player,newRound);
        ledger.bind(conn,anotherLevel,player,newRound,true,true,t+45);
        ok(ledger.receiveFrom(new Start(key4,origin,1,ALL),conn,anotherLevel,t+45),"respawn scenario begin");
        // Adapter uses temporary ineligible bind whenever actual LocalPlayer identity changes.
        ledger.bind(conn,anotherLevel,player,newRound,false,false,t+46);
        ledger.bind(conn,anotherLevel,player,newRound,true,true,t+46);
        ok(!ledger.receiveFrom(new Start(key4,origin,1,ALL),conn,anotherLevel,t+46),"clone flush retains high water");
        ok(!ledger.receiveFrom(new Batch(key4,18,new int[]{offset(1,2,3)}),conn,anotherLevel,t+63),"no previous-life batch after clone");
        ok(ledger.liveCount()==0&&ledger.ceremony(t+63)==null,"no previous-life visuals");
    }
    public static void main(String[] args){geometry();lifecycle();System.out.println("SnapFieldTest passed ("+checks+" assertions; headless geometry and S2C fixture, not gameplay)");}
}

