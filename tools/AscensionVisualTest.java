import br.com.mineflux.client.guardian.*;
import br.com.mineflux.client.guardian.AscensionSilhouette.State;
import br.com.mineflux.core.ascension.AscensionEncounter.*;
import java.util.*;
import static br.com.mineflux.client.guardian.AscensionSilhouette.*;
public class AscensionVisualTest {
    static int samples,runs;
    static final Set<Guard> seen=EnumSet.noneOf(Guard.class);
    static final Set<String> witnessed=new TreeSet<>();
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static int rig(Guard g){return g==null?5:switch(g){case BULWARK->0;case LOCK->1;case MIRROR->2;case HUNT->3;case TRACK->5;};}
    static State actual(Snapshot s){
        int ph=switch(s.phase()){case PACT->0;case TELEGRAPH->1;case OPEN->2;case ESCAPE->3;case COMPLETE->4;case FAILED,CANCELLED->5;};
        return state(6,6,0,rig(s.guard()),ph,s.seals()+1,s.reading()?2:1);
    }
    static void check(AscensionEncounterTest.Run r){
        var s=r.g.view();
        State expect=switch(s.phase()){
            case PACT,FAILED,CANCELLED->State.STOWED;
            case TELEGRAPH->State.BRACED;
            case OPEN->s.reading()?State.READ:State.BRACED;
            case ESCAPE->State.WITHDRAWN;case COMPLETE->State.ACKNOWLEDGED;
        };
        ok(actual(s)==expect);
        if(s.guard()!=null)seen.add(s.guard());
        witnessed.add((s.seals()+1)+":"+expect);
        samples++;
    }
    static void realRuns(){
        for(Route route:Route.values())for(int ix=-1;ix<Technique.values().length;ix++){
            var t=ix<0?null:Technique.values()[ix];
            if(t==Technique.RUPTURE&&route==Route.BREACH||t==Technique.LEGION&&route!=Route.RELAY)continue;
            var r=new AscensionEncounterTest.Run(t==null?0:t.mask,63);
            check(r);r.choose(route);check(r);boolean used=false;
            for(int i=0;i<3;i++){
                r.open();check(r);
                if(!used&&t!=null&&r.g.view().guard()!=t.response){
                    r.prepare(t);check(r);used=true;
                }
                r.read();check(r);r.seal();check(r);
            }
            if(t==Technique.RUPTURE){ok(r.g.view().pledge()==route&&r.g.view().activeExit()==Route.BREACH);}
            ok(actual(r.g.view())==State.WITHDRAWN);r.finish();check(r);runs++;
        }
        ok(seen.size()==5&&witnessed.contains("3:READ")&&witnessed.contains("4:ACKNOWLEDGED"));
    }
    static void renderBounds(){
        double maxFootprint=0;
        for(int rig:new int[]{0,1,2,3,5}){
            String[] trace=new String[2];
            for(int k=0;k<2;k++){
                State s=k==0?State.BRACED:State.READ;StringBuilder encoded=new StringBuilder();
                int changed=0;
                for(var part:GuardianGeometry.parts(rig)){
                    var a=angles(s,rig,part.name(),1f);float ax=a.x(),ay=a.y(),az=a.z();
                    if(ax!=0||ay!=0||az!=0){changed++;encoded.append(part.name()).append(':').append(a);}
                    if(Set.of("feet","legs","lower","base").contains(part.name()))ok(ax==0&&ay==0&&az==0);
                    for(var b:part.boxes())for(int l=0;l<8;l++){
                        double x=b.x()+((l&1)!=0?b.w():0),y=b.y()+((l&2)!=0?b.h():0),z=b.z()+((l&4)!=0?b.d():0);
                        // ModelPart uses rotationZYX(z,y,x), then translates by the pivot.
                        double Y=y*Math.cos(ax)-z*Math.sin(ax),Z=y*Math.sin(ax)+z*Math.cos(ax),
                               X=x*Math.cos(ay)+Z*Math.sin(ay),Z2=-x*Math.sin(ay)+Z*Math.cos(ay);
                        double xp=part.x()+X*Math.cos(az)-Y*Math.sin(az),yp=part.y()+X*Math.sin(az)+Y*Math.cos(az),zp=part.z()+Z2;
                        double width=Math.max(Math.abs(xp),Math.abs(zp));maxFootprint=Math.max(width,maxFootprint);
                        // Expanded small animation envelope only; collider is unchanged (not a physics test).
                        if(!(width<=10&&yp>=-18.4&&yp<=24.01))throw new AssertionError(rig+"/"+part.name()+" "+xp+" "+yp+" "+zp);
                    }
                }
                ok(changed>=3);trace[k]=encoded.toString();
            }
            ok(!trace[0].equals(trace[1]));
        }
        System.out.printf(Locale.ROOT,"5 original defense rigs: static corners max |x/z|=%.3f model units, feet planted%n",maxFootprint);
    }
    static void boundaries(){
        for(int rig=0;rig<6;rig++)for(int beat=0;beat<8;beat++)for(int stage=1;stage<=2;stage++)for(int i=-5;i<=5;i++)
            ok(state(i,-i,beat,rig,2,stage,2)==State.LEGACY);
        for(double x:new double[]{0,5,5.999,Double.NaN,Double.POSITIVE_INFINITY}){
            ok(state(6,x,0,0,1,1,1)==State.LEGACY);ok(state(x,6,0,0,1,1,1)==State.LEGACY);
        }
        ok(state(6,6,0,4,2,2,2)==State.LEGACY&&state(6,6,3,4,2,2,2)==State.LEGACY);
        ok(state(6,6,0,0,1,4,1)==State.LEGACY&&state(6,6,0,1,3,3,2)==State.LEGACY);
        ok(state(6,6,0,1,2,3,2)==State.READ&&state(6,6,0,1,2,3,1)==State.BRACED);
        ok(moving(true,false,195)&&!moving(false,false,0)&&!moving(true,true,0)&&!moving(true,false,197));
        ok(!moving(true,false,Double.NaN));
        for(int t=0;t<=600;t++){
            ok(settle(State.BRACED,1,t,false)==1f);
            ok(settle(State.READ,2,t,true)==1f);
            ok(settle(State.BRACED,1,t,true)>=.82f&&settle(State.BRACED,1,t,true)<=1f);
        }
        var stamps=new HashSet<Set<Integer>>();
        for(Route route:Route.values()){
            var pixels=new HashSet<Integer>();
            for(int j=0;j<AscensionPactGlyph.count(route);j++){
                var b=AscensionPactGlyph.band(route,j);
                ok(b.x0()>=-12&&b.z0()>=-12&&b.x1()<=12&&b.z1()<=12&&b.x1()>b.x0()&&b.z1()>b.z0());
                for(int x=b.x0();x<b.x1();x++)for(int z=b.z0();z<b.z1();z++)ok(pixels.add(x+32*z));
            }
            ok(pixels.size()>60&&stamps.add(pixels));
        }
    }
    public static void main(String[] args){
        realRuns();boundaries();renderBounds();
        System.out.println("PASS: "+runs+" route/technique scenarios, "+samples+" snapshot checkpoints; "+seen+"; "+witnessed);
    }
}
