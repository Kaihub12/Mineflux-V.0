import br.com.mineflux.core.*;
import br.com.mineflux.core.MineLayout.Mine;
import java.util.Map;

public final class PaceHistoryTest {
    private static void require(boolean ok,String desc) { if (!ok) throw new AssertionError(desc); }

    private static MiningRound start(String id, Mine mine) {
        return new MiningRound(id,mine.ordinal(),0,180_000,128,1,1,Map.of(),-1,0,false,"",0);
    }

    public static void main(String[] args) {
        var pace = new ProgressionPace();
        var empty = pace.report(1,0);
        require(!empty.canEstimate() && empty.secondsTo(empty.nextLevel())==-1 && empty.nextLevel().remaining()==210
                && empty.nextMine().mine()==Mine.CRYSTAL && empty.nextMine().remaining()==1980, "metas sem histórico");
        var first = start("a", Mine.IRON);
        pace.observe(first,1,200);
        var collected = first.collect(Map.of("minecraft:raw_iron",50),1000);
        pace.observe(collected,2,190);
        var closed = collected.finish(20_000,Economy.PRICES);
        pace.observe(closed,2,190);
        pace.observe(closed,2,190);
        pace.observe(closed.sell("a"),2,190);
        var report = pace.report(2,190);
        require(report.xp()==200 && report.units()==50 && report.history().size()==1 && !report.canEstimate(),
                "subida, repetição, venda e amostra curta");
        var second = start("b", Mine.MAGMA);
        pace.observe(second,2,190);
        var finished = second.collect(Map.of("minecraft:raw_gold",24),2000).finish(180_000,Economy.PRICES);
        long income = Balance.miningExperience(24,Mine.MAGMA.ordinal(),1)+Balance.magmaSettlementTransition(second,finished);
        var advanced = new ProgressionData(2,190,0,Map.of(),Map.of()).gainExperience(income).state();
        pace.observe(finished,advanced.level(),advanced.experience());
        report = pace.report(advanced.level(),advanced.experience());
        require(advanced.level()==4 && report.xp()==992 && report.history().getFirst().xp()==792
                && report.history().getFirst().mine()==Mine.MAGMA, "vários níveis e reforço de encerramento");
        require(report.seconds()==200 && report.units()==74 && report.canEstimate()
                && Math.abs(report.xpPerMinute()-297.6)<1e-6 && Math.abs(report.unitsPerMinute()-22.2)<1e-6,
                "taxas ponderadas pela duração, sem média simples");
        require(report.nextMine().remaining()==788 && report.secondsTo(report.nextMine())==159
                && report.roundsTo(report.nextLevel())==2, "projeções arredondam para cima");
        for(int i=0;i<5;i++) {
            var attempt = start("empty-"+i,Mine.IRON);
            pace.observe(attempt,12,0);
            pace.observe(attempt.finish(30_000,Economy.PRICES),12,0);
        }
        var idle=pace.report(12,0);
        require(idle.history().size()==5 && idle.seconds()==150 && idle.xp()==0 && !idle.canEstimate()
                && idle.nextMine().mine()==Mine.GLACIAL, "janela móvel inclui tentativas sem ganho");
        pace.clear();
        pace.observe(closed,2,190);
        pace.observe(collected,2,190);
        pace.observe(closed,2,190);
        pace.observe(first,2,190);
        pace.observe(finished,4,10);
        pace.observe(first,2,190);
        pace.observe(first.finish(0,Economy.PRICES),2,190);
        require(pace.report(60,0).history().isEmpty() && pace.report(60,0).nextMine()==null,
                "reconexão, entrada parcial, outro recibo, duração zero e última mina");
        pace.observe(first,1,0);
        pace.observe(first.collect(Map.of("minecraft:raw_iron",256),1000).finish(30_000,Economy.PRICES),2,302);
        require(pace.report(2,302).history().getFirst().full() && pace.report(2,302).canEstimate(),
                "meta de trinta segundos e limite da mochila");
        System.out.println("Ritmo: rodadas, promoções, bônus, reconexão e previsões OK.");
    }
}
