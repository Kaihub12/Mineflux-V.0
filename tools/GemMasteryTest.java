import br.com.mineflux.core.GemMastery;
import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.Economy;
import java.util.*;
public final class GemMasteryTest {
    private static int checks=0;
    private static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);checks++;}
    public static void main(String[] args){
        var all=new int[]{120,120,120,120,120,120};
        for(int mask=-4;mask<128;mask++)
            check(GemMastery.eligible(mask,all)==(mask>0 && mask<=32 && Integer.bitCount(mask)==1),"mask "+mask);
        for(int i=0;i<6;i++){
            int[] n=all.clone();n[i]=119;
            check(!GemMastery.eligible(1<<i,n),"119 not mastery");
            n[i]=120; check(GemMastery.eligible(1<<i,n),"120 is mastery");
            if(i>0){n[0]=0;check(!GemMastery.eligible(1<<i,n),"out of sequence");}
        }
        var capped=GemMastery.fault(5,(lane,d)->lane!=1 && !(lane==2 && d==1));
        check(capped.stream().noneMatch(c->c.lane()==1||c.lane()==2&&c.depth()>0),"no jumping invalid lanes");
        check(capped.getFirst().equals(new GemMastery.Cell(0,0)),"front first");
        check(new HashSet<>(capped).size()==capped.size()&&capped.size()<=20,"unique bounded cells");
        var t=new GemMastery.Trail();
        for(int tick=0;tick<=200;tick+=10)t.record(tick,tick);
        check(t.recall(200,2,p->true).orElseThrow()==140,"3 second anchor");
        check(t.recall(200,2,p->p<140).orElseThrow()==130,"nearest safe fallback");
        check(t.recall(200,5,p->p<88).isEmpty(),"old discarded");
        check(t.recall(201,5,p->false).isEmpty(),"no unsafe floor");
        t.record(150,456L);check(t.recall(260,2,p->true).orElseThrow()==200,"no retroactive sample");
        var prices=Economy.PRICES;var rng=new Random(734);
        for(int m=0;m<8;m++){
            var target=GemMastery.product(m);check(prices.containsKey(target),"real output "+m);
            for(int i=0;i<100;i++){
                var in=new LinkedHashMap<String,Integer>();
                for(String id:prices.keySet())in.put(id,rng.nextInt(9));
                var snapshot=new LinkedHashMap<>(in);
                in.put("minecraft:dirt",64);int space=rng.nextInt(50);
                var out=GemMastery.refine(in,space,target,prices);
                if(out==null)continue;
                int wanted=Math.min(space,snapshot.values().stream().mapToInt(Integer::intValue).sum());
                check(out.values().stream().mapToInt(Integer::intValue).sum()==wanted,"no extra units");
                check(!out.containsKey("minecraft:dirt")&&out.containsKey(target),"recognized resources");
                check(in.get("minecraft:dirt")==64&&in.keySet().containsAll(snapshot.keySet()),"incoming unchanged");
                var old=new LinkedHashMap<String,Integer>();int slots=space;
                for(var id:prices.keySet()){int n=Math.min(slots,snapshot.get(id));slots-=n;if(n>0)old.put(id,n);}
                check(out.get(target)==old.getOrDefault(target,0)+1,"single refined unit");
            }
        }
        check(GemMastery.refine(Map.of("minecraft:coal",64),0,GemMastery.product(7),prices)==null,"full backpack");
        check(GemMastery.refine(Map.of("minecraft:dirt",64),4,GemMastery.product(7),prices)==null,"no free money");
        check(GemMastery.refine(Map.of("minecraft:diamond",2),2,"minecraft:coal",prices)==null,"no downgrade");
        check(GemMastery.ore("minecraft:ancient_debris")&&GemMastery.ore("minecraft:iron_ore")&&!GemMastery.ore("minecraft:stone"),"manual ore rules");
        check(GemMastery.stepRange(5)<=9 && GemMastery.MAX_RECALL_RANGE<=12 && GemMastery.pulses(5)<=4,"limits");
        System.out.println("GemMastery: "+checks+" domain assertions passed");
    }
}
