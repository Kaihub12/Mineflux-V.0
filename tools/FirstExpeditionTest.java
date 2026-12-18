import br.com.mineflux.core.Economy;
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
        System.out.println("Primeira expedição: "+checks+" verificações aprovadas.");
    }
}
