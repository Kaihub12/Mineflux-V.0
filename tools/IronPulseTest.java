import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.IronPulse;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import java.util.Map;

public final class IronPulseTest {
    private static int checks;
    private static void check(boolean condition,String why) {
        if(!condition) throw new AssertionError(why);
        checks++;
    }
    public static void main(String[] args) {
        var iron=new MiningRound("iron",Mine.IRON.ordinal(),1000,11000,20,1,1,Map.of(),-1,0,false,"tool",0);
        var next=new MiningRound("new",Mine.IRON.ordinal(),1000,11000,20,1,1,Map.of(),-1,0,false,"tool",0);
        var crystal=new MiningRound("c",Mine.CRYSTAL.ordinal(),1000,11000,20,1,1,Map.of(),-1,0,false,"tool",0);
        var copper=Map.of("minecraft:raw_copper",1);
        var prices=Map.of("minecraft:raw_copper",8L);
        var collected=iron.collect(copper,2000);
        var ordinary=collected.finish(3000,prices);
        var timeout=collected.finish(11000,prices,FerroUnstableVein.BONUS);
        var physical=collected.finish(3000,prices,FerroUnstableVein.BONUS);
        var sold=physical.sell(physical.id());
        check(IronPulse.firstCollection(iron,collected),"primeiro cobre aceito na Ferro");
        check(!IronPulse.firstCollection(null,collected),"relogin sem anterior não é quebra");
        check(!IronPulse.firstCollection(iron,iron),"coleta negada ou espera");
        check(!IronPulse.firstCollection(collected,collected.collect(copper,3000)),"segunda coleta sem pulso");
        check(!IronPulse.firstCollection(collected,collected),"pacote repetido");
        check(!IronPulse.firstCollection(next,collected),"não mistura IDs");
        check(!IronPulse.firstCollection(iron,physical),"recibo não é coleta");
        check(!IronPulse.firstCollection(crystal,crystal.collect(copper,2000)),"não afeta outras minas");
        check(IronPulse.testimony(null)==0&&IronPulse.testimony(iron)==0&&IronPulse.testimony(MiningRound.EMPTY)==0,"sem bônus não mostra");
        check(IronPulse.testimony(ordinary)==0&&IronPulse.testimony(timeout)==0,"atalho e prazo não mostram bônus");
        check(IronPulse.testimony(physical)==FerroUnstableVein.BONUS&&physical.pending(),"usa bônus confirmado de recibo pendente");
        check(IronPulse.sameTestimony(physical,sold),"mesmo achado permanece consultável depois da venda");
        check(!IronPulse.sameTestimony(physical,next.collect(copper,2000).finish(3000,prices,FerroUnstableVein.BONUS)),"ID antigo não autoriza mesmo valor");
        check(!IronPulse.sameTestimony(physical,null)&&!IronPulse.sameTestimony(physical,ordinary),"sem recibo correspondente fecha");
        check(ordinary.payout()+IronPulse.testimony(physical)==physical.payout(),"consulta não acrescenta recompensa");
        check(IronPulse.beat(0,false,false)==IronPulse.Beat.RISE,"subida");
        check(IronPulse.beat(IronPulse.CRACK_MS,false,false)==IronPulse.Beat.CRACK,"rachadura");
        check(IronPulse.beat(IronPulse.GEM_MS,false,false)==IronPulse.Beat.GEM,"prisma");
        check(IronPulse.beat(IronPulse.REVEAL_MS,false,false)==IronPulse.Beat.RESULT,"resultado");
        check(IronPulse.beat(0,true,false)==IronPulse.Beat.RESULT,"movimento reduzido");
        check(IronPulse.beat(1,false,true)==IronPulse.Beat.RESULT,"pular no início");
        System.out.println("Pulso da Ferro: "+checks+" verificações.");
    }
}
