import br.com.mineflux.core.Balance;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Calibrates accepted units, not clicks, under fixed synthetic round scenarios. */
public final class ProgressionPaceTest {
    private static final int CAPACITY=128;
    private static final int[] MARKS={2,5,12,20,30};
    private static int checks;
    private static void check(boolean condition,String description) {
        checks++;
        if(!condition)throw new AssertionError(description);
    }

    private static int loot(String block,Random random) {
        return switch(block) {
            case "minecraft:copper_ore","minecraft:deepslate_copper_ore" -> 2+random.nextInt(4);
            case "minecraft:redstone_ore","minecraft:deepslate_redstone_ore" -> 4+random.nextInt(2);
            case "minecraft:lapis_ore","minecraft:deepslate_lapis_ore" -> 4+random.nextInt(6);
            case "minecraft:glowstone" -> 2+random.nextInt(3);
            case "minecraft:coal_ore","minecraft:iron_ore","minecraft:deepslate_iron_ore",
                    "minecraft:gold_ore","minecraft:deepslate_gold_ore","minecraft:diamond_ore",
                    "minecraft:deepslate_diamond_ore","minecraft:emerald_ore","minecraft:deepslate_emerald_ore",
                    "minecraft:nether_quartz_ore","minecraft:ancient_debris" -> 1;
            default -> 0;
        };
    }

    private static List<String> samplePit(Mine mine) {
        var samples=new ArrayList<String>();
        for(int seed=0;seed<4;seed++)
            MineLayout.fillPit(mine,0x4d465850L+97*seed,(x,y,z,b)->samples.add(b));
        return samples;
    }

    private static int[] expectedRoundUnits(int hits) {
        var means=new int[Mine.values().length];
        for(var mine:Mine.values()) {
            var pit=samplePit(mine);
            var random=new Random(0x4d465850L+hits+mine.ordinal());
            long sum=0;
            int samples=4096;
            for(int trial=0;trial<samples;trial++){
                int count=0;
                for(int n=0;n<hits && count<CAPACITY;n++)
                    count+=loot(pit.get(random.nextInt(pit.size())),random);
                sum+=Math.min(CAPACITY,count);
            }
            means[mine.ordinal()]=(int)Math.round(sum/(double)samples);
        }
        return means;
    }

    /** Máscara teórica: muda de mina na próxima rodada assim que o nível deixa.
     * Não simula saldo, compra, caminhada nem equipamento. */
    private static int[] markRounds(int[] units,boolean calibrated) {
        var state=ProgressionData.EMPTY;
        var marks=new int[MARKS.length];
        int next=0;
        for(int round=1;next<MARKS.length;round++){
            if(round>=5000)throw new AssertionError("modelo não chega ao nível seguinte");
            var current=Mine.IRON;
            for(var candidate:Mine.values())
                if(state.level()>=ProgressionCatalog.requiredLevelMine(candidate.ordinal()))current=candidate;
            int mine=current.ordinal();
            long xp=calibrated?completedExperience(units[mine],current):units[mine]*(2L+2L*mine);
            state=state.gainExperience(xp).state();
            while(next<MARKS.length && state.level()>=MARKS[next])marks[next++]=round;
        }
        return marks;
    }

    private static void pacing(int attemptsPerMinute) {
        int[] units=expectedRoundUnits(attemptsPerMinute*3);
        int[] old=markRounds(units,false);
        int[] now=markRounds(units,true);
        System.out.printf("%d tentativas/min · unidades aceitas %s · rodadas L%s: %s → %s%n",
                attemptsPerMinute,Arrays.toString(units),Arrays.toString(MARKS),Arrays.toString(old),Arrays.toString(now));
        for(int i=0;i<MARKS.length;i++)check(now[i]<old[i],"chegar mais cedo sem trocar limiar: "+MARKS[i]);
        check(now[0]==1,"primeira escolha de trilha em uma rodada modelada");
        check(now[1]>=4&&now[1]<=9,"Ferro continua pedindo mais de uma rodada, sem prender iniciantes");
        double crystal=completedExperience(units[Mine.CRYSTAL.ordinal()],Mine.CRYSTAL);
        double magma=completedExperience(units[Mine.MAGMA.ordinal()],Mine.MAGMA);
        check(magma>=.90*crystal && magma<=1.85*crystal,"Magma não derruba nem dispara XP por rodada no cenário de volume");
    }

    private static MiningRound round(Mine mine,int units,int seconds) {
        return new MiningRound("pacing-"+mine.name(),mine.ordinal(),0,seconds*1000L,CAPACITY,1,1,
                Map.of("minecraft:raw_gold",units),-1,0,false,"",0);
    }

    private static long completedExperience(int units,Mine mine) {
        var before=round(mine,units,180);
        return Balance.miningExperience(units,mine.ordinal(),1)
                +Balance.magmaSettlementTransition(before,before.finish(180_000,Economy.PRICES));
    }

    public static void main(String[] args) {
        check(Balance.miningExperience(0,0,1.5)==0 && Balance.miningExperience(-1,0,1)==0,
                "sem XP para itens não aceitos");
        check(Balance.miningExperience(10,Mine.CRYSTAL.ordinal(),1.5)==90,"multiplicador de carta continua aplicado");
        check(Balance.miningExperience(10,Mine.CRYSTAL.ordinal(),.8)==48,"fator desfavorável também continua aplicado");
        check(Balance.miningExperience(Integer.MAX_VALUE,Mine.FLUX.ordinal(),Double.MAX_VALUE)==Long.MAX_VALUE,
                "saturação protege multiplicadores extremos");
        int magma=Mine.MAGMA.ordinal();
        var before=round(Mine.MAGMA,24,180);
        var eligible=before.finish(90_000,Economy.PRICES);
        check(Balance.miningExperience(24,magma,1)==168 && Balance.miningExperience(24,magma,1.5)==252,
                "coleta imediata concede somente a base, preservando o fator");
        check(Balance.magmaSettlementTransition(before,before.finish(89_999,Economy.PRICES))==0,
                "repetir rodada com menos de 90 segundos não paga bônus e mantém XP-base");
        check(Balance.magmaSettlementExperience(eligible)==312 && Balance.magmaSettlementTransition(before,eligible)==312,
                "90 dos 180 segundos pagam só metade do teto");
        check(Balance.magmaSettlementTransition(before,before.finish(180_000,Economy.PRICES))==624,
                "180 segundos pagam o teto da faixa");
        check(Balance.magmaSettlementTransition(before,before.finish(999_000,Economy.PRICES))==624,
                "um timeout normal suficientemente longo pode receber o mesmo crédito");
        var shortRound=round(Mine.MAGMA,24,80);
        check(Balance.magmaSettlementTransition(shortRound,shortRound.finish(79_999,Economy.PRICES))==0,
                "configuração mais curta só paga após sua duração normal completa");
        var shortFinished=shortRound.finish(999_000,Economy.PRICES);
        check(shortFinished.duration()==80 && Balance.magmaSettlementTransition(shortRound,shortFinished)==624,
                "timeout atrasado não alonga a sessão e a escala do reforço fica limitada");
        var longRound=round(Mine.MAGMA,24,360);
        check(Balance.magmaSettlementTransition(longRound,longRound.finish(90_000,Economy.PRICES))==156,
                "o denominador é o tempo real configurado, não 180 segundos fixos");
        check(Balance.magmaSettlementTransition(eligible,eligible.finish(180_000,Economy.PRICES))==0
                && Balance.magmaSettlementTransition(eligible,eligible.sell(eligible.id()))==0,
                "não há segunda transição em reabertura, fim repetido ou venda");
        var empty=round(Mine.MAGMA,0,180);
        check(Balance.magmaSettlementTransition(empty,empty.finish(90_000,Economy.PRICES))==0,"espera vazia não paga");
        var full=round(Mine.MAGMA,128,180);
        check(Balance.magmaSettlementTransition(full,full.finish(90_000,Economy.PRICES))==312,"mochila cheia não aumenta o reforço");
        var iron=round(Mine.IRON,24,180);
        check(Balance.magmaSettlementTransition(iron,iron.finish(90_000,Economy.PRICES))==0,"só Magma tem o reforço");
        check(completedExperience(128,Mine.MAGMA)<completedExperience(128,Mine.GLACIAL),
                "com mochila cheia, Glacial já supera Magma sem bônus de carta");
        var established=new ProgressionData(8,2510,2,Map.of("speed_1",1,"speed_2",1),Map.of("bag_capacity",2));
        check(established.gainExperience(0).state()==established,"nenhuma migração, reajuste ou rebaixamento retroativo");
        check(established.experienceForNextLevel()==2520,"limiar original preservado");
        var gain=established.gainExperience(10);
        check(gain.state().level()==9 && gain.state().experience()==0 && gain.state().skills().equals(established.skills())
                && gain.state().upgrades().equals(established.upgrades()) && gain.rewardCoins()==1855,
                "nível, pontos investidos, upgrades e recompensa legada");
        for(var path:ProgressionCatalog.Path.values()){
            var nodes=ProgressionCatalog.nodes(path);
            check(nodes.size()==8&&nodes.stream().mapToInt(ProgressionCatalog.Node::pointCost).sum()==13,
                    "mesmo custo total para cada especialização");
            check(nodes.getFirst().requiredLevel()==2 && nodes.getFirst().pointCost()==1,
                    "primeiro ponto escolhe qualquer trilha");
        }
        pacing(27);
        pacing(45);
        System.out.println("Progressão: "+checks+" verificações; modelo de 180 s, 128 espaços, sem FC, cartas, fortuna ou deslocamento.");
    }
}
