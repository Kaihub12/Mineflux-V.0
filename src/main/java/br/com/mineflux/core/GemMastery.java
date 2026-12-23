package br.com.mineflux.core;

import java.util.*;
import java.util.function.Predicate;

/** Pure limits and transactions for single-stone mastery. All inputs come from server state. */
public final class GemMastery {
    public static final int MIN_RANK=2;
    public static final int HISTORY=13, SAMPLE_PERIOD=10, SOUL_RANGE=6, MAX_RECALL_RANGE=12;
    public static boolean eligible(int mask,int[] counts){
        return counts!=null && counts.length>=6 && Integer.bitCount(mask)==1 && Infinity.valid(mask,counts)
            && Infinity.rank(counts[Integer.numberOfTrailingZeros(mask)])>=MIN_RANK;
    }
    private static int rank(int rank){return Math.clamp(rank,MIN_RANK,5);}
    public static int depth(int rank){return 2+rank(rank)/2;}
    public static int stepRange(int rank){return 4+rank(rank);}
    public static int recallAge(int rank){return 40+10*rank(rank);}
    public static int doses(int rank){return 1+rank(rank)/2;}
    public static int pulses(int rank){return 2+rank(rank)/2;}
    public static int duration(int rank){return 160+20*rank(rank);}
    /** Products native to the mine's loot economy; every mine has at least one cheaper standard ore. */
    public static String product(int mine){
        return switch(mine){
            case 0->"minecraft:raw_gold"; case 1,3->"minecraft:diamond";
            case 2,4->"minecraft:emerald"; case 5->"minecraft:echo_shard";
            case 6->"minecraft:quartz"; case 7->"minecraft:ancient_debris"; default->"";
        };
    }
    /** Five independent lanes: blocked lanes stop, even if deeper blocks would otherwise qualify. */
    public record Cell(int lane,int depth){}
    public static List<Cell> fault(int rank,java.util.function.BiPredicate<Integer,Integer> eligible){
        var selected=new ArrayList<Cell>(5*depth(rank));var stopped=new boolean[5];
        for(int d=0;d<depth(rank);d++)for(int lane=0;lane<5;lane++){
            if(!stopped[lane] && eligible.test(lane,d))selected.add(new Cell(lane,d));else stopped[lane]=true;
        }
        return List.copyOf(selected);
    }
    /** Each contact must be a different ore from the previous confirmed manual extraction. */
    public static boolean ore(String id){return id!=null && (id.endsWith("_ore") || id.equals("minecraft:ancient_debris"));}
    public record Echo(int tick,long feet){}
    public static final class Trail {
        private final Deque<Echo> points=new ArrayDeque<>();
        public void record(int tick,long feet){
            if(!points.isEmpty() && tick<=points.getLast().tick())return;
            points.addLast(new Echo(tick,feet));
            if(points.size()>HISTORY)points.removeFirst();
        }
        public OptionalLong recall(int now,int rank,Predicate<Long> safe){
            var it=points.descendingIterator();
            while(it.hasNext()){
                var point=it.next(); int age=now-point.tick();
                if(age>recallAge(rank)+2*SAMPLE_PERIOD)break;
                if(age>=recallAge(rank) && safe.test(point.feet()))return OptionalLong.of(point.feet());
            }
            return OptionalLong.empty();
        }
    }
    /** Refine exactly ONE unit in the lot that would actually fit. Null = no transaction.
     * First clip in the same canonical order as MiningRound.collect, then substitute.
     * Nothing already in a backpack and no unpriced item can be converted. */
    public static Map<String,Integer> refine(Map<String,Integer> incoming,int space,String target,Map<String,Long> prices){
        if(space<=0 || !Economy.PRICES.containsKey(target) || prices.getOrDefault(target,0L)<=0)return null;
        var accepted=new LinkedHashMap<String,Integer>(); int left=space; String source=null;
        for(var id:Economy.PRICES.keySet()){
            int n=Math.min(left,Math.max(0,incoming.getOrDefault(id,0)));
            if(n<=0)continue;
            accepted.put(id,n);left-=n;
            long price=prices.getOrDefault(id,0L);
            if(price>0 && price<prices.get(target) && (source==null||price<prices.get(source)))source=id;
            if(left==0)break;
        }
        if(source==null)return null;
        int qty=accepted.get(source);
        if(qty==1)accepted.remove(source);else accepted.put(source,qty-1);
        accepted.merge(target,1,Integer::sum);
        return accepted;
    }
    private GemMastery(){}
}
