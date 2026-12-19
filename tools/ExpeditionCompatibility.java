import br.com.mineflux.core.Economy;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.TutorialGuide;
import java.util.Map;

/** Mesma fixture compilada com os dois núcleos; não usa cliente nem salva perfil. */
public final class ExpeditionCompatibility {
    private static void require(boolean condition,String description) {
        if(!condition)throw new AssertionError(description);
    }

    public static void main(String[] args) {
        var start=new MiningRound("primeira",Mine.IRON.ordinal(),0,60_000,20,1,1,Map.of(),-1,0,false,"",0);
        var mined=start.collect(Map.of("minecraft:raw_iron",7),2_000);
        long wallet=100;
        for(long exitBonus:new long[]{0,FerroUnstableVein.BONUS}){
            var pending=mined.finish(30_000,Economy.PRICES,exitBonus);
            require(pending.pending()&&!pending.sold()&&pending.exitBonus()==exitBonus,
                    "finalizar não vende ou perde o extra da veia");
            require(pending.sell("outra")==pending,"recibo de outra rodada rejeitado");
            var sold=pending.sell("primeira");
            require(sold.sold()&&!sold.pending()&&sold.sell("primeira")==sold,"liquidar o mesmo recibo só uma vez");
            require(sold.resources().equals(mined.resources())&&sold.payout()==42+exitBonus,
                    "coleta, cotação e bônus da amostra reproduzível");
            require(!TutorialGuide.postSaleIron(pending,true)&&TutorialGuide.postSaleIron(sold,true)
                    &&!TutorialGuide.postSaleIron(sold,false),"orientação não se antecipa à liquidação no Nexus");
            long balance=Economy.saturatedAdd(wallet,sold.payout());
            System.out.printf("Primeira venda: coleta=%d, base=%d, extra=%d, antes=%d, pago=%d, depois=%d%n",
                    sold.used(),sold.baseValue(Economy.PRICES),sold.exitBonus(),wallet,sold.payout(),balance);
        }
        long bag=250,crystalPrice=1_739;
        require(TutorialGuide.shortfall(bag,249)==1&&TutorialGuide.shortfall(bag,250)==0,
                "faltante da mochila nas duas bordas");
        require(TutorialGuide.shortfall(Long.MAX_VALUE,1)==Long.MAX_VALUE-1,"sem truncar um valor de servidor grande");
        int level=ProgressionCatalog.requiredLevelMine(Mine.CRYSTAL.ordinal());
        int unlocked=1<<Mine.CRYSTAL.ordinal();
        var both=TutorialGuide.crystalGoal(level-1,0,crystalPrice-1,crystalPrice);
        var onlyLevel=TutorialGuide.crystalGoal(level-1,0,crystalPrice,crystalPrice);
        var onlyCoins=TutorialGuide.crystalGoal(level,0,crystalPrice-1,crystalPrice);
        var ready=TutorialGuide.crystalGoal(level,0,crystalPrice,crystalPrice);
        var purchased=TutorialGuide.crystalGoal(level,unlocked,0,crystalPrice);
        var free=TutorialGuide.crystalGoal(level,0,0,0);
        var freeLow=TutorialGuide.crystalGoal(level-1,0,0,0);
        require(both.missingLevels()==1&&both.missingCoins()==1&&!both.readyToEnter(),"mostrar as duas travas");
        require(!onlyLevel.readyToUnlock()&&!onlyCoins.readyToUnlock(),"satisfazer uma trava não substitui a outra");
        require(ready.readyToUnlock()&&!ready.readyToEnter(),"requisitos não equivalem a uma compra");
        require(purchased.readyToEnter()&&!purchased.readyToUnlock()&&purchased.missingCoins()==0,
                "portal já comprado permanece aberto sem saldo");
        require(free.readyToEnter()&&!freeLow.readyToEnter(),"custo configurado zero ainda respeita nível");
        System.out.printf("Metas: mochila faltante no limite=%d FC; Cristal nível %d, custo de teste %d FC, compra e acesso separados.%n",
                TutorialGuide.shortfall(bag,249),level,crystalPrice);
    }
}
