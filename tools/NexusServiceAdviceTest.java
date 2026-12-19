import br.com.mineflux.core.*;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.NexusServiceAdvice.Dock;
import br.com.mineflux.core.NexusServiceAdvice.GalleryAction;
import java.util.Map;

public final class NexusServiceAdviceTest {
    private static int checks;
    private static void check(boolean pass,String note){checks++;if(!pass)throw new AssertionError(note);}
    private static MiningRound open(Mine mine){
        return new MiningRound("physical-info",mine.ordinal(),0,60_000,20,1,1,Map.of(),-1,0,false,"",0);
    }
    private static MineAccessPlan access(MiningRound round){
        return MineAccessPlan.of(1,0,100,round,mine->mine==Mine.IRON?0:1_234);
    }
    private static NexusServiceAdvice.Gallery gallery(MiningRound round){
        return NexusServiceAdvice.gallery(round,access(round));
    }
    public static void main(String[] args){
        var empty=MiningRound.EMPTY;
        var running=open(Mine.IRON);
        var pend=running.collect(Map.of("minecraft:raw_iron",7),1_000).finish(2_000,Economy.PRICES);
        var sold=pend.sell(pend.id());
        var noHaul=running.finish(2_000,Economy.PRICES);
        check(NexusServiceAdvice.dock(empty)==Dock.FIRST_TRIP,"primeiro passeio aponta para o Ferro");
        check(NexusServiceAdvice.dock(running)==Dock.ROUND_ACTIVE,"não promete venda antes de fechar");
        check(NexusServiceAdvice.dock(pend)==Dock.SELL&&pend.payout()==42,"informa o preço efetivo do recibo pendente");
        check(NexusServiceAdvice.dock(sold)==Dock.SOLD,"não vende novamente");
        check(NexusServiceAdvice.dock(noHaul)==Dock.NO_HAUL,"fim sem material não oferece venda");
        check(gallery(empty).action()==GalleryAction.CONSULT_PORTAL&&gallery(empty).recommended()==Mine.IRON,
                "orienta a consulta do primeiro portal");
        check(gallery(running).action()==GalleryAction.ROUND_ACTIVE&&gallery(running).recommended()==null,
                "uma rodada ativa não alterna de mina");
        check(gallery(pend).action()==GalleryAction.SELL_FIRST&&gallery(pend).recommended()==null,
                "venda pendente evita encaminhar a outro portal, inclusive um já aberto");
        check(access(pend).at(Mine.IRON).status()==MineAccessPlan.Status.PENDING_SALE,
                "aro do Ferro recebe a mesma prioridade");
        check(gallery(sold).action()==GalleryAction.CONSULT_PORTAL&&gallery(sold).recommended()==Mine.CRYSTAL
                &&access(sold).at(Mine.CRYSTAL).status()==MineAccessPlan.Status.NEED_BOTH,
                "recomendação é consulta, não autorização para entrar");
        check(gallery(open(Mine.FLUX).finish(2_000,Economy.PRICES)).action()==GalleryAction.CHOOSE_OPEN,
                "fim do catálogo não inventa portal");
        check(pend.pending()&&!pend.sold()&&sold.sold()&&sold.payout()==pend.payout(),
                "consulta não modifica estado nem saldo do recibo");
        System.out.println("Orientação física: "+checks+" verificações de Doca, Galeria e acesso sem ação implícita.");
    }
}
