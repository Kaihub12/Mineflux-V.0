import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Action;
import br.com.mineflux.core.ExpeditionGuide.Destination;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.ExpeditionGuide.Route;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.TutorialGuide;
import br.com.mineflux.core.TutorialGuide.Step;
import br.com.mineflux.core.TutorialPrompt;
import java.util.Map;

/** Checks the same decisions used by the HUD and receipt. */
public final class FirstExpeditionTest {
    private static int checks;
    private static void check(boolean condition,String description) {
        checks++;
        if(!condition)throw new AssertionError(description);
    }

    public static void main(String[] args) {
        var live=new MiningRound("ferro",Mine.IRON.ordinal(),0,60_000,20,1,1,Map.of(),-1,0,false,"",0);
        var collected=live.collect(Map.of("minecraft:raw_iron",7),1_000);
        var pending=collected.finish(30_000,Economy.PRICES);
        var sold=pending.sell("ferro");
        check(sold.sold()&&sold.payout()==42,"a produção de teste passou pelo recibo real");
        check(TutorialGuide.step(live,true,1,0,0,250)==Step.MINE,"minerar antes de orientar a venda");
        check(TutorialGuide.step(collected,true,1,0,0,250)==Step.USE_POWER,"rodada em andamento");
        check(TutorialGuide.step(pending,false,1,0,0,250)==Step.SELL,"venda ainda pendente");
        check(TutorialGuide.step(sold,false,1,0,42,250)==Step.REPLAY,"primeira venda não paga a mochila");
        check(TutorialGuide.shortfall(250,42)==208,"saldo faltante exato e não preço total");
        check(TutorialGuide.step(sold,false,1,0,249,250)==Step.REPLAY,"um FC a menos não permite a compra");
        check(TutorialGuide.step(sold,false,1,0,250,250)==Step.UPGRADE,"valor exato permite melhoria opcional");
        check(TutorialGuide.step(sold,false,3,0,250,250)==Step.COMPLETE,"dicas não se estendem a veteranos");
        check(TutorialGuide.step(sold,true,1,0,250,250)==Step.COMPLETE,"dica não aparece enquanto o cliente chega à mina");
        check(TutorialGuide.step(sold,false,1,0)==Step.REPLAY,"saldo desconhecido não promete compra");
        check(TutorialGuide.postSaleIron(sold,true),"próximo passo na tela do Nexus");
        check(!TutorialGuide.postSaleIron(sold,false)&&!TutorialGuide.postSaleIron(pending,true),"sem painel fora do Nexus ou antes da venda");
        var other=new MiningRound("cristal",Mine.CRYSTAL.ordinal(),0,0,20,1,1,Map.of(),30,42,true,"",0);
        check(!TutorialGuide.postSaleIron(other,true),"um recibo da segunda mina não repete o guia inicial");

        int crystalLevel=ProgressionCatalog.requiredLevelMine(Mine.CRYSTAL.ordinal());
        long serverPrice=1739;
        int mask=1<<Mine.CRYSTAL.ordinal();
        var both=TutorialGuide.crystalGoal(1,0,42,serverPrice);
        check(both.requiredLevel()==crystalLevel && both.missingLevels()==crystalLevel-1 && both.missingCoins()==1697
                && !both.readyToEnter() && !both.readyToUnlock(),"exibe as duas travas mesmo quando falta nível");
        var missingLevel=TutorialGuide.crystalGoal(crystalLevel-1,0,serverPrice,serverPrice);
        check(missingLevel.missingLevels()==1 && missingLevel.missingCoins()==0 && !missingLevel.readyToUnlock(),
                "FC suficientes não substituem o nível");
        var missingCoin=TutorialGuide.crystalGoal(crystalLevel,0,serverPrice-1,serverPrice);
        check(missingCoin.missingLevels()==0 && missingCoin.missingCoins()==1 && !missingCoin.readyToUnlock(),
                "nível não substitui os FC");
        var ready=TutorialGuide.crystalGoal(crystalLevel,0,serverPrice,serverPrice);
        check(ready.readyToUnlock()&&!ready.readyToEnter(),"ter os dois requisitos ainda exige liberar");
        var unlocked=TutorialGuide.crystalGoal(crystalLevel,mask,0,serverPrice);
        check(unlocked.readyToEnter()&&unlocked.missingCoins()==0&&!unlocked.readyToUnlock(),
                "Cristal comprado continua aberto depois de gastar saldo");
        check(TutorialGuide.crystalGoal(crystalLevel,0,0,0).readyToEnter(),"custo zero no servidor dá acesso sem compra");
        var freeButLow=TutorialGuide.crystalGoal(crystalLevel-1,0,0,0);
        check(!freeButLow.readyToEnter()&&!freeButLow.readyToUnlock()&&freeButLow.missingCoins()==0,"custo zero ainda exige nível");
        check(TutorialGuide.shortfall(Long.MAX_VALUE,1)==Long.MAX_VALUE-1&&TutorialGuide.shortfall(250,251)==0,
                "cálculo exato sem arredondamento ou falta negativa");

        var prompt=new TutorialPrompt();
        for(int i=0;i<=TutorialPrompt.SETTLE;i++)prompt.tick(Step.REPLAY,false);
        check(prompt.visible()==Step.COMPLETE,"dica espera o recibo fechar sem ser marcada como vista");
        prompt.tick(Step.REPLAY,true);
        check(prompt.visible()==Step.REPLAY,"repete Ferro quando o HUD está disponível");
        for(int i=0;i<=TutorialPrompt.DURATION;i++)prompt.tick(Step.REPLAY,true);
        check(prompt.visible()==Step.COMPLETE,"guia curto, sem repetir a mesma dica");
        checkGuide(live,pending,sold,other);
        checkPreparation(live,pending,sold,other);
        checkPortalPlan(live,pending,sold);
        System.out.println("Primeira expedição: "+checks+" verificações aprovadas.");
    }

    private static void checkGuide(MiningRound live,MiningRound pending,MiningRound sold,MiningRound other){
        var spawn=HubLayout.SPAWN;
        var approach=NexusNavigation.route(NexusNavigation.Target.FIRST_MINE);
        var returnRoute=NexusNavigation.route(NexusNavigation.Target.SELL);
        var arrival=ExpeditionGuide.resolve(Place.OTHER,null,0,0);
        check(arrival.route()==Route.ENTER_HUB && arrival.action()==Action.ENTER_HUB
                && arrival.waypoint().x()==spawn.x() && arrival.waypoint().z()==spawn.z(),"guia leva à chegada existente");
        check(ExpeditionGuide.resolve(Place.HUB,null,0,0).route()==Route.SYNC
                && ExpeditionGuide.resolve(Place.HUB,live,0,0).route()==Route.SYNC
                && ExpeditionGuide.resolve(Place.MINE,sold,0,0).route()==Route.SYNC,"nunca instruir de outro lado da sincronização");
        var outbound=ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,spawn.x(),spawn.z());
        check(outbound.destination()==Destination.IRON && outbound.action()==Action.NONE
                && outbound.waypoint().equals(approach.get(1)),"primeira ida à direita, sem auto-teleporte");
        var iron=ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,88,0);
        check(iron.route()==Route.IRON_AT_TERMINAL && iron.waypoint().equals(approach.getLast())
                && MineLayout.hubPortal(iron.waypoint().x(),HubLayout.FLOOR+1,iron.waypoint().z())==Mine.IRON,
                "guia no terminal aponta para a soleira real do Ferro");
        check(ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,43,37).route()==Route.IRON_FROM_DOCK,
                "ida a partir do mercado usa o ramal reversível");
        check(ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,45,0).waypoint().equals(approach.get(4)),
                "no vão leste à frente da praça, não mande voltar ao cruzamento");
        check(ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,55,25).waypoint().equals(returnRoute.get(2))
                && ExpeditionGuide.resolve(Place.HUB,MiningRound.EMPTY,59,12).waypoint().equals(returnRoute.get(1)),
                "volta a pé da Doca não perde o ramal depois da borda do Mercado");
        check(ExpeditionGuide.destination(Place.HUB,pending)==Destination.MARKET
                && ExpeditionGuide.destination(Place.HUB,MiningRound.EMPTY)==Destination.IRON
                && ExpeditionGuide.destination(Place.HUB,sold)==Destination.NONE
                && ExpeditionGuide.destination(Place.MINE,pending)==Destination.NONE,
                "minimapa e Guia compartilham a classificação, inclusive venda/sincronização");
        var mining=ExpeditionGuide.resolve(Place.MINE,live,0,0);
        check(mining.route()==Route.MINE && mining.action()==Action.OPEN_RECEIPT && mining.destination()==Destination.NONE,
                "guia na mina oferece o recibo sem abrir outra dimensão");
        var returned=ExpeditionGuide.resolve(Place.HUB,pending,86,0);
        check(returned.destination()==Destination.MARKET && returned.action()==Action.OPEN_RECEIPT
                && returned.route()==Route.SELL_FROM_TERMINAL && returned.waypoint().equals(returnRoute.get(1)),
                "retorno segue oeste para o primeiro nó do ramal");
        var junction=ExpeditionGuide.resolve(Place.HUB,pending,59,0);
        check(junction.route()==Route.SELL_AT_JUNCTION && junction.waypoint().equals(returnRoute.get(2)),
                "só vira para sul depois de alcançar a bifurcação");
        check(ExpeditionGuide.resolve(Place.HUB,pending,57,25).route()==Route.SELL_TOWARD_DOCK
                && ExpeditionGuide.resolve(Place.HUB,pending,43,37).route()==Route.SELL_AT_DOCK,
                "chegada à Doca atualiza o texto sem perder a ação de recibo");
        var completed=ExpeditionGuide.resolve(Place.HUB,sold,86,0);
        check(completed.route()==Route.AFTER_SALE && completed.destination()==Destination.NONE
                && completed.action()==Action.OPEN_RECEIPT && sold.sold() && sold.payout()==42,
                "venda confirmada encerra rota e não toca no recibo");
        var recovered=ExpeditionGuide.resolve(Place.HUB,live.finish(30_000,Economy.PRICES),86,0);
        check(recovered.destination()==Destination.IRON && recovered.action()==Action.NONE,
                "rodada sem pagamento não manda vender");
        check(ExpeditionGuide.resolve(Place.HUB,other,86,0).route()==Route.AFTER_SALE
                && ExpeditionGuide.destination(Place.HUB,other)==Destination.NONE,
                "outras minas oferecem a mesma escolha depois da venda sem sugerir Ferro automaticamente");
    }
    private static void checkPreparation(MiningRound live,MiningRound pending,MiningRound sold,MiningRound other){
        var target=NexusNavigation.Target.WORKSHOP;
        check(ExpeditionGuide.destination(Place.HUB,sold)==Destination.NONE,"pós-venda começa sem impor rota");
        check(ExpeditionGuide.togglePreparation(Place.HUB,pending,null,pending.id(),target)==null
                && ExpeditionGuide.togglePreparation(Place.HUB,live,null,live.id(),target)==null
                && ExpeditionGuide.togglePreparation(Place.OTHER,sold,null,sold.id(),target)==null,
                "marcação apenas no HUB após venda real");
        check(ExpeditionGuide.togglePreparation(Place.HUB,sold,null,"outro",target)==null
                && ExpeditionGuide.togglePreparation(Place.HUB,sold,null,sold.id(),NexusNavigation.Target.SELL)==null,
                "recibo anterior ou destino não previsto não viram marca válidos");
        var mark=ExpeditionGuide.togglePreparation(Place.HUB,sold,null,sold.id(),target);
        var guided=ExpeditionGuide.resolve(Place.HUB,sold,43,37,mark);
        check(guided.route()==Route.PREPARE_WORKSHOP&&guided.destination()==Destination.WORKSHOP
                && guided.action()==Action.OPEN_RECEIPT && guided.waypoint().equals(NexusNavigation.route(target).getLast()),
                "Oficina no Guia e minimapa, sem ação de viajar ou comprar");
        check(ExpeditionGuide.togglePreparation(Place.HUB,sold,mark,sold.id(),target)==null,"mesma escolha remove marca");
        check(ExpeditionGuide.validPreparation(Place.HUB,other,mark)==null
                && ExpeditionGuide.destination(Place.HUB,pending,mark)==Destination.MARKET,"recibo novo e venda pendente não herdam marca");
        mark=ExpeditionGuide.togglePreparation(Place.HUB,sold,mark,sold.id(),NexusNavigation.Target.CURATOR);
        check(ExpeditionGuide.resolve(Place.HUB,sold,43,37,mark).route()==Route.PREPARE_CURATOR,"altera marca para comparar Arcanos");
        mark=ExpeditionGuide.togglePreparation(Place.HUB,other,mark,other.id(),NexusNavigation.Target.TERMINAL);
        check(ExpeditionGuide.resolve(Place.HUB,other,43,37,mark).route()==Route.PREPARE_TERMINAL,"marca Galeria em outra venda");
    }

    private static void checkPortalPlan(MiningRound live,MiningRound pending,MiningRound sold){
        int crystalLevel=ProgressionCatalog.requiredLevelMine(Mine.CRYSTAL.ordinal());
        var costs=java.util.Arrays.stream(Mine.values()).map(mine->mine==Mine.CRYSTAL?1739L:mine.unlockCost).toList();
        check(ExpeditionGuide.galleryRecommendation(null).isEmpty(),"sem custos sincronizados não há sinal de portal");
        check(ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(1,0,50,pending,costs)).isEmpty()
                &&ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(1,0,50,live,costs)).isEmpty(),"venda/rodada barra sugestão");
        var iron=ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(1,0,42,sold,costs)).orElseThrow();
        check(iron.mine()==Mine.IRON&&iron.readyToEnter(),"sem requisito do próximo, aponta ao último que está acessível");
        int fluxLevel=ProgressionCatalog.requiredLevelMine(Mine.FLUX.ordinal());
        var flux=ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(fluxLevel,1<<Mine.FLUX.ordinal(),0,sold,costs)).orElseThrow();
        check(flux.mine()==Mine.FLUX&&flux.readyToEnter(),"respeita desbloqueio avançado após repetir Ferro");
        var affordable=ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(crystalLevel,0,1739,sold,costs)).orElseThrow();
        check(affordable.mine()==Mine.CRYSTAL&&affordable.canUnlock()&&!affordable.readyToEnter(),"FC suficientes não abrem automaticamente");
        var purchased=ExpeditionGuide.galleryRecommendation(MineAccessPlan.of(crystalLevel,1<<Mine.CRYSTAL.ordinal(),0,sold,costs)).orElseThrow();
        check(purchased.mine()==Mine.CRYSTAL&&purchased.readyToEnter(),"o próximo já liberado pode aparecer sem saldo");
        var prepared=ExpeditionGuide.togglePreparation(Place.HUB,sold,null,sold.id(),NexusNavigation.Target.TERMINAL);
        var marked=ExpeditionGuide.resolve(Place.HUB,sold,43,37,prepared,purchased.mine());
        check(marked.destination()==Destination.TERMINAL&&marked.waypoint().equals(NexusNavigation.galleryRoute(Mine.CRYSTAL).approach())
                &&marked.action()==Action.OPEN_RECEIPT,"marca refine o ponto sem solicitar entrada");
        var neutral=ExpeditionGuide.resolve(Place.HUB,sold,43,37,null,purchased.mine());
        check(neutral.destination()==Destination.NONE&&neutral.waypoint()==null,"sem optar pela Galeria continua neutro");
    }

}
