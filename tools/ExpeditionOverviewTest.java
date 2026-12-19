import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Destination;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.ExpeditionOverview;
import br.com.mineflux.core.ExpeditionOverview.Cue;
import br.com.mineflux.core.ExpeditionOverview.Stage;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import java.util.Map;

/** O resumo é uma projeção: orientação e estado não repetem nem executam decisões de jogo. */
public final class ExpeditionOverviewTest {
    private static final int LOW=ExtractionDecision.RETURN_RESERVE_SECONDS;
    private static int checks;

    public static void main(String[] args){
        check(overview(Place.OTHER,null,-1,0).next()==Cue.OUTSIDE,"dimensão externa sugere praça, não inicia rodada");
        check(overview(Place.HUB,null,-1,0).equals(new ExpeditionOverview.Plan(Stage.SYNC,Cue.SYNC,Destination.NONE)),"snapshot ausente");
        check(overview(Place.HUB,MiningRound.EMPTY,0,0).next()==Cue.FIRST_IRON,"estreia é Ferro");
        var active=round(Mine.IRON,10);
        check(overview(Place.HUB,active,80,0).next()==Cue.SYNC,"não presume rodada jogável na transição de dimensão");
        check(overview(Place.MINE,active,LOW+1,0).next()==Cue.MINE_CONTINUE,"há tempo e espaço");
        check(overview(Place.MINE,active,LOW+1,FerroUnstableVein.HUD_IN_PROGRESS).next()==Cue.MINE_CONTINUE,
                "progresso da Veia ainda não é bônus");
        check(overview(Place.MINE,active,LOW,0).next()==Cue.MINE_TIME,"usa mesma margem de retorno da orientação de extração");
        check(overview(Place.MINE,round(Mine.IRON,128),LOW+1,0).next()==Cue.MINE_BAG,"mochila efetiva lotada");
        int confirmed=FerroUnstableVein.HUD_STABILIZED;
        check(overview(Place.MINE,active,LOW+1,confirmed).next()==Cue.MINE_VEIN,"confirmação destaca saída física");
        check(overview(Place.MINE,active,LOW,confirmed).next()==Cue.MINE_VEIN_TIME,"preserva urgência e condição da Veia");
        check(overview(Place.MINE,active,0,confirmed).next()==Cue.MINE_ENDING,"tempo esgotado não promete recompensa");
        check(overview(Place.MINE,round(Mine.CRYSTAL,10),LOW+1,confirmed).next()==Cue.MINE_CONTINUE,"não inventa Veia em outra mina");
        var pending=active.finish(20_000,Economy.PRICES);
        for(int[] at:new int[][]{{0,34},{86,0},{59,0},{48,27},{43,37}}){
            var guide=ExpeditionGuide.resolve(Place.HUB,pending,at[0],at[1]);
            var card=ExpeditionOverview.resolve(guide,pending,0,confirmed);
            check(card.equals(new ExpeditionOverview.Plan(Stage.PENDING,Cue.SALE,Destination.NONE)),"sugestão de Doca não depende de waypoint ou resíduo da Veia");
        }
        var sold=pending.sell(pending.id());
        check(overview(Place.HUB,sold,0,confirmed).next()==Cue.PREPARE,"venda concluída abre escolha em vez de recomprar");
        for(var pair:Map.of(NexusNavigation.Target.WORKSHOP,Destination.WORKSHOP,
                NexusNavigation.Target.CURATOR,Destination.CURATOR,NexusNavigation.Target.TERMINAL,Destination.TERMINAL).entrySet()){
            var target=pair.getKey();
            var marked=new ExpeditionGuide.Preparation(sold.id(),target);
            var route=ExpeditionGuide.resolve(Place.HUB,sold,0,34,marked);
            var brief=ExpeditionOverview.resolve(route,sold,0,0);
            check(brief.next()==Cue.MARKED&&brief.marked()==pair.getValue(),"preserva escolha explícita: "+target);
            var stale=ExpeditionGuide.resolve(Place.HUB,sold,0,34,new ExpeditionGuide.Preparation("old",target));
            check(ExpeditionOverview.resolve(stale,sold,0,0).next()==Cue.PREPARE,"não ressuscita escolha de outro recibo");
        }
        check(!pending.sold()&&sold.sold()&&pending.resources().equals(sold.resources()),"consultar não vende nem edita coleta");
        System.out.println("Visão geral da expedição: "+checks+" verificações de etapa, escolha e retorno seguro.");
    }

    private static ExpeditionOverview.Plan overview(Place place,MiningRound round,int seconds,int vein){
        return ExpeditionOverview.resolve(ExpeditionGuide.resolve(place,round,0,34),round,seconds,vein);
    }

    private static MiningRound round(Mine mine,int used){
        return new MiningRound("guide",mine.ordinal(),0,180_000,128,1,1,
                Map.of("minecraft:raw_iron",used),-1,0,false,"",0);
    }

    private static void check(boolean okay,String why){if(!okay)throw new AssertionError(why);checks++;}
}
