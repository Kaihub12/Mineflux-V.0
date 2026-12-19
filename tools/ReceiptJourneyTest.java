import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineAccessPlan.Status;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.ReceiptJourney.Destination;
import java.util.List;
import java.util.Map;

/** Usa o mesmo recibo de produção do servidor, com relógio e produção determinísticos. */
public final class ReceiptJourneyTest {
    public static void main(String[] args) {
        var live=new MiningRound("primeira-ferro",0,0,60_000,20,1,1,Map.of(),-1,0,false,"",0);
        var filled=live.collect(Map.of("minecraft:raw_iron",7),15_000);
        var pending=filled.finish(30_000,Economy.PRICES);
        require(pending.payout()==42&&pending.pending(),"payout de referência mudou");
        var bonus = filled.finish(30_000, Economy.PRICES, FerroUnstableVein.BONUS);
        var expired = filled.finish(60_000, Economy.PRICES, FerroUnstableVein.BONUS);
        require(pending.resources().equals(filled.resources()) && bonus.resources().equals(filled.resources())
                && expired.resources().equals(filled.resources()),"atalho, saída física e relógio preservam a mesma coleta");
        require(pending.exitBonus()==0 && expired.exitBonus()==0 && bonus.exitBonus()==FerroUnstableVein.BONUS
                && expired.payout()==42 && bonus.payout()==66,"somente saída física válida aumenta o recibo de referência");
        require(ReceiptJourney.finishMatches(live.id(),filled,true),"coleta nova na mesma rodada não trava confirmação");
        require(!ReceiptJourney.finishMatches("outra",filled,true) && !ReceiptJourney.finishMatches(null,filled,true)
                && !ReceiptJourney.finishMatches(live.id(),pending,true) && !ReceiptJourney.finishMatches(live.id(),filled,false),
                "sem atalho para ID trocado, tela sem dados, rodada encerrada ou fora da mina");
        require(ReceiptJourney.bonusForfeitAcknowledged(false,false)
                && ReceiptJourney.bonusForfeitAcknowledged(true,true)
                && !ReceiptJourney.bonusForfeitAcknowledged(false,true),
                "bônus estabilizado no meio da interação pede escolha explícita");
        int level=ProgressionCatalog.requiredLevelMine(Mine.CRYSTAL.ordinal());
        long price=1739;
        require(ReceiptJourney.showPhysicalExitReminder(live,true),"avisa sobre a saída física na Ferro");
        require(!ReceiptJourney.showPhysicalExitReminder(pending,true)&&!ReceiptJourney.showPhysicalExitReminder(live,false),
                "não mostra aviso na transição de dimensão ou no recibo");
        require(ReceiptJourney.destination(pending,true,level,0,price,price)==Destination.DOCK,"pendência aponta para Doca");
        require(ReceiptJourney.destination(pending,false,level,0,price,price)==Destination.GALLERY,
                "fora do Nexus não promete caminho de venda");
        require(ReceiptJourney.saleMatches(pending,pending,true),"recebe somente o recibo exibido");
        var other=new MiningRound("outra",0,0,60_000,20,1,1,pending.resources(),30,42,false,"",0);
        var revised=new MiningRound(pending.id(),0,0,60_000,20,1,1,pending.resources(),30,43,false,"",0);
        require(!ReceiptJourney.saleMatches(pending,other,true) && !ReceiptJourney.saleMatches(pending,revised,true),
                "ID ou valor diferente não envia uma venda silenciosa");
        require(!ReceiptJourney.saleMatches(pending,live,true)&&!ReceiptJourney.saleMatches(pending,pending,false),
                "não vende em rodada ativa nem fora do Nexus");
        require(other.sell(pending.id())==other && pending.sell(other.id())==pending,"servidor rejeita ID trocado");
        var sold=pending.sell(pending.id());
        require(sold.sold()&&sold.payout()==pending.payout()&&sold.sell(sold.id())==sold,
                "recebe exatamente uma vez e não recalcula preço");
        require(!ReceiptJourney.saleMatches(pending,sold,true),"clique repetido após confirmação não reenvia");
        require(ReceiptJourney.destination(sold,true,level,0,price-1,price)==Destination.GALLERY
                &&ReceiptJourney.destination(sold,true,level-1,0,price,price)==Destination.GALLERY,"falta nível ou saldo");
        require(ReceiptJourney.destination(sold,true,level,0,price,price)==Destination.CRYSTAL_GALLERY
                &&ReceiptJourney.destination(sold,true,level,1<<Mine.CRYSTAL.ordinal(),0,price)==Destination.CRYSTAL_GALLERY,
                "a próxima opção é Galeria do Cristal, nunca compra automática");
        List<Long> costs = java.util.Arrays.stream(Mine.values())
                .map(mine -> mine == Mine.CRYSTAL ? price : mine.unlockCost).toList();
        require(ReceiptJourney.postSalePlan(pending, true, level, 0, price, costs).isEmpty()
                && ReceiptJourney.postSalePlan(sold, false, level, 0, price, costs).isEmpty()
                && ReceiptJourney.postSalePlan(sold, true, level, 0, price, List.of()).isEmpty(),
                "o plano exige venda, localização e tabela sincronizada");
        var blocked = ReceiptJourney.postSalePlan(sold, true, level - 1, 0, price - 1, costs)
                .orElseThrow().next().orElseThrow();
        require(blocked.mine() == Mine.CRYSTAL && blocked.status() == Status.NEED_BOTH && blocked.requiredLevel() == level
                && blocked.levelsMissing() == 1 && blocked.unlockCost() == price && blocked.coinsMissing() == 1,
                "recibo pago usa o saldo atual sem somar o pagamento pela segunda vez");
        var eligible = ReceiptJourney.postSalePlan(sold, true, level, 0, price, costs).orElseThrow().next().orElseThrow();
        require(eligible.canUnlock() && !eligible.readyToEnter(), "saldo exato permite obter acesso, não entrar");
        var open = ReceiptJourney.postSalePlan(sold, true, level, 1 << Mine.CRYSTAL.ordinal(), 0, costs)
                .orElseThrow().next().orElseThrow();
        require(open.readyToEnter() && !open.canUnlock(), "acesso já comprado segue válido com saldo zero");
        require(ReceiptJourney.postSalePlan(soldAt(Mine.CRYSTAL), true, level, 0, 0, costs)
                .orElseThrow().next().orElseThrow().mine() == Mine.MAGMA, "a sugestão segue a mina do recibo, não é só Ferro");
        require(ReceiptJourney.postSalePlan(soldAt(Mine.FLUX), true, level, 0, 0, costs)
                .orElseThrow().next().isEmpty(), "depois de Fluxo não há próxima mina inventada");
        require(ReceiptJourney.navigationMatches(pending, pending, true)
                && !ReceiptJourney.navigationMatches(pending, sold, true)
                && !ReceiptJourney.navigationMatches(sold, sold, false)
                && !ReceiptJourney.navigationMatches(sold, other, true), "atalho deixa de valer ao mudar ID, fase ou dimensão");
        require(ReceiptJourney.replayMatches(sold, sold, true)
                && !ReceiptJourney.replayMatches(pending, pending, true)
                && !ReceiptJourney.replayMatches(MiningRound.EMPTY, MiningRound.EMPTY, true),
                "repetir não abre nova rodada durante pendência ou sem histórico");
        System.out.println("Fechamento: coleta e bônus preservados; plano sincronizado, Galeria e repetição validados.");
    }
    private static MiningRound soldAt(Mine mine) {
        var live = new MiningRound("vendida-" + mine, mine.ordinal(), 0, 60_000, 20, 1, 1,
                Map.of("minecraft:raw_iron", 7), -1, 0, false, "", 0);
        return live.finish(30_000, Economy.PRICES).sell(live.id());
    }

    private static void require(boolean okay,String label){if(!okay)throw new AssertionError(label);}
}
