package br.com.mineflux.core;

import java.util.*;
import java.util.function.BiPredicate;
import static br.com.mineflux.core.SanctuaryTrial.Style;

/** Small, pure substitutions for single-stone mastery. Never combine with multi-stone perks. */
public final class SanctuaryVariants {
    public static List<GemMastery.Cell> fault(Style style,int rank,BiPredicate<Integer,Integer> eligible){
        if(style!=Style.IMPACT&&style!=Style.FRACTURE)return GemMastery.fault(rank,eligible);
        int lanes=style==Style.IMPACT?1:9,depth=style==Style.IMPACT?2*GemMastery.depth(rank):2;
        int budget=5*GemMastery.depth(rank);boolean[] stopped=new boolean[lanes];
        var out=new ArrayList<GemMastery.Cell>();
        for(int d=0;d<depth&&out.size()<budget;d++)for(int l=0;l<lanes&&out.size()<budget;l++){
            if(stopped[l])continue;if(eligible.test(l,d))out.add(new GemMastery.Cell(l,d));else stopped[l]=true;
        }
        return List.copyOf(out);
    }
    public static int stepRange(Style style,int rank){
        return style==Style.LEAP?GemMastery.stepRange(rank)+2:style==Style.ROUTE?3+Math.clamp(rank,2,5)/2:GemMastery.stepRange(rank);
    }
    public static int surveyRank(int rank){return Math.max(1,Math.clamp(rank,2,5)-1);}
    /** A condensation consumes two *accepted* cheap units for one native product; never touch backpack contents. */
    public static Map<String,Integer> condense(Map<String,Integer> incoming,int space,String target,Map<String,Long> price){
        if(space<2||!Economy.PRICES.containsKey(target)||price.getOrDefault(target,0L)<=0)return null;
        int left=space;var accepted=new LinkedHashMap<String,Integer>();
        for(String id:Economy.PRICES.keySet()){
            int n=Math.min(left,Math.max(0,incoming.getOrDefault(id,0)));
            if(n>0){accepted.put(id,n);left-=n;}if(left==0)break;
        }
        var cheap=new ArrayList<String>();
        for(String id:accepted.keySet()){
            long value=price.getOrDefault(id,0L);
            if(value>0&&value<price.get(target))cheap.add(id);
        }
        cheap.sort(Comparator.comparingLong(price::get));
        for(int i=0;i<2;i++){
            String src=cheap.stream().filter(k->accepted.getOrDefault(k,0)>0).findFirst().orElse(null);
            if(src==null)return null;
            int n=accepted.get(src)-1;if(n==0)accepted.remove(src);else accepted.put(src,n);
        }
        accepted.merge(target,1,Integer::sum);return accepted;
    }
    /** Reduce half of a real cooling-down ability, capped by rank and never to immediate readiness. */
    public static long sustainedReady(long levelGameTime,long ready,int rank){
        if(ready>=Long.MAX_VALUE/4||ready<=levelGameTime)return ready;
        long left=ready-levelGameTime;if(left<=20)return ready;
        long gain=Math.min(Math.min(left/2,left-20),20L*(1+Math.clamp(rank,2,5)/2));
        return ready-gain;
    }
    private SanctuaryVariants(){}
}
