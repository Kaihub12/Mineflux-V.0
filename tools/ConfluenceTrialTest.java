import br.com.mineflux.core.trial.ConfluenceBoard;
import br.com.mineflux.core.trial.ConfluenceTrial;
import java.util.*;
import java.nio.file.*;
import static br.com.mineflux.core.trial.ConfluenceTrial.*;

/** Pure rules and deterministic walks, not Minecraft collision/gameplay/FPS. */
public final class ConfluenceTrialTest {
    private static int checks;
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    private static void eq(Object actual, Object expected, String label) {
        check(Objects.equals(actual, expected), label + " expected=" + expected + ", actual=" + actual);
    }
    private static final int[] A = {3,1,0,1}, B = {3,1,3,0};
    private static final int TICKS_PER_CELL = 5;
    private static final Set<Point> WALKABLE = new HashSet<>();
    private static final Action[] PLATES = {Action.PLATE_0,Action.PLATE_1,Action.PLATE_2,Action.PLATE_3};

    private static final class Driver {
        final ConfluenceTrial trial;
        Point point = START;
        Driver(Style style) { trial = new ConfluenceTrial(style); step(); }
        Snapshot s() { return trial.snapshot(); }
        Result step() {
            int before = s().ticks();
            Result r = trial.tick(point.x(),point.z());
            if (r != Result.REJECTED) {
                eq(s().ticks(), before+1, "monotonic ticks");
                check(s().resets() <= MAX_RESETS+1, "bounded resets");
                check(s().progress() >=0 && s().progress() <=2, "progress range");
                check(s().plates().stream().allMatch(v->v>=0&&v<=3), "orientation range");
                if (s().phase()==Phase.COMPLETE) eq(s().progress(),2,"completion requires both shelters");
            }
            return r;
        }
        void walk(Point p) {
            for(Point next:path(point,p)) {
                // 0.2 cells/tick, close to normal walking; not an integer-cell teleport per tick.
                waitTicks(TICKS_PER_CELL-1);
                if(terminal())return;
                point=next;
                Result r=step();
                if (r==Result.COMPLETE) return;
                eq(r,Result.ACCEPTED,"walking " + point);
            }
        }
        void waitSafeFor(Point next) {
            // If current window cannot fit a planned leg and echo catch-up, hold both
            // in their already secured shelter until the wave passes.
            if(s().pressureTicks() <= path(point,next).size()*TICKS_PER_CELL+ECHO_LAG+3)
                waitTicks(s().pressureTicks()+1);
        }
        void at(Action a) { walk(target(a)); if (!terminal()) eq(step(),Result.ACCEPTED,"stand for action"); }
        boolean terminal() { Phase p=s().phase(); return p==Phase.COMPLETE||p==Phase.FAILED||p==Phase.CANCELLED; }
        Result action(Action a) { return trial.act(a,point.x(),point.z()); }
        Result style(Action a) { return trial.actStyle(a,point.x(),point.z()); }
        void waitTicks(int n) {
            for(int i=0;i<n&&!terminal();i++) {
                Result r=step();
                check(r==Result.ACCEPTED||r==Result.COMPLETE, "wait without reset or fail " + r);
            }
        }
        void returnCheckpoint() {
            point=s().checkpoint();
            eq(step(),Result.ACCEPTED,"checkpoint return");
        }
        void cartography(Route route, boolean use) {
            Action mark=route==Route.A?Action.MARK_A:Action.MARK_B;
            if (use && s().style()==Style.TRAVESSIA) {
                walk(route==Route.A?ALTERNATE_A:ALTERNATE_B);
                at(mark);
                eq(style(mark),Result.ACCEPTED,"alternate marked");
                check(s().styleUsed(),"alternate paid");
            } else if (use && s().style()==Style.SALTO) {
                at(mark);
                eq(style(mark),Result.ACCEPTED,"visible marker shortcut");
                check(s().styleUsed(),"salto paid");
            } else {
                walk(route==Route.A?APPROACH_A:APPROACH_B); at(mark);
                eq(action(mark),Result.ACCEPTED,"mark");
            }
            eq(s().route(),route,"selected route");
            at(Action.ANCHOR); eq(action(Action.ANCHOR),Result.ACCEPTED,"anchor");
            eq(s().phase(),Phase.TEAR,"tear");
        }
        void tear(Shelter shelter, boolean use) {
            if (use && EnumSet.of(Style.IMPACTO,Style.FRATURA,Style.VEU,Style.ESTRUTURA).contains(s().style())) {
                at(Action.PLATE_0); eq(style(Action.PLATE_0),Result.ACCEPTED,"style rotate");
                List<Integer> expected=switch(s().style()) {
                    case IMPACTO -> List.of(1,0,1,0);
                    case FRATURA -> List.of(1,1,0,0);
                    case VEU -> List.of(2,0,0,0);
                    case ESTRUTURA -> List.of(1,0,0,3);
                    default -> throw new AssertionError();
                };
                eq(s().plates(),expected,"different geometry for each style");
                eq(style(Action.PLATE_0),Result.REJECTED,"same-tick and one-use");
            } else if(use && EnumSet.of(Style.FOCO,Style.PERCEPCAO).contains(s().style())) {
                at(Action.CONFIRM); eq(style(Action.CONFIRM),Result.ACCEPTED,"display hint");
                eq(s().phase(),Phase.TEAR,"hint doesn't solve");
                eq(s().plates(),List.of(0,0,0,0),"hint doesn't rotate");
            }
            int[] solution=shelter==Shelter.A?A:B;
            for (int i=0;i<4;i++) {
                while(s().plates().get(i)!=solution[i]){
                    at(PLATES[i]);eq(action(PLATES[i]),Result.ACCEPTED,"rotate tile");
                    List<Integer> after=s().plates();
                    eq(action(PLATES[i]),Result.REJECTED,"same tick replay");
                    eq(after,s().plates(),"replay preserved board");
                }
            }
            check(s().preview().valid(),"solution valid");
            eq(s().preview().availableShelter(),shelter,"solution destination");
            at(Action.CONFIRM); eq(action(Action.CONFIRM),Result.ACCEPTED,"confirm");
            eq(s().phase(),Phase.EXODUS,"exodus");
            eq(s().shelter(),shelter,"connected shelter");
        }
        void exodus(boolean use) {
            Shelter sh=s().shelter();
            Action first=sh==Shelter.A?Action.SHELTER_A1:Action.SHELTER_B1;
            Action second=sh==Shelter.A?Action.SHELTER_A2:Action.SHELTER_B2;
            Point f=target(first);
            if(use&&s().style()==Style.RESGATE) {
                walk(new Point(f.x(),f.z()-2));waitTicks(ECHO_LAG+1);walk(f);
                check(s().echo().z()<f.z(),"echo trailing");
                eq(style(first),Result.ACCEPTED,"resgate");
                eq(s().echo(),point,"resgate only at current safe relay");
            } else if(use&&s().style()==Style.CONDUCAO) {
                walk(new Point(f.x(),f.z()-3)); waitTicks(ECHO_LAG+1);
                eq(style(first),Result.ACCEPTED,"conducao activated on nearby relay");
                walk(f);
            } else {
                walk(f);
                if(use&&s().style()==Style.SUSTENTACAO) {
                    int old=s().pressureTicks(),time=s().ticks();
                    eq(style(first),Result.ACCEPTED,"sustain");
                    eq(s().pressureTicks(),old+40,"one additional window");
                    eq(s().ticks(),time,"no roll back clock");
                }
            }
            waitTicks(ECHO_LAG+2);eq(s().progress(),1,"first shelter AND echo");
            waitSafeFor(target(second));
            if(use&&s().style()==Style.RECOMPOSICAO) {
                Point secondTarget=target(second);
                walk(new Point(secondTarget.x(), secondTarget.z()-2));
                eq(s().progress(),1,"echo cannot instantly follow");
                Point checkpoint=s().checkpoint();int time=s().ticks(),r=s().resets();
                eq(style(second),Result.RESET,"recomposicao");
                eq(s().checkpoint(),checkpoint,"only secured checkpoint");
                eq(s().ticks(),time,"no clock rollback");eq(s().resets(),r,"one intervention not pressure fail");
                returnCheckpoint();
            }
            waitSafeFor(target(second));
            walk(target(second)); waitTicks(ECHO_LAG+2);
            eq(s().progress(),2,"second shelter AND echo");
            waitSafeFor(target(Action.EXIT));
            walk(target(Action.EXIT)); waitTicks(ECHO_LAG+2);
            eq(s().phase(),Phase.COMPLETE,"exit with echo");
            Snapshot end=s();
            eq(step(),Result.REJECTED,"terminal tick immutable");
            eq(action(Action.EXIT),Result.REJECTED,"terminal click");
            trial.cancel(); eq(s(),end,"terminal state preserved");
        }
    }

    public static void main(String[] args) throws Exception {
        Path layout = Path.of(args.length==0 ? "src/main/resources/data/mineflux/trial/voxels.tsv" : args[0]);
        loadWalkable(layout);
        int boardCases=0, walks=0, styleUses=0;
        // Independent graph BFS; enumerates all 256 configurations for both inputs and no input.
        for(Route route:Route.values()) {
            int validA=0,validB=0;
            for (int i=0;i<256;i++) {
                List<Integer> plate=List.of(i&3,(i>>2)&3,(i>>4)&3,(i>>6)&3);
                Preview p=ConfluenceBoard.evaluate(route,plate),independent=reference(route,plate);
                eq(p,independent,"enumerated board "+route+" "+plate);
                if(p.valid()) { if(p.availableShelter()==Shelter.A)validA++;else validB++; }
                boardCases++;
            }
            if(route==Route.NONE)eq(validA+validB,0,"no input invalid");
            else check(validA>=2&&validB>=2,"both genuine shelter choices");
        }
        for(Style style:Style.values()) for(Route route:List.of(Route.A,Route.B))
            for(Shelter shelter:List.of(Shelter.A,Shelter.B)) {
                Driver neutral=new Driver(style);
                neutral.cartography(route,false);neutral.tear(shelter,false);neutral.exodus(false);
                check(!neutral.s().styleUsed(),"style optional");
                eq(neutral.s().resets(),0,"normal-speed solution without forced reset");
                walks++;
                if(style!=Style.NONE) {
                    Driver used=new Driver(style);
                    used.cartography(route,true);used.tear(shelter,true);used.exodus(true);
                    check(used.s().styleUsed(),"exact equipped intervention used "+style);
                    eq(used.s().resets(),0,"normal-speed style solution without forced reset");
                    styleUses++;walks++;
                }
            }

        negativeCases();
        System.out.println("ConfluenceTrial PASS: " + checks + " assertions; "
                + boardCases+" exhaustive board evaluations; "+walks+" complete walks ("
                +styleUses+" optional style interventions); no real Minecraft/render.");
    }

    private static void loadWalkable(Path layout) throws Exception {
        Set<String> blocks=new HashSet<>();
        for(String line:Files.readAllLines(layout)) {
            String[] p=line.split("\t");blocks.add(p[0]+","+p[1]+","+p[2]);
        }
        for(int x=0;x<=31;x++)for(int z=0;z<=63;z++)
            if(blocks.contains(x+",64,"+z)&&!blocks.contains(x+",65,"+z)
                    &&!blocks.contains(x+",66,"+z)&&!blocks.contains(x+",67,"+z))
                WALKABLE.add(new Point(x,z));
        check(WALKABLE.contains(START),"start walkable");
    }
    private static List<Point> path(Point from,Point to) {
        check(WALKABLE.contains(from)&&WALKABLE.contains(to),"walk in packaged plan "+from+" -> "+to);
        Map<Point,Point> previous=new HashMap<>();previous.put(from,from);
        ArrayDeque<Point> queue=new ArrayDeque<>();queue.add(from);
        while(!queue.isEmpty()&&!previous.containsKey(to)){
            Point p=queue.removeFirst();
            for(Point n:List.of(new Point(p.x()-1,p.z()),new Point(p.x()+1,p.z()),
                    new Point(p.x(),p.z()-1),new Point(p.x(),p.z()+1)))
                if(WALKABLE.contains(n)&&!previous.containsKey(n)){
                    previous.put(n,p);queue.add(n);
                }
        }
        check(previous.containsKey(to),"connected authored layout");
        ArrayList<Point> result=new ArrayList<>();
        for(Point p=to;!p.equals(from);p=previous.get(p))result.add(p);
        Collections.reverse(result);return result;
    }

    private static Preview reference(Route route, List<Integer> states) {
        int[] ports=new int[4];for(int i=0;i<4;i++)ports[i]=15^(1<<states.get(i));
        int root=route==Route.A?0:route==Route.B?1:-1;
        Set<Integer> visited=new HashSet<>();
        ArrayDeque<Integer> queue=new ArrayDeque<>();
        if(root>=0&&(ports[root]&1)!=0){visited.add(root);queue.add(root);}
        while(!queue.isEmpty()) {
            int tile=queue.removeFirst();
            int r=tile/2,c=tile%2;
            int[] dr={-1,0,1,0},dc={0,1,0,-1};
            for(int d=0;d<4;d++) {
                int rr=r+dr[d],cc=c+dc[d];
                if(rr<0||rr>1||cc<0||cc>1||(ports[tile]&(1<<d))==0)continue;
                int next=rr*2+cc;
                if((ports[next]&(1<<((d+2)%4)))!=0&&visited.add(next))queue.add(next);
            }
        }
        int mask=0;for(int tile:visited)mask|=1<<tile;
        boolean l=visited.contains(2)&&(ports[2]&4)!=0,r=visited.contains(3)&&(ports[3]&4)!=0,
            hazard=visited.contains(0)&&(ports[0]&8)!=0||visited.contains(1)&&(ports[1]&2)!=0,
            a=visited.contains(2)&&(ports[2]&8)!=0,b=visited.contains(3)&&(ports[3]&2)!=0;
        Shelter sh=a==b?Shelter.NONE:a?Shelter.A:Shelter.B;
        return new Preview(mask,(l?1:0)+(r?1:0),hazard,sh,l&&r&&!hazard&&a!=b,l,r);
    }
    private static void negativeCases() {
        Driver blocked=new Driver(Style.NONE);
        eq(blocked.action(Action.MARK_A),Result.REJECTED,"remote marker");
        eq(blocked.style(Action.MARK_A),Result.REJECTED,"unavailable style");
        // Move via x=15 then z=16 then x=7: (7,11) cannot be observed.
        blocked.walk(APPROACH_B);blocked.at(Action.MARK_B);blocked.at(Action.ANCHOR);blocked.at(Action.MARK_A);
        eq(blocked.action(Action.MARK_A),Result.REJECTED,"skipped first approach");
        blocked.at(Action.ANCHOR);eq(blocked.action(Action.ANCHOR),Result.REJECTED,"skipped marker");
        eq(blocked.trial.act(Action.ANCHOR,15,22),Result.REJECTED,"fabricated actor position");
        blocked.trial.cancel();eq(blocked.s().phase(),Phase.CANCELLED,"cancel");
        Snapshot ended=blocked.s();eq(blocked.step(),Result.REJECTED,"cancel tick");eq(blocked.s(),ended,"cancel immutable");
        try{blocked.s().plates().set(0,3);throw new AssertionError("mutable snapshot");}catch(UnsupportedOperationException expected){checks++;}

        Driver wrongBoard=new Driver(Style.VEU);
        wrongBoard.cartography(Route.A,false);
        wrongBoard.at(Action.MARK_B);eq(wrongBoard.action(Action.MARK_B),Result.REJECTED,"cannot swap marked entry");
        wrongBoard.at(Action.CONFIRM);eq(wrongBoard.action(Action.CONFIRM),Result.REJECTED,"disconnected board");
        eq(wrongBoard.s().phase(),Phase.TEAR,"bad confirm doesn't progress");

        Driver wrongOrder=new Driver(Style.NONE);
        wrongOrder.cartography(Route.A,false);wrongOrder.tear(Shelter.A,false);
        wrongOrder.at(Action.SHELTER_B1);wrongOrder.waitTicks(ECHO_LAG+2);
        eq(wrongOrder.s().progress(),0,"wrong shelter");
        eq(wrongOrder.action(Action.SHELTER_B1),Result.REJECTED,"click isn't rescue");
        wrongOrder.trial.cancel();
        Driver skipFirst=new Driver(Style.NONE);
        skipFirst.cartography(Route.A,false);skipFirst.tear(Shelter.A,false);
        skipFirst.walk(new Point(15,55));skipFirst.at(Action.SHELTER_A2);skipFirst.waitTicks(ECHO_LAG+2);
        eq(skipFirst.s().progress(),0,"out of order");
        skipFirst.waitSafeFor(target(Action.EXIT));skipFirst.at(Action.EXIT);skipFirst.waitTicks(ECHO_LAG+2);
        eq(skipFirst.s().phase(),Phase.EXODUS,"wrong order exit cannot win");

        Driver pressure=new Driver(Style.NONE);
        pressure.cartography(Route.B,false);pressure.tear(Shelter.B,false);
        for(int reset=1;reset<=MAX_RESETS;reset++) {
            int until=pressure.s().pressureTicks();
            for(int i=1;i<until;i++)eq(pressure.step(),Result.ACCEPTED,"count pressure");
            eq(pressure.step(),Result.RESET,"pressure checkpoint");
            eq(pressure.s().resets(),reset,"bounded penalty");
            eq(pressure.s().progress(),0,"waiting doesn't win");
            pressure.returnCheckpoint();
        }
        while(pressure.s().pressureTicks()>1)eq(pressure.step(),Result.ACCEPTED,"fourth count");
        eq(pressure.step(),Result.FAIL,"fourth impact fails");
        eq(pressure.s().notice(),Notice.TOO_MANY_RESETS,"failure reason");

        Driver timed=new Driver(Style.NONE);
        for(int i=1;i<CARTOGRAPHY_LIMIT-1;i++)eq(timed.step(),Result.ACCEPTED,"waiting not progress");
        eq(timed.step(),Result.FAIL,"phase timeout");
        eq(timed.s().notice(),Notice.TIMEOUT,"timeout reason");
        ConfluenceTrial teleport=new ConfluenceTrial(Style.NONE);
        eq(teleport.tick(15,4),Result.ACCEPTED,"entry floor");
        eq(teleport.tick(7,16),Result.FAIL,"illegal coordinate discontinuity");
        eq(teleport.snapshot().notice(),Notice.INVALID_MOVEMENT,"movement discontinuity reason");
        check(!ConfluenceTrial.isNear(START,Integer.MIN_VALUE,Integer.MIN_VALUE,2),"overflow safe");
        ConfluenceTrial flying=new ConfluenceTrial(Style.NONE);
        eq(flying.tick(15,7),Result.ACCEPTED,"start");
        for(int x=14;x>=7;x--)eq(flying.tick(x,7,false),Result.ACCEPTED,"airborne");
        for(int z=8;z<=16;z++)eq(flying.tick(7,z,false),Result.ACCEPTED,"airborne approach");
        eq(flying.act(Action.MARK_A,7,16),Result.REJECTED,"airborne interaction");
        eq(flying.tick(7,16,true),Result.ACCEPTED,"land");
        eq(flying.act(Action.MARK_A,7,16),Result.REJECTED,"airborne approach didn't count");
    }
}
