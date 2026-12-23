import br.com.mineflux.core.*;
import br.com.mineflux.core.MineLayout.Mine;
import java.nio.file.Path;
import java.util.*;

/** Projeção pareada de rodadas completas, perfil fixo. Não simula movimento nem mira. */
public final class RoutePace {
    private static final Path CONFIG=Path.of("src/main/java/br/com/mineflux/mine/MiningConfig.java");
    static BalanceMatrix.Result[] sample(Mine mine,int level,int tier,Gear gear,int count) throws Exception {
        var attr=new MiningAttributes(gear,gear==null?0:1,new ProgressionData(level,0,0,Map.of(),Map.of()),CardAlbum.EMPTY,null);
        return BalanceMatrix.route(CONFIG,mine,tier,attr,45,count,gear==Gear.VOLCANIC?9:1);
    }
    static void route(Mine mine,int level,int tier,Gear gear,int count) throws Exception {
        var base=sample(mine,level,tier,null,count);
        var tool=gear==null?base:sample(mine,level,tier,gear,count);
        long need=0;
        Mine next=Mine.values()[mine.ordinal()+1];
        for(int j=level;j<ProgressionCatalog.requiredLevelMine(next.ordinal());j++)
            need+=ProgressionCatalog.experienceForNextLevel(j);
        long ms=0,xp=0,items=0,full=0,blocks=0,accepted=0;
        for(var r:tool){
            ms+=r.millis(); xp+=r.xp(); items+=r.units(); full+=r.full()?1:0; blocks+=r.breaks(); accepted+=r.manual();
        }
        double minutes=ms/60000.;
        Random random=new Random(38);
        long time=0, mastery=0;
        int runs=4096;
        for(int j=0;j<runs;j++){
            long fc=0,gain=0,manual=0,elapsed=0;
            boolean bought=gear==null,opened=false;
            for(int n=1;n<=500;n++){
                if(!bought && fc>=gear.price){fc-=gear.price;bought=true;}
                int index=random.nextInt(count);
                var r=(bought?tool:base)[index];
                fc+=r.payout(); gain+=r.xp();elapsed+=r.millis();
                if(bought&&gear!=null&&manual<100){manual+=r.manual();mastery++;}
                if(!opened&&gain>=need&&fc>=next.unlockCost){opened=true;time+=elapsed;}
                if(opened&&(gear==null||manual>=100))break;
                if(n==500)throw new AssertionError("Rota incompleta");
            }
        }
        String portalMinutes=need==0?"N/A":String.format(Locale.ROOT,"%.2f",time/60000./runs);
        System.out.printf(Locale.ROOT,"%s %s N%d B%d %.2f %.2f %.2f %.2f %.1f%% %.2f %s%n",mine,gear,level,tier,
            blocks/minutes,accepted/minutes,items/minutes,xp/minutes,full*100./count,mastery/(double)runs,portalMinutes);
    }
    public static void main(String[] args)throws Exception {
        int count=Integer.parseInt(args[0]);
        System.out.println("mina ferramenta nível mochila blocos/min aceitos/min itens/min XP/min cheia rodadas100 minutos_portal");
        for(var mine:new Mine[]{Mine.IRON,Mine.CRYSTAL,Mine.MAGMA}){
            int level=ProgressionCatalog.requiredLevelMine(mine.ordinal());
            route(mine,level,mine.ordinal(),null,count);
            for(Gear g:Gear.values())if(g.requiredMine==mine)
                route(mine,Math.max(level,ProgressionCatalog.requiredLevelGear(g.id)),g.requiredBagTier,g,count);
        }
    }
}
