import br.com.mineflux.core.*;
import java.util.*;

/** Modelo isolado de coleta em 180 s, 45 quebras/min e mochila 128. Não é playtest. */
public final class ArcanaSim {
    public static void main(String[] args) {
        int trials=10000;
        Random random=new Random(20261210);
        int shadows=0;
        double base=0,light=0,dark=0;
        for(int i=0;i<trials;i++){
            boolean shadow=random.nextDouble()<ArcanaAspect.SHADOW_CHANCE;
            if(shadow)shadows++;
            FluxCard card=FluxCard.values()[random.nextInt(FluxCard.values().length)];
            ArcanaAspect aspect=new ArcanaAspect(shadow?card:null);
            aspect.begin(0);
            MiningRound round=new MiningRound("test",0,0,180000,128,1,1,Map.of(),-1,0,false,"",0);
            CardAlbum deck=new CardAlbum(Map.of(),Map.of(),List.of(card.id()),3,0,0);
            if(shadow)deck=deck.withoutBonus(card);
            MiningRound result=round;
            for(int n=0;n<135;n++){
                long time=n*1333L;
                var drops=new HashMap<String,Integer>();
                drops.put("minecraft:raw_iron",1);
                deck.applyDrops(drops,random::nextDouble);
                double factor=ArcanaAspect.wheelYield(deck,time);
                if(card==FluxCard.TIME&&!shadow)factor*=1.25;
                final double multiplier=factor;
                drops.replaceAll((k,v)->CosmicSacrifice.scale(v,multiplier,random.nextDouble()));
                aspect.applyDrops(drops,time,random::nextDouble);
                result=result.collect(drops,time);
            }
            long payout=Economy.payout(result.baseValue(Economy.PRICES),deck.sale());
            if(shadow)dark+=payout;else light+=payout;
            base+=128*6;
        }
        System.out.printf(Locale.ROOT,"ArcanaSim: %d aquisicoes, %d sombras (%.2f%%), media-base %.1f, Luz %.1f, Sombra %.1f FC. Modelo de coleta fixa; nao mede velocidade, XP, habilidades ativas ou ritmo real.%n",
                trials,shadows,100.0*shadows/trials,base/trials,light/Math.max(1,trials-shadows),dark/Math.max(1,shadows));
        if(shadows<240||shadows>360)throw new AssertionError("distribuicao fora da tolerancia");
    }
}
