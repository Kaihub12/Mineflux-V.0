import br.com.mineflux.core.GuardianEncounter;
import br.com.mineflux.core.GuardianEncounter.Frame;
import br.com.mineflux.core.SanctuaryTrial.Style;
import java.util.*;

/** Black-box core rehearsals at walking speeds (real server interaction is a separate gate). */
public final class GuardianEncounterTest {
    static int checks;
    static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    static Frame f(double x,double z,boolean see,boolean crouch,boolean click){return new Frame(x,z,0,see,crouch,click);}
    enum Defect { NONE, NO_CLICK, MISS_JOINT, NO_ACK, FALSE_ACK, FALSE_LANDING, REPEAT_ORE,
        SKIP_BRACE, NEVER_CHANNEL, NO_ANCHOR, NO_REDUCTION, BLIND, SINGLE_ECHO, BAD_ANGLE, SAME_JOINT, IGNORE_FLANK, EXTERNAL }
    record Outcome(boolean won,int transits,int reductions,int stages,long ticks){}
    static Outcome play(Style s,boolean assisted,Defect bad,boolean reverseSense){
        var e=GuardianEncounter.begin(s,100,assisted);
        double px=0,pz=3;int tx=0,reduced=0,stages=0;long t=100;Set<Integer> cues=new HashSet<>();
        for(;t<9000&&!e.finished();t++){
            int ph=e.phase(),b=e.beat(),st=e.stage();
            stages=Math.max(stages,st);
            double qx=e.cueX(),qz=e.cueZ();boolean see=true,crouch=true,click=t%4==0;
            boolean transferring=(s==Style.LEAP||s==Style.ROUTE)?b==1:s==Style.REWIND&&b==2;
            if(s==Style.SENSE&&ph==2&&b==0&&reverseSense){
                int idx=(int)((t-e.phaseStarted())/38)%3;double[][] path={{3,2},{0,-3},{-3,2}};
                qx=st==1?path[idx][0]:-path[idx][1];qz=st==1?path[idx][1]:path[idx][0];
            }
            if(bad==Defect.NO_CLICK)click=false;
            if(bad==Defect.MISS_JOINT)crouch=false;
            if(bad==Defect.REPEAT_ORE&&b==1){qx=st==1?-2:-2;qz=st==1?2:-2;}
            if(bad==Defect.SKIP_BRACE)crouch=false;
            if(bad==Defect.NEVER_CHANNEL&&b==1)click=false;
            if(bad==Defect.NO_ANCHOR)crouch=false;
            if(bad==Defect.NO_REDUCTION&&b==1)click=false;
            if(bad==Defect.BLIND)see=false;
            if(bad==Defect.SINGLE_ECHO){qx=st==1?-3:-2;qz=st==1?2:-3;}
            if(bad==Defect.EXTERNAL||bad==Defect.IGNORE_FLANK&&st==2&&b>=(switch(s){case IMPACT,FRACTURE,LEAP,ROUTE,FOCUS,SENSE->2;case STRUCTURE,REWIND->4;default->3;})){qx=qz=100;}
            if(bad==Defect.SAME_JOINT&&b==1){qx=st==1?-2:2;qz=-2;}
            if(!transferring||ph!=2){double dx=qx-px,dz=qz-pz,dist=Math.hypot(dx,dz),move=Math.min(.22,dist);
                if(dist>0){px+=dx/dist*move;pz+=dz/dist*move;}}
            double bodyDist=Math.hypot(e.targetX()-px,e.targetZ()-pz);
            see&=bodyDist<=4.5;click&=see;
            ok(Math.abs(e.cueX())<=5&&Math.abs(e.cueZ())<=5,"cue bounds "+s);
            ok(Math.abs(e.targetX())<=5&&Math.abs(e.targetZ())<=5,"body bounds "+s);
            double dx=e.targetX()-px,dz=e.targetZ()-pz;float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
            if(bad==Defect.BAD_ANGLE)yaw+=30;
            int prev=e.beat();e.tick(t,new Frame(px,pz,yaw,see,crouch,click));
            if(s==Style.SUSTAIN&&prev==1&&e.beat()==2)reduced++;
            var tr=e.takeTransitRequest();
            if(tr.isPresent()){
                tx++;ok(e.takeTransitRequest().isEmpty(),"cannot dispatch twice");
                if(bad==Defect.FALSE_ACK)e.ackTransit(false);
                else if(bad!=Defect.NO_ACK){
                    e.ackTransit(true);
                    if(bad!=Defect.FALSE_LANDING){px=tr.get().x();pz=tr.get().z();}
                }
            }
        }
        ok(e.finished(),s+" hung, "+bad);
        int end=e.phase();long before=e.phaseStarted();e.tick(t+100,f(0,0,true,true,true));
        ok(end==e.phase()&&before==e.phaseStarted(),"terminal cannot restart or award twice");
        return new Outcome(e.won(),tx,reduced,stages,t-100);
    }
    static void all(){
        var negative=Map.ofEntries(Map.entry(Style.IMPACT,Defect.NO_CLICK),Map.entry(Style.FRACTURE,Defect.MISS_JOINT),
            Map.entry(Style.LEAP,Defect.NO_ACK),Map.entry(Style.ROUTE,Defect.FALSE_ACK),
            Map.entry(Style.VEIL,Defect.SKIP_BRACE),Map.entry(Style.STRUCTURE,Defect.REPEAT_ORE),
            Map.entry(Style.RESCUE,Defect.NEVER_CHANNEL),Map.entry(Style.CHOIR,Defect.NO_CLICK),
            Map.entry(Style.SUSTAIN,Defect.NO_REDUCTION),Map.entry(Style.REWIND,Defect.NO_ANCHOR),
            Map.entry(Style.FOCUS,Defect.BLIND),Map.entry(Style.SENSE,Defect.SINGLE_ECHO));
        for(Style s:Style.values()){
            for(boolean easy:new boolean[]{false,true}){
                var x=play(s,easy,Defect.NONE,false);ok(x.won&&x.stages==2,"two physical stages "+s+" "+easy);
                if(s==Style.LEAP||s==Style.ROUTE||s==Style.REWIND)ok(x.transits==2,"one traversal per stage");
                else ok(x.transits==0,"no other style teleports");
                if(s==Style.SUSTAIN)ok(x.reductions==2,"two independent real cooldown cuts");
                var n=play(s,easy,negative.get(s),false);ok(!n.won,"counterexample must not award "+s+" "+easy);
            }
        }
        for(Style s:Style.values())ok(!play(s,false,Defect.IGNORE_FLANK,false).won,"stage two's changed response required "+s);
        ok(!play(Style.IMPACT,false,Defect.BAD_ANGLE,false).won,"clipping the outer wrist does not reach the deep slit");
        ok(!play(Style.FRACTURE,false,Defect.SAME_JOINT,false).won,"one clasp hit repeatedly is not three viewpoints");
        for(Style s:new Style[]{Style.LEAP,Style.ROUTE,Style.REWIND}){
            ok(!play(s,false,Defect.FALSE_LANDING,false).won,"ack + no physical arrival cannot pass");
            ok(!play(s,false,Defect.NO_ACK,false).won,"no ack cannot advance");
        }
        ok(play(Style.SENSE,false,Defect.NONE,true).won,"three spectra may be surveyed in a different order");
        ok(!play(Style.FOCUS,false,Defect.EXTERNAL,false).won,"off-arena frame cannot win");
    }
    static void clocks(){
        for(boolean easy:new boolean[]{false,true}){
            var e=GuardianEncounter.begin(Style.FOCUS,900,easy);Frame here=f(0,0,true,true,true);
            e.tick(920,here);ok(e.phase()==1&&e.phaseEnds()-e.phaseStarted()==(easy?88:44),"telegraph");
            e.tick(e.phaseEnds(),here);long open=e.phaseStarted();ok(e.phase()==2&&e.phaseEnds()-open==(easy?800:400),"response");
            Frame on=f(e.cueX(),e.cueZ(),true,false,false);for(int i=0;i<25;i++)e.tick(open+1,on);
            ok(e.beat()==0,"same tick cannot accumulate gaze");
            for(int i=2;i<=11;i++)e.tick(open+i,on);
            e.tick(open+12,f(on.x(),on.z(),false,false,false));ok(e.beat()==0,"LOS interrupts dwell");
            for(int i=13;i<=23;i++)e.tick(open+i,on);
            e.tick(open+25,on);ok(e.beat()==0,"missed ticks reset gaze");
            e.tick(open+26,f(Double.NaN,0,true,true,true));ok(e.beat()==0,"reject nonfinite");
            e.ackTransit(true);ok(e.beat()==0&&e.takeTransitRequest().isEmpty(),"stray acknowledgement inert");
        }
    }
    public static void main(String[] args){all();clocks();System.out.println("GUARDIAN_ENCOUNTERS_OK: 12 solo branches x 2 modes x two stages, negative per branch, clock/ack/bounds ("+checks+" checks; includes tick invariants)");}
}

