import br.com.mineflux.core.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;

/** Walk the generated lower and upper levels, including climbs. No rendering or Minecraft client. */
public final class MineWorkfacesTest {
    record P(int x,int y,int z) { P d(int a,int b,int c){return new P(x+a,y+b,z+c);} }
    static final String AIR="minecraft:air";
    static final int F=64, PRIVATE=73_984;
    static final int[][] D={{0,1},{0,-1},{1,0},{-1,0}};
    static String block(Map<P,String> w,P p){return w.getOrDefault(p,AIR);}
    static boolean ladder(String s){return s.startsWith("minecraft:ladder[");}
    static boolean pass(Map<P,String> w,P p){var b=block(w,p);return b.equals(AIR)||ladder(b);}
    static boolean supported(Map<P,String> w,P p){return !pass(w,p.d(0,-1,0))||ladder(block(w,p));}
    static boolean allowed(Map<P,String> w,P p){return pass(w,p)&&pass(w,p.d(0,1,0))&&supported(w,p);}
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void set(Map<P,String> w,P p,String state){if(state.equals(AIR)) w.remove(p);else w.put(p,state);}
    static void build(Map<P,String> w,MineLayout.Mine m){
        MineLayout.buildRoom(m,(x,y,z,state)->set(w,new P(x-m.originX(),y,z),state));
    }
    static void fill(Map<P,String> w,MineLayout.Mine m,int seed){
        MineLayout.fillPit(m,seed,(x,y,z,state)->set(w,new P(x-m.originX(),y,z),state));
    }
    static void validSupport(Map<P,String> w,P p){
        String s=block(w,p);
        var q=s.contains("east")?p.d(-1,0,0):s.contains("west")?p.d(1,0,0):
                s.contains("south")?p.d(0,0,-1):p.d(0,0,1);
        require(!pass(w,q),"missing ladder attachment "+p+" "+s);
    }
    // In the level 2 galleries ANY start cell must reach the selected staircase and then the deck.
    static void walkGuidance(Map<P,String> w,MineLayout.Mine m,P p){
        double x=p.x+.5,y=p.y,z=p.z+.5;
        for(int i=0;i<500;i++){
            if(y>=F+1)return;
            var mark=MineWayfinding.resolve(m.ordinal(),PRIVATE,true,-1,0,PRIVATE+x,y,z,180);
            require(mark!=null&&mark.target()==MineWayfinding.Target.EXIT_LADDER,"not a ladder waypoint "+p);
            double dx=mark.next().x()-PRIVATE-x,dz=mark.next().z()-z,d=Math.hypot(dx,dz);
            var feet=new P((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));
            require(pass(w,feet)&&pass(w,feet.d(0,1,0)),"wrong walkthrough "+p+" at "+feet);
            if(mark.direction()==MineWayfinding.Direction.UP){
                require(ladder(block(w,feet)),"guidance tries to fly through ceiling "+p+" "+feet);
                validSupport(w,feet);y=Math.min(F+1,y+.25);
            } else {
                require(d>1e-5&&supported(w,feet),"guide stalled/unsupported "+feet);
                double step=Math.min(d,.1)/d;x+=dx*step;z+=dz*step;
            }
        }
        throw new AssertionError("no exit from "+p);
    }
    static int analyze(Map<P,String>w,MineLayout.Mine m,int feet,Path out) throws IOException{
        int climbs=0,faces=0,cells=0;
        Set<P> deck=new HashSet<>();
        var q=new ArrayDeque<P>();q.add(new P(0,F+1,10)); // solo + partner on adjacent ground
        while(!q.isEmpty()){
            var p=q.removeFirst();
            if(Math.max(Math.abs(p.x),Math.abs(p.z))>=14 || Math.max(Math.abs(p.x),Math.abs(p.z))<=8
                    ||!allowed(w,p)||!deck.add(p))continue;
            for(var d:D)q.add(p.d(d[0],0,d[1]));
        }
        // Legacy 435 measured nominal cells minus the two deliberate non-walkable ladder wells.
        require(deck.size()==433&&deck.contains(new P(2,65,10))&&deck.contains(new P(0,65,12)),
                "solo/duo spawns or exit isolated, deck "+deck.size());
        for(var start:deck){
            double x=start.x+.5,z=start.z+.5;
            boolean arrived=false;
            for(int i=0;i<650;i++){
                int lx=(int)Math.floor(x),lz=(int)Math.floor(z);
                if(MineLayout.onExit(m,lx+m.originX(),65,lz)){arrived=true;break;}
                require(deck.contains(new P(lx,65,lz)),"surface route into pit/hatch "+start);
                var mark=MineWayfinding.resolve(m.ordinal(),PRIVATE,true,-1,0,PRIVATE+x,65,z,180);
                double dx=mark.next().x()-PRIVATE-x,dz=mark.next().z()-z,d=Math.hypot(dx,dz);
                require(d>.00001,"surface route stalled "+start);
                double step=Math.min(d,.15)/d;x+=dx*step;z+=dz*step;
            }
            require(arrived,"surface exit unreachable "+start);
        }
        for(int x=-13;x<=13;x++)for(int z=-13;z<=13;z++){
            if(Math.max(Math.abs(x),Math.abs(z))<=8)continue;
            P pos=new P(x,feet,z);
            if(allowed(w,pos)){
                cells++;walkGuidance(w,m,pos);
                for(var d:D)if(MineLayout.isMineable(m,m.originX()+x+d[0],feet,z+d[1]))faces++;
            }
            if(!ladder(block(w,new P(x,F,z))))continue;
            climbs++;boolean stepOff=false;
            for(var d:D)if(deck.contains(new P(x+d[0],F+1,z+d[1])))stepOff=true;
            require(stepOff,"landing blocked");
            for(int y=feet;y<=F;y++)validSupport(w,new P(x,y,z));
        }
        int[] oreContacts={14,20,15,16,9,18,28,66}, galleryCells={42,69,66,60,63,78,86,238};
        require(climbs==2 && faces==oreContacts[m.ordinal()] && cells==galleryCells[m.ordinal()],"accesses/workfaces "+climbs+"/"+faces+"/"+cells);
        System.out.println(m+" ore fronts: "+faces+"; accessible cells "+cells);
        if(out!=null){
            try(var file=Files.newBufferedWriter(out.resolve(m+".tsv"))){
                file.write("x\tz\tdeck\tgallery\tfront\n");
                for(int z=-14;z<=14;z++)for(int x=-14;x<=14;x++){
                    var a=new P(x,feet,z);boolean front=false;
                    if(allowed(w,a))for(var d:D)front|=MineLayout.isMineable(m,m.originX()+x+d[0],feet,z+d[1]);
                    file.write(x+"\t"+z+"\t"+block(w,new P(x,F,z))+"\t"+(allowed(w,a)?"open":"solid")+"\t"+front+"\n");
                }
            }
        }
        return cells;
    }
    static long oreOracle(MineLayout.Mine m){
        long result=1;
        for(int seed:new int[]{0,13,42,2026,-1,6789}){
            long[] hash={1}; int[] n={0};
            MineLayout.fillPit(m,seed,(x,y,z,state)->{hash[0]=31*(31*(31*(31*hash[0]+x-m.originX())+y)+z)+state.hashCode();n[0]++;});
            require(n[0]==3444,"ore count");result=31*result+hash[0];
        }
        return result;
    }
    static final long[] ORE={-3475441980100566743L,-552559817977310219L,-6830235423696687320L,6997625490043158504L,694451546523789870L,1151319355057448195L,-4171358395213000201L,-1899172095510314260L,};
    public static void main(String[] args)throws IOException{
        Path out=args.length==0?null:Files.createDirectories(Path.of(args[0]));
        Map<P,String> reused=new HashMap<>();int routeCount=0;
        for(var m:MineLayout.Mine.values()){
            require(oreOracle(m)==ORE[m.ordinal()],"ore RNG differs from 0.48.1 "+m);
            build(reused,m);fill(reused,m,42);
            Map<P,String> fresh=new HashMap<>();build(fresh,m);fill(fresh,m,42);
            // Reusing the private slot, not migrating a player save, must not leak old workfaces or hatches.
            for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++)for(int y=52;y<=66;y++){
                var p=new P(x,y,z);require(block(reused,p).equals(block(fresh,p)),"slot leak "+m+" "+p);
            }
            {
                int feet=new int[]{59,57,59,60,58,55,56,57}[m.ordinal()];
                Map<P,String> outside=new HashMap<>(fresh);
                outside.keySet().removeIf(p->MineLayout.isMineable(m,p.x+m.originX(),p.y,p.z));
                fill(fresh,m,99);
                require(outside.entrySet().stream().allMatch(e->e.getValue().equals(fresh.get(e.getKey()))),"regeneration wrote outside");
                int count=analyze(fresh,m,feet,out);routeCount+=count;
                System.out.printf("%s: %d lower cells routed to deck; 2 backed ladders; 433 connected solid deck cells; solo/duo approach and physical exit.%n",m,count);
            }
        }
        System.out.printf("%d lower cell origins; 48 seeded ore checks; 8 regenerated private-slot transitions. No Minecraft client was run.%n",routeCount);
    }
}
