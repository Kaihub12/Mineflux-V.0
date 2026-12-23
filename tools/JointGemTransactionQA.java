import br.com.mineflux.core.*;
import java.util.*;

/** Verificação diferencial: usa o coletor real da mochila como oráculo e não cria conta, cliente ou mundo. */
public final class JointGemTransactionQA {
    static void yes(boolean v,String why){if(!v)throw new AssertionError(why);}
    public static void main(String[] args){
        int lots=0,transforms=0;
        ArrayList<String> ids=new ArrayList<>(Economy.PRICES.keySet());
        Random rnd=new Random(0x0F449);
        for(int m=0;m<8;m++)for(int i=0;i<4096;i++){
            int cap=i%62, occupied=cap==0?0:rnd.nextInt(cap+1);
            Map<String,Integer> original=Map.of("minecraft:diamond",occupied);
            var start=new MiningRound("old-round",m,1000,11000,cap,1,1,original,-1,0,false,"",0);
            Map<String,Integer> lot=new HashMap<>();var prices=new HashMap<>(Economy.PRICES);
            for(var id:ids)if(rnd.nextInt(4)==0){
                int n=rnd.nextInt(8);
                lot.put(id,n==7?Integer.MAX_VALUE:n-2);
                prices.put(id, (long)(rnd.nextInt(6)-1));
            }
            lot.put("mineflux:unknown",Integer.MAX_VALUE);
            String product=GemMastery.product(m);
            var normal=start.collect(lot,1001);
            var tx=GemMastery.refine(lot,cap-occupied,product,prices);
            var accepted=start.collect(tx==null?lot:tx,1001);
            yes(start.used()==occupied && start.resources().equals(original),"mutated original");
            yes(normal.used()==accepted.used() && accepted.used()<=cap,"quantity changed");
            yes(!accepted.resources().containsKey("mineflux:unknown"),"unknown accepted");
            boolean paid=false;
            for(var id:ids)if(normal.resources().getOrDefault(id,0)>original.getOrDefault(id,0)
                    &&prices.getOrDefault(id,0L)>0 && prices.get(id)<prices.getOrDefault(product,0L))paid=true;
            yes((tx!=null)==paid,"elided or fabricated conversion");
            if(tx!=null){
                int plus=0,minus=0;long removedPrice=0;
                for(var id:ids){
                    int v=accepted.resources().getOrDefault(id,0)-normal.resources().getOrDefault(id,0);
                    if(v!=0){
                        if(id.equals(product)){yes(v==1,"more than one substitution");plus++;}
                        else {yes(v== -1 && accepted.resources().getOrDefault(id,0)>=original.getOrDefault(id,0),"changed pre-existing holdings");minus++;removedPrice=prices.get(id);}
                    }
                }
                yes(plus==1 && minus==1 && removedPrice>0 && prices.get(product)>removedPrice,"single input/output");
                transforms++;
            }
            yes(start.collect(tx==null?lot:tx,11000)==start,"expired transaction");
            var done=accepted.finish(11000,Economy.PRICES);
            yes(done.collect(lot,11001)==done && done.finish(11001,Economy.PRICES)==done,"closed receipt changed");
            if(done.pending()){
                var sold=done.sell(done.id());
                yes(sold.sold() && sold.sell(sold.id())==sold && !sold.pending(),"sale not idempotent");
            }
            lots++;
        }
        // Original once-per-round SPACE/TIME and no fabricated worn gauntlet for a blank profile.
        for(int mask=0;mask<128;mask++)yes(!GemMastery.eligible(mask,new int[6]),"new profile unlocked");
        int[] full={800,800,800,800,800,800};
        for(int m:new int[]{Infinity.SPACE,Infinity.TIME}){
            yes(GemMastery.eligible(m,full) && new GauntletCast(m,0).effects()==m
                    && new GauntletCast(m,m).effects()==0,"repeat once-per-round");
        }
        System.out.printf("Joias/QA independente: %d lotes × coletor real da mochila em 8 minas; %d transformações 1:1; recibo fechado, venda e perfis iniciais OK.%n",lots,transforms);
    }
}
