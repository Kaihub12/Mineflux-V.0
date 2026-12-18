import br.com.mineflux.core.Economy;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** FluxCoins somente: o mesmo conjunto de amostras cobra os custos anteriores e os candidatos. */
public final class RoundEconomySim {
    private static final int TRIALS = 2_048, PIT_SEEDS = 8, MINUTES = 3;
    private static final long ROUND_MS = MINUTES * 60_000L;
    private static final long[] LEGACY_COST = {0,500,2_500,12_000,55_000,250_000,1_250_000,7_500_000};
    private static final int BASE_BAG = 128, BAG_STEP = 96;
    private static final double BAG_MULT = .10;
    private static final long FIRST_BAG = 250;
    private static final long SEED = 72142051;
    private static final String AIR = "";

    private record Case(String label,int hitsPerMinute,int tier,int fortune,double sale) {
        int cap() { return BASE_BAG + tier * BAG_STEP; }
        double bag() { return 1 + tier * BAG_MULT; }
        int hits() { return MINUTES * hitsPerMinute; }
        Case carry() { return new Case("compra mochila primeiro", hitsPerMinute, tier+1, fortune, sale); }
    }
    private record Result(long payment,long legacyPayment,boolean full) {}
    private record Ore(String item,int count) {}
    private static final Case[] CASES = {
        new Case("Serviço: 27/min, mochila 0, sem Fortuna",27,0,0,1),
        new Case("Controle: 45/min, mochila 2, sem Fortuna",45,2,0,1),
        new Case("Controle: 45/min, mochila 2, Fortuna II",45,2,2,1),
        new Case("Especializado: 45/min, mochila 5, Fortuna II, venda hipotética ×4",45,5,2,4),
    };

    public static void main(String... args) {
        var mines=MineLayout.Mine.values();
        var pits=generate(mines);
        verifyCovered(pits);
        System.out.println("Amostragem sem reposição do poço real; 8 sementes/2.048 provas por caso.");
        System.out.println("180 s/rodada; tentativas fixas, sem mirar minérios, sem XP, contratos, poderes, deslocamento ou custo de build.");
        System.out.println("Fortuna modelada separadamente; ×4 é sensibilidade, não medição em uma build/sessão real.");
        for(var c:CASES){
            long[] medians=new long[mines.length];
            System.out.println("\n"+c.label());
            System.out.printf("%-12s %9s %9s %9s %10s %10s %s%n","Mina","P10","P50","P90","FC/min ant","FC/min novo","Cheia");
            for (var mine:mines){
                int m=mine.ordinal(),full=0;
                long[] payments=new long[TRIALS];
                double total=0,legacyTotal=0;
                for(int t=0;t<TRIALS;t++){
                    var result=sample(mine,pits.get(m).get(t%PIT_SEEDS),c,t);
                    total+=result.payment();
                    legacyTotal+=result.legacyPayment();
                    payments[t]=result.payment();
                    if(result.full())full++;
                }
                Arrays.sort(payments);
                medians[m]=percentile(payments,.5);
                System.out.printf("%-12s %9d %9d %9d %10.1f %10.1f %.1f%%%n",mine.name(),percentile(payments,.1),
                        medians[m],percentile(payments,.9),legacyTotal/(TRIALS*MINUTES),total/(TRIALS*MINUTES),100.*full/TRIALS);
            }
            System.out.println("Rodadas equivalentes no nível anterior, de saldo zero, por mediana (anteriores → candidatos):");
            for(int i=1;i<mines.length;i++)System.out.printf("%s %d→%d%s",mines[i].name(),
                    ceilRuns(LEGACY_COST[i],medians[i-1]),ceilRuns(currentCost(mines[i]),medians[i-1]),
                    i==mines.length-1?"\n":" | ");
        }
        ironPurchase(mines[0],pits.getFirst(),27);
        ironPurchase(mines[0],pits.getFirst(),45);
    }

    private static long currentCost(MineLayout.Mine mine) { return mine.unlockCost; }

    private static List<List<List<String>>> generate(MineLayout.Mine[] mines) {
        var all=new ArrayList<List<List<String>>>();
        for(var mine:mines){
            var variations=new ArrayList<List<String>>();
            for (int i=0;i<PIT_SEEDS;i++){
                var blocks=new ArrayList<String>();
                MineLayout.fillPit(mine,SEED+i,(x,y,z,block)->blocks.add(block));
                variations.add(List.copyOf(blocks));
            }
            all.add(List.copyOf(variations));
        }
        return List.copyOf(all);
    }

    private static void verifyCovered(List<List<List<String>>> pits) {
        var blocks=new HashSet<String>();
        for(var mine:pits)for(var pit:mine)blocks.addAll(pit);
        for(var block:blocks)roll(block,0,new Random(SEED));
    }

    private static Result sample(MineLayout.Mine mine,List<String> pit,Case c,int trial) {
        var targets=new Random(SEED+trial*113L+mine.ordinal()*2707L);
        var drops=new Random(SEED*7+trial*47L+mine.ordinal()*3719L);
        var seen=new HashSet<Integer>();
        var bag=new HashMap<String,Integer>();
        int used=0;
        for(int i=0;i<c.hits()&&used<c.cap();i++){
            int index;
            do { index=targets.nextInt(pit.size()); } while(!seen.add(index));
            var ore=roll(pit.get(index),c.fortune(),drops);
            int accepted=Math.min(c.cap()-used,ore.count());
            if(accepted==0)continue;
            used+=accepted;
            bag.merge(ore.item(),accepted,Integer::sum);
        }
        var round=new MiningRound("sim",mine.ordinal(),0,ROUND_MS,c.cap(),Economy.defaultMineMultiplier(mine),c.bag(),
                bag,-1,0,false,"",0,c.sale()).finish(ROUND_MS,Economy.PRICES);
        long legacy = Economy.payout(round.baseValue(Economy.PRICES),
                Economy.totalMultiplier(1+mine.ordinal()*.25,c.bag(),c.sale()));
        return new Result(round.payout(),legacy,used==c.cap());
    }

    private static Ore roll(String id,int fortune,Random rand) {
        int multiplier=Math.max(1,rand.nextInt(fortune+2));
        int qty=rand.nextInt(60);
        return switch(id.substring("minecraft:".length())){
            case "coal_ore" -> new Ore("minecraft:coal",multiplier);
            case "copper_ore" -> new Ore("minecraft:raw_copper",(2+qty%4)*multiplier);
            case "iron_ore" -> new Ore("minecraft:raw_iron",multiplier);
            case "gold_ore", "deepslate_gold_ore" -> new Ore("minecraft:raw_gold",multiplier);
            case "diamond_ore", "deepslate_diamond_ore" -> new Ore("minecraft:diamond",multiplier);
            case "emerald_ore", "deepslate_emerald_ore" -> new Ore("minecraft:emerald",multiplier);
            case "nether_quartz_ore" -> new Ore("minecraft:quartz",multiplier);
            case "lapis_ore", "deepslate_lapis_ore" -> new Ore("minecraft:lapis_lazuli",(4+qty%6)*multiplier);
            case "redstone_ore", "deepslate_redstone_ore" -> new Ore("minecraft:redstone",4+qty%2+rand.nextInt(fortune+1));
            case "glowstone" -> new Ore("minecraft:glowstone_dust",Math.min(4,2+qty%3+rand.nextInt(fortune+1)));
            case "ancient_debris" -> new Ore("minecraft:ancient_debris",1);
            case "stone", "andesite", "calcite", "smooth_basalt", "blackstone", "basalt", "magma_block", "packed_ice",
                    "blue_ice", "deepslate", "amethyst_block", "purpur_block" -> new Ore(AIR,0);
            default -> throw new IllegalStateException("Modelo sem drop definido: "+id);
        };
    }

    private static void ironPurchase(MineLayout.Mine iron,List<List<String>> pits,int hits) {
        var c=new Case("Ferro",hits,0,0,1);
        var upgraded=c.carry();
        var crystal=MineLayout.Mine.CRYSTAL;
        long[] direct=new long[TRIALS], bagFirst=new long[TRIALS], legacyBagFirst=new long[TRIALS];
        for(int i=0;i<TRIALS;i++){
            direct[i]=getCrystal(iron,pits,c,upgraded,i,currentCost(crystal),false);
            bagFirst[i]=getCrystal(iron,pits,c,upgraded,i,currentCost(crystal),true);
            legacyBagFirst[i]=getCrystal(iron,pits,c,upgraded,i,LEGACY_COST[crystal.ordinal()],true);
        }
        Arrays.sort(direct);Arrays.sort(bagFirst);Arrays.sort(legacyBagFirst);
        System.out.printf("Ferro %d/min, saldo zero: mediana para Cristal direto %d; mochila %d FC antes: %d→%d rodadas; P90 %d.%n",
                hits,percentile(direct,.5),FIRST_BAG,percentile(legacyBagFirst,.5),percentile(bagFirst,.5),percentile(bagFirst,.9));
    }

    private static int getCrystal(MineLayout.Mine iron,List<List<String>> pits,Case c,Case upgraded,
                                  int trial,long target,boolean bagFirst) {
        long wallet=0;
        boolean bought=!bagFirst;
        for(int round=1;round<=30;round++){
            int seed=trial*37+round;
            wallet+=sample(iron,pits.get(seed%PIT_SEEDS),bought&&bagFirst?upgraded:c,seed).payment();
            if(!bought&&wallet>=FIRST_BAG){wallet-=FIRST_BAG;bought=true;}
            if(bought&&wallet>=target)return round;
        }
        return 31;
    }

    private static long percentile(long[] sorted,double part){return sorted[(int)(part*(sorted.length-1))];}
    private static long ceilRuns(long target,long payout){return payout>0 ? (target+payout-1)/payout : Long.MAX_VALUE;}
    private RoundEconomySim() {}
}
