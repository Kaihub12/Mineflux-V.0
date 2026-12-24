import br.com.mineflux.core.trial.ConfluenceTrial;
import br.com.mineflux.core.trial.ConfluenceBoard;
import br.com.mineflux.core.trial.ConfluenceTrial.*;
import java.nio.file.*;
import java.util.*;

/** Independent acceptance driver. Uses authored TSV to derive real walkable routes, not production navigation,
 * tests a complete strategy per style and branch plus invalid/pressure/terminal controls. Pure core, not gameplay. */
public final class TrialCounterexampleTest {
    record P(int x,int z){}
    private static final P ENTRY=new P(15,4), ANCHOR_POINT=new P(15,23), CONFIRM_POINT=new P(15,41), EXIT_POINT=new P(15,60);
    private static final P[] PLATE={new P(7,31),new P(23,31),new P(7,37),new P(23,37)};
    private static final Action[] TURN={Action.PLATE_0,Action.PLATE_1,Action.PLATE_2,Action.PLATE_3};
    // Independent hand-derived configurations of the four T-pieces; same goal for either arrival branch.
    private static final int[] SOLVE_A={3,1,0,1},SOLVE_B={3,1,3,0};
    private static Set<P> floor;
    private static int assertions,wins,styleUses,resets,negative,walked;
    private static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    private static Set<P> walkable(Path file)throws Exception{
        Set<String> blocks=new HashSet<>();for(String l:Files.readAllLines(file)){
            if(l.isBlank()||l.startsWith("#"))continue;var s=l.split("\\t",4);
            check(s.length==4,"four coordinates/state columns");
            check(blocks.add(s[0]+","+s[1]+","+s[2]),"duplicate authored block");
        }
        Set<P> ret=new HashSet<>();for(int x=0;x<32;x++)for(int z=0;z<64;z++)if(blocks.contains(x+",64,"+z)&&!blocks.contains(x+",65,"+z)&&!blocks.contains(x+",66,"+z))ret.add(new P(x,z));
        return ret;
    }
    private static List<P> route(P a,P b){return route(a,b,Set.of());}
    private static List<P> route(P a,P b,Set<P> banned){
        check(floor.contains(a)&&floor.contains(b),"waypoint not on walkable floor: "+a+" -> "+b);
        ArrayDeque<P> q=new ArrayDeque<>();Map<P,P> parent=new HashMap<>();q.add(a);parent.put(a,a);
        while(!q.isEmpty()&&!parent.containsKey(b)){
            P p=q.remove();for(P n:List.of(new P(p.x+1,p.z),new P(p.x-1,p.z),new P(p.x,p.z+1),new P(p.x,p.z-1)))if(floor.contains(n)&&!banned.contains(n)&&!parent.containsKey(n)){parent.put(n,p);q.add(n);}
        }
        check(parent.containsKey(b),"no four-connected route "+a+" -> "+b);
        var steps=new ArrayList<P>();while(!b.equals(a)){steps.add(b);b=parent.get(b);}Collections.reverse(steps);return steps;
    }
    private static class Driver {
        final ConfluenceTrial t; final Style style; final int pace; P p=ENTRY;
        Driver(Style style,int pace){this.style=style;this.pace=pace;t=new ConfluenceTrial(style);observe(ENTRY);}
        String context(){return style+" "+p+" "+t.snapshot();}
        Result observe(P n){
            check(floor.contains(n),"driver tried void/obstruction "+n);Result r=t.tick(n.x,n.z);p=n;
            if(r==Result.RESET){resets++;var reset=t.snapshot().checkpoint();p=new P(reset.x(),reset.z());}
            check(r!=Result.FAIL,"unexpected timeout "+context());return r;
        }
        void go(P n){go(n,Set.of());}
        void go(P n,Set<P> banned){for(P v:route(p,n,banned)){if(t.snapshot().phase()==Phase.COMPLETE)return;check(observe(v)!=Result.RESET,"route unexpectedly exceeded pressure budget "+context());walked++;for(int j=1;j<pace&&t.snapshot().phase()!=Phase.COMPLETE;j++)check(observe(p)!=Result.RESET,"route dwell exposed by pressure "+context());}}
        void dwell(int ticks){for(int i=0;i<ticks&&t.snapshot().phase()!=Phase.COMPLETE;i++)check(observe(p)!=Result.RESET,"unexpected pressure reset while waiting "+context());}
        Result act(Action a){return t.act(a,p.x,p.z);}
        void ok(Action a){Result r=act(a);check(r==Result.ACCEPTED||r==Result.COMPLETE,"valid action rejected: "+a+" result="+r+" "+context());}
        void no(Action a){var before=t.snapshot();check(act(a)==Result.REJECTED,"invalid action accepted: "+a+" "+context());
            var after=t.snapshot();check(before.phase()==after.phase()&&before.progress()==after.progress()&&before.plates().equals(after.plates()),"invalid action changed objective");negative++;}
        void style(Action a){
            int before=t.snapshot().ticks();Result r=t.actStyle(a,p.x,p.z);
            check(r==Result.ACCEPTED||r==Result.RESET,"legitimate specialization unusable: "+a+" / "+r+" "+context());
            if(r==Result.RESET){resets++;var q=t.snapshot().checkpoint();p=new P(q.x(),q.z());}
            check(t.snapshot().styleUsed(),"style not consumed "+context());check(t.snapshot().ticks()>=before,"time reversed by specialization");styleUses++;
            check(t.actStyle(a,p.x,p.z)==Result.REJECTED,"same specialization accepted twice");negative++;
        }
    }
    private static boolean oneOf(Style s,Style... a){return Arrays.asList(a).contains(s);}
    private static void cartography(Driver d,boolean a,boolean useStyle){
        // Deliberate split: walk to a branch's unique witness, not simply click the nearest marker.
        var mark=a?Action.MARK_A:Action.MARK_B;P marker=new P(a?7:23,16),pass=new P(a?7:23,11);
        if(useStyle&&oneOf(d.style,Style.SALTO,Style.TRAVESSIA)){
            Set<P> banned=new HashSet<>();for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)banned.add(new P(pass.x+x,pass.z+z));
            if(d.style==Style.TRAVESSIA)d.go(new P(a?10:20,13),banned);
            d.go(marker,banned);d.no(mark);d.style(mark); // alternate really skips a compulsory witness
        }else {d.go(pass);d.go(marker);d.ok(mark);}
        d.go(ANCHOR_POINT);d.ok(Action.ANCHOR);
        check(d.t.snapshot().phase()==Phase.TEAR,"cartography did not lead to independent network");
        check(d.t.snapshot().route()==(a?Route.A:Route.B),"incorrect committed branch");
    }
    private static void tear(Driver d,boolean a,boolean useStyle){
        boolean rotateStyle=useStyle&&oneOf(d.style,Style.IMPACTO,Style.FRATURA,Style.VEU,Style.ESTRUTURA);
        if(rotateStyle){d.go(PLATE[0]);d.style(TURN[0]);
            var expected=switch(d.style){case IMPACTO->List.of(1,0,1,0);case FRATURA->List.of(1,1,0,0);case VEU->List.of(2,0,0,0);case ESTRUTURA->List.of(1,0,0,3);default->throw new AssertionError();};
            check(d.t.snapshot().plates().equals(expected),"non-distinct rotation intervention "+d.style);
        }
        if(useStyle&&oneOf(d.style,Style.FOCO,Style.PERCEPCAO)){
            d.go(CONFIRM_POINT);check(!d.t.snapshot().preview().valid(),"default puzzle unexpectedly solved");d.style(Action.CONFIRM);
            check(d.t.snapshot().phase()==Phase.TEAR&&!d.t.snapshot().preview().valid(),"hint bypassed the puzzle");d.dwell(1);d.no(Action.CONFIRM);
        }
        var goal=a?SOLVE_A:SOLVE_B;
        // Different visitation order from author: 2,0,1,3. Count observed orientation, not hidden core state.
        for(int n:new int[]{2,0,1,3}){
            d.go(PLATE[n]);int nturn=0;
            while(d.t.snapshot().plates().get(n)!=goal[n]){d.ok(TURN[n]);d.dwell(2);check(++nturn<=3,"plate rotation failed to cycle");}
        }
        check(d.t.snapshot().plates().equals(Arrays.stream(goal).boxed().toList()),"configuration drift");
        check(d.t.snapshot().preview().valid(),"physically independent T-junction network rejected");
        d.go(CONFIRM_POINT);
        d.dwell(1);d.ok(Action.CONFIRM);check(d.t.snapshot().phase()==Phase.EXODUS,"network did not unlock a different motor challenge");
        check(d.t.snapshot().shelter()==(a?Shelter.A:Shelter.B),"chosen network failed to direct the echo");
    }
    private static void coveredWave(Driver d){
        // The next wave must elapse at an actual shelter with actor + echo; then the clock proceeds.
        int left=d.t.snapshot().pressureTicks();int before=d.t.snapshot().resets();
        d.dwell(left+1);check(d.t.snapshot().resets()==before&&d.t.snapshot().pressureTicks()>140,"covered wave did not leave a new traversal window");
    }
    private static void exodus(Driver d,boolean a,boolean useStyle){
        Action first=a?Action.SHELTER_A1:Action.SHELTER_B1,second=a?Action.SHELTER_A2:Action.SHELTER_B2;
        P p1=new P(a?7:23,49),p2=new P(a?7:23,55);
        d.go(p1);
        if(useStyle&&oneOf(d.style,Style.RESGATE,Style.CONDUCAO,Style.SUSTENTACAO)){
            int prior=d.t.snapshot().pressureTicks();d.style(first);
            if(d.style==Style.RESGATE)check(d.t.snapshot().echo().x()==p1.x&&d.t.snapshot().echo().z()==p1.z,"rescue did not reposition verified echo");
            if(d.style==Style.SUSTENTACAO)check(d.t.snapshot().pressureTicks()==prior+40,"sustain changed no pressure window");
        }
        d.dwell(12);check(d.t.snapshot().progress()>=1,"echo failed to establish first shelter");
        coveredWave(d);
        if(useStyle&&d.style==Style.RECOMPOSICAO){
            // Recompose the secured first shelter from an exposed neighboring point, not a new checkpoint.
            d.go(new P(p2.x,p2.z-2));d.style(second);d.observe(d.p);
            check(d.t.snapshot().progress()==1,"recomposition changed secured checkpoints");
        }
        d.go(p2);d.dwell(12);check(d.t.snapshot().progress()==2,"echo failed to establish second shelter");
        // Slow walkers can wait for the next safe interval instead of having to sprint several steps.
        if(d.t.snapshot().pressureTicks()<=route(d.p,EXIT_POINT).size()*d.pace+12)coveredWave(d);
        d.go(EXIT_POINT);d.dwell(12);check(d.t.snapshot().phase()==Phase.COMPLETE,"exit without click didn't finish");
        int progress=d.t.snapshot().progress();int ticks=d.t.snapshot().ticks();
        d.no(Action.EXIT);check(d.t.tick(d.p.x,d.p.z)==Result.REJECTED&&d.t.snapshot().progress()==progress&&d.t.snapshot().ticks()==ticks,"terminal replay changed result");wins++;
    }
    private static void paths(){for(Style s:Style.values())for(boolean a:new boolean[]{true,false}){
        var d=new Driver(s,a?5:8);cartography(d,a,true);tear(d,!a,true);exodus(d,!a,true);
        check(s==Style.NONE||d.t.snapshot().styleUsed(),"specialization never mattered "+s);System.out.println("TRIAL_INDEPENDENT_PATH "+s+" entry="+(a?"A":"B")+" network="+(!a?"A":"B")+" pace="+d.pace+" ticks="+d.t.snapshot().ticks());
    }}
    private static void controls(){
        for(boolean a:new boolean[]{true,false}){
            var d=new Driver(Style.NONE,5);d.no(Action.EXIT);d.no(Action.CONFIRM);d.no(Action.ANCHOR);d.no(Action.PLATE_0);
            var phase=d.t.snapshot().phase();d.dwell(30);check(d.t.snapshot().phase()==phase,"idle awarded a phase");negative++;
            cartography(d,a,false);d.go(CONFIRM_POINT);d.no(Action.CONFIRM);d.no(Action.EXIT);d.no(Action.ANCHOR);
            tear(d,a,false);d.go(new P(a?23:7,49));d.no(a?Action.SHELTER_B1:Action.SHELTER_A1);
            d.dwell(12);check(d.t.snapshot().progress()==0,"wrong shelter credited");d.no(Action.EXIT);
            int t=d.t.snapshot().ticks();boolean reset=false;
            for(int i=0;i<180;i++){if(d.observe(d.p)==Result.RESET){reset=true;break;}}
            check(reset,"unprotected delay never triggered pressure setback");check(d.t.snapshot().ticks()>t,"pressure rewound timer");
            check(d.t.snapshot().phase()==Phase.EXODUS&&d.t.snapshot().progress()==0,"setback fabricated shelter progress");negative++;
            exodus(d,a,false);
        }
    }
    private static void hostile(){
        var t=new ConfluenceTrial(Style.NONE);check(t.tick(15,4)==Result.ACCEPTED,"initial floor");
        check(t.act(Action.MARK_A,7,16)==Result.REJECTED,"forged future actor position accepted");negative++;
        check(t.tick(7,16)==Result.FAIL&&t.snapshot().phase()==Phase.FAILED,"teleported marker earned a witness");negative++;
        check(t.tick(15,4)==Result.REJECTED&&t.act(Action.ANCHOR,15,23)==Result.REJECTED,"failed terminal reopened");negative++;
        var air=new Driver(Style.NONE,5);air.go(new P(7,11));air.go(new P(7,16));
        check(air.t.tick(7,16,false)==Result.ACCEPTED&&air.t.act(Action.MARK_A,7,16)==Result.REJECTED,"airborne actor activated marker");negative++;
        air.observe(air.p);air.ok(Action.MARK_A);air.go(ANCHOR_POINT);air.ok(Action.ANCHOR);
        air.go(PLATE[0]);air.ok(TURN[0]);air.no(TURN[0]); // same observation replay
        air.t.cancel();check(air.t.snapshot().phase()==Phase.CANCELLED&&air.t.tick(7,31)==Result.REJECTED,"cancel not terminal");negative++;
        var idle=new ConfluenceTrial(Style.NONE);Result action=Result.ACCEPTED;
        for(int i=0;i<1800;i++)action=idle.tick(15,4);
        check(action==Result.FAIL&&idle.snapshot().phase()==Phase.FAILED,"no finite inactivity limit");negative++;
        for(boolean a:new boolean[]{true,false}){
            var d=new Driver(Style.NONE,5);cartography(d,a,false);tear(d,a,false);
            var trial=d.t;int errors=0;Result r=Result.ACCEPTED;
            for(int i=0;i<900&&r!=Result.FAIL;i++){
                r=trial.tick(15,41);if(r==Result.RESET)errors++;
            }
            check(errors==3&&r==Result.FAIL&&trial.snapshot().phase()==Phase.FAILED,"pressure exhaustion gives unlimited retries");negative++;
        }
    }
    private static void independentBoard(){
        // Oracle uses a graph traversal over explicit cardinal ports and no production link/port helper.
        int legal=0;for(Route route:List.of(Route.A,Route.B))for(int bits=0;bits<256;bits++){
            int[] o={bits%4,bits/4%4,bits/16%4,bits/64};boolean[][] ports=new boolean[4][4];
            for(int i=0;i<4;i++)for(int side=0;side<4;side++)ports[i][side]=side!=o[i];
            int start=route==Route.A?0:1,mask=0;ArrayDeque<Integer> q=new ArrayDeque<>();if(ports[start][0]){q.add(start);mask|=1<<start;}
            while(!q.isEmpty()){
                int v=q.remove();int col=v%2,row=v/2;
                int[] adj={row==1?v-2:-1,col==0?v+1:-1,row==0?v+2:-1,col==1?v-1:-1};
                for(int d=0;d<4;d++){int u=adj[d];if(u>=0&&(mask&(1<<u))==0&&ports[v][d]&&ports[u][(d+2)%4]){mask|=1<<u;q.add(u);}}
            }
            boolean left=(mask&4)!=0&&ports[2][2],right=(mask&8)!=0&&ports[3][2];
            boolean sink=((mask&1)!=0&&ports[0][3])||((mask&2)!=0&&ports[1][1]);
            boolean aa=(mask&4)!=0&&ports[2][3],bb=(mask&8)!=0&&ports[3][1];
            var shelter=aa==bb?Shelter.NONE:aa?Shelter.A:Shelter.B;boolean valid=left&&right&&!sink&&aa!=bb;
            var actual=ConfluenceBoard.evaluate(route,Arrays.stream(o).boxed().toList());
            check(actual.poweredMask()==mask&&actual.leftPowered()==left&&actual.rightPowered()==right&&actual.dissipator()==sink&&actual.availableShelter()==shelter&&actual.valid()==valid&&actual.destinations()==(left?1:0)+(right?1:0),"Tear oracle mismatch: "+route+" / "+Arrays.toString(o));
            if(valid)legal++;
        }
        check(legal>=4,"not enough distinct valid branch/shelter combinations");System.out.println("TRIAL_INDEPENDENT_BOARD 512 arrangements; legal="+legal);
    }
    public static void main(String[] args)throws Exception{
        floor=walkable(Path.of(args[0]));check(floor.size()>700,"unexpectedly tiny world");independentBoard();paths();controls();hostile();
        check(wins==28&&styleUses==24,"expected 26 style/branch + 2 recovery routes, 24 actual specializations");
        System.out.println("TRIAL_INDEPENDENT_OK wins="+wins+" specializationUses="+styleUses+" negatives="+negative+" resets="+resets+" walkedCells="+walked+" assertions="+assertions);
    }
}
