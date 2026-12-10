import br.com.mineflux.core.Balance;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Reproducible starting-economy model. Its mining rate and drop rolls are assumptions, not measurements. */
public final class EconomySim {
    private static final int TRIALS = 10_000;
    private static final int ROUND_SECONDS = 180;
    private static final int STARTING_CAPACITY = 128;
    private static final double BLOCKS_PER_MINUTE_AT_SPEED_ONE = 45.0;
    private static final double SERVICE_TOOL_SPEED = 0.60;
    private static final int BLOCKS_PER_ROUND =
            (int) Math.round(BLOCKS_PER_MINUTE_AT_SPEED_ONE * SERVICE_TOOL_SPEED * ROUND_SECONDS / 60.0);
    private static final long SAMPLE_SEED = 0x4D696E65466C7578L;

    private record Trial(double[] payouts, int[] accepted, int[] fullBags, int[] firstPurchaseRound) {}

    public static void main(String[] args) {
        List<String> pit = ironPit();
        Map<String, Integer> blockCounts = new LinkedHashMap<>();
        for (String block : pit) blockCounts.merge(block, 1, Integer::sum);
        int valuableBlocks = blockCounts.getOrDefault("minecraft:coal_ore", 0)
                + blockCounts.getOrDefault("minecraft:copper_ore", 0)
                + blockCounts.getOrDefault("minecraft:iron_ore", 0)
                + blockCounts.getOrDefault("minecraft:gold_ore", 0);
        double expectedValue = 0;
        double expectedUnits = 0;
        for (var entry : blockCounts.entrySet()) {
            double units = expectedDropUnits(entry.getKey());
            String item = switch (entry.getKey()) {
                case "minecraft:coal_ore" -> "minecraft:coal";
                case "minecraft:copper_ore" -> "minecraft:raw_copper";
                case "minecraft:iron_ore" -> "minecraft:raw_iron";
                case "minecraft:gold_ore" -> "minecraft:raw_gold";
                default -> "";
            };
            if (!item.isEmpty()) {
                expectedUnits += entry.getValue() * units;
                expectedValue += entry.getValue() * units * Economy.PRICES.get(item);
            }
        }

        System.out.printf("Modelo inicial — Ferro, %d tentativas/rodada, %d s, mochila %d%n",
                BLOCKS_PER_ROUND, ROUND_SECONDS, STARTING_CAPACITY);
        System.out.printf("Hipóteses: %.0f blocos/min a velocidade 1, serviço %.2fx; drops vanilla sem fortuna/cartas/equipamento.%n",
                BLOCKS_PER_MINUTE_AT_SPEED_ONE, SERVICE_TOOL_SPEED);
        System.out.printf("Poço gerado: %d blocos; %d (%.2f%%) contêm minério com drop valorizável.%n",
                pit.size(), valuableBlocks, 100.0 * valuableBlocks / pit.size());
        System.out.printf("Volume aleatório: %.2f FC/acerto; alvo perfeito em minério valorizável: %.2f FC/acerto e %.2f unidades (limite superior, sem tempo de busca).%n",
                expectedValue / pit.size(), expectedValue / valuableBlocks, expectedUnits / valuableBlocks);
        System.out.printf("Preços-base: carvão %d, cobre %d por unidade (2–5 por minério), ferro %d, ouro %d.%n",
                Economy.PRICES.get("minecraft:coal"), Economy.PRICES.get("minecraft:raw_copper"),
                Economy.PRICES.get("minecraft:raw_iron"), Economy.PRICES.get("minecraft:raw_gold"));

        Map<String, Long> goals = new LinkedHashMap<>();
        goals.put("Picareta Industrial", Gear.INDUSTRIAL.price);
        goals.put("Pacote de cartas", 225L);
        goals.put("Melhoria da mochila", 250L);
        goals.put("Melhoria de capacidade da árvore", ProgressionCatalog.upgrade("bag_capacity").baseCost());
        String[] goalNames = goals.keySet().toArray(String[]::new);

        double[] payoutTotals = new double[3];
        double[] acceptedTotals = new double[3];
        int[] fullBagTotals = new int[3];
        Map<String, int[]> purchaseRounds = new LinkedHashMap<>();
        goals.keySet().forEach(name -> purchaseRounds.put(name, new int[4]));
        List<Double> firstRoundPayouts = new ArrayList<>(TRIALS);

        Random trialsRandom = new Random(SAMPLE_SEED);
        for (int trialIndex = 0; trialIndex < TRIALS; trialIndex++) {
            Trial trial = simulateTrial(trialIndex, pit, goals, trialsRandom);
            for (int round = 0; round < 3; round++) {
                payoutTotals[round] += trial.payouts()[round];
                acceptedTotals[round] += trial.accepted()[round];
                fullBagTotals[round] += trial.fullBags()[round];
            }
            for (int goal = 0; goal < goals.size(); goal++) {
                int round = trial.firstPurchaseRound()[goal];
                purchaseRounds.get(goalNames[goal])[round]++;
            }
            firstRoundPayouts.add(trial.payouts()[0]);
        }

        System.out.printf("%nResultado médio em %d simulações independentes (sem bônus de progressão comprados):%n", TRIALS);
        for (int round = 0; round < 3; round++) {
            double meanPayout = payoutTotals[round] / TRIALS;
            double meanUnits = acceptedTotals[round] / TRIALS;
            System.out.printf("Rodada %d: recibo %.2f FC (%.2f FC/min ativo), %.2f unidades aceitas; mochila cheia em %.2f%%.%n",
                    round + 1, meanPayout, meanPayout / (ROUND_SECONDS / 60.0), meanUnits,
                    100.0 * fullBagTotals[round] / TRIALS);
        }
        firstRoundPayouts.sort(Comparator.naturalOrder());
        System.out.printf("Recibo da rodada 1: P10 %.0f, mediana %.0f, P90 %.0f FC.%n",
                percentile(firstRoundPayouts, 0.10), percentile(firstRoundPayouts, 0.50),
                percentile(firstRoundPayouts, 0.90));
        System.out.println("Rodadas para alcançar cada compra desde saldo zero (antes de debitar uma compra):");
        for (var entry : purchaseRounds.entrySet()) {
            int[] counts = entry.getValue();
            System.out.printf("- %s: 1 rodada %.2f%%, 2 rodadas %.2f%%, 3 rodadas %.2f%%, >3 rodadas %.2f%%.%n",
                    entry.getKey(), 100.0 * counts[1] / TRIALS, 100.0 * counts[2] / TRIALS,
                    100.0 * counts[3] / TRIALS, 100.0 * counts[0] / TRIALS);
        }
        System.out.printf("Curva aplicada: P(n)=ceil(P0 × %.2f^n); Industrial níveis 1→2→3→4: %d → %d → %d → %d FC.%n",
                Economy.COST_GROWTH_RATE, Gear.INDUSTRIAL.upgradeCost(1), Gear.INDUSTRIAL.upgradeCost(2),
                Gear.INDUSTRIAL.upgradeCost(3), Gear.INDUSTRIAL.upgradeCost(4));
        System.out.printf("Mochila tiers 0→1→2: %d → %d → %d FC (P0=250, padrão atual).%n",
                Economy.exponentialCost(250, 0), Economy.exponentialCost(250, 1),
                Economy.exponentialCost(250, 2));
        System.out.println("Nota: não inclui tempo de deslocamento/venda, configuração customizada, raridade, poderes ou latência.");
    }

    private static Trial simulateTrial(int trialIndex, List<String> pit, Map<String, Long> goals, Random random) {
        double[] payouts = new double[3];
        int[] accepted = new int[3];
        int[] fullBags = new int[3];
        int[] firstPurchaseRound = new int[goals.size()];
        long balance = 0;
        ProgressionData progression = ProgressionData.EMPTY;
        long roundStart = trialIndex * 1_000_000L;

        for (int roundIndex = 0; roundIndex < 3; roundIndex++) {
            MiningRound round = new MiningRound("sim-" + trialIndex + "-" + roundIndex, 0,
                    roundStart, roundStart + ROUND_SECONDS * 1000L, STARTING_CAPACITY,
                    1, 1, Map.of(), -1, 0, false, "", 0);
            for (int hit = 0; hit < BLOCKS_PER_ROUND; hit++) {
                Map<String, Integer> drops = dropsFor(pit.get(random.nextInt(pit.size())), random);
                round = round.collect(drops, roundStart + (hit + 1L) * 2000L);
            }
            round = round.finish(roundStart + ROUND_SECONDS * 1000L, Economy.PRICES);
            accepted[roundIndex] = round.used();
            payouts[roundIndex] = round.payout();
            fullBags[roundIndex] = round.used() == round.capacity() ? 1 : 0;

            ProgressionData.Gain gain = progression.gainExperience(
                    (long) round.used() * Balance.xpPerUnit(MineLayout.Mine.IRON.ordinal()));
            progression = gain.state();
            balance = Economy.saturatedAdd(balance, Economy.saturatedAdd(round.payout(), gain.rewardCoins()));
            int goalIndex = 0;
            for (long goal : goals.values()) {
                if (firstPurchaseRound[goalIndex] == 0 && balance >= goal) {
                    firstPurchaseRound[goalIndex] = roundIndex + 1;
                }
                goalIndex++;
            }
            roundStart += ROUND_SECONDS * 1000L;
        }
        return new Trial(payouts, accepted, fullBags, firstPurchaseRound);
    }

    private static Map<String, Integer> dropsFor(String block, Random random) {
        return switch (block) {
            case "minecraft:coal_ore" -> Map.of("minecraft:coal", 1);
            case "minecraft:copper_ore" -> Map.of("minecraft:raw_copper", 2 + random.nextInt(4));
            case "minecraft:iron_ore" -> Map.of("minecraft:raw_iron", 1);
            case "minecraft:gold_ore" -> Map.of("minecraft:raw_gold", 1);
            default -> Map.of();
        };
    }

    private static double expectedDropUnits(String block) {
        return switch (block) {
            case "minecraft:coal_ore", "minecraft:iron_ore", "minecraft:gold_ore" -> 1;
            case "minecraft:copper_ore" -> 3.5;
            default -> 0;
        };
    }

    private static List<String> ironPit() {
        List<String> blocks = new ArrayList<>();
        MineLayout.fillPit(MineLayout.Mine.IRON, 0x4D696E65466C7578L,
                (x, y, z, block) -> blocks.add(block));
        if (blocks.isEmpty()) throw new IllegalStateException("A geração do poço de Ferro não produziu blocos.");
        return List.copyOf(blocks);
    }

    private static double percentile(List<Double> sorted, double percentile) {
        return sorted.get((int) Math.floor((sorted.size() - 1) * percentile));
    }

    private EconomySim() {}
}
