package br.com.mineflux.core;

import java.util.List;
import java.util.function.ToDoubleFunction;

/** Compara atributos estáticos já resolvidos, sem comprar, equipar, sortear ou estimar FC/min. */
public final class BuildComparison {
    private static final MiningPattern.Point ORIGIN = new MiningPattern.Point(0, 0, 0);

    public enum Direction { INCREASE, DECREASE, SAME }

    public enum Metric {
        // Relativa à picareta de serviço na mesma condição. Não é tempo para quebrar um bloco.
        SPEED(MiningAttributes::speed, MiningAttributes::acceleration, Balance.ACCELERATION_CAP),
        // O mesmo multiplicador de entrada da rodada, mas neutralizando a mina e o nível da mochila.
        SALE_MULTIPLIER(a -> a.start("preview", 0, 0, 1, 1, 1, 1).totalMultiplier()),
        // Teto geométrico elegível: inclui o alvo, mas não a corrente nem poderes temporários.
        AREA_TARGETS(BuildComparison::areaTargets, MiningAttributes::area, 3),
        CHAIN_LIMIT(MiningAttributes::chain, MiningAttributes::chain, 32),
        POWER(a -> a.power() + (a.deck().equipped(FluxCard.EXPANSION) > 0 ? 1 : 0)),
        CRITICAL_CHANCE(MiningAttributes::criticalChance, MiningAttributes::criticalChance, .50),
        FORTUNE_LEVEL(MiningAttributes::fortuneLevel),
        FORTUNE_BONUS(MiningAttributes::fortuneBonus),
        RARE_CHANCE(MiningAttributes::luck, MiningAttributes::luck, 1),
        COOLDOWN_REDUCTION(MiningAttributes::cooldownReduction, MiningAttributes::cooldownReduction, .85);

        private final ToDoubleFunction<MiningAttributes> value;
        private final ToDoubleFunction<MiningAttributes> limitedValue;
        private final double cap;

        Metric(ToDoubleFunction<MiningAttributes> value) {
            this(value, null, 0);
        }

        Metric(ToDoubleFunction<MiningAttributes> value, ToDoubleFunction<MiningAttributes> limitedValue, double cap) {
            this.value = value;
            this.limitedValue = limitedValue;
            this.cap = cap;
        }

        private boolean atCap(MiningAttributes attrs) {
            return limitedValue != null && limitedValue.applyAsDouble(attrs) >= cap;
        }
    }

    /** Deltas em unidades da própria métrica; chance/redução são frações, não ganhos relativos. */
    public record Change(Metric metric, double before, double after, boolean beforeAtCap, boolean afterAtCap) {
        public double delta() {
            double difference = after - before;
            // Descarta apenas erro numérico perto de zero, não arredonda valores reais para exibição.
            return Math.abs(difference) <= 4 * Math.ulp(Math.max(Math.abs(before), Math.abs(after))) ? 0 : difference;
        }

        /** Indica o sentido numérico, não se a troca é melhor para aquele jogador. */
        public Direction direction() {
            double change = delta();
            return change > 0 ? Direction.INCREASE : change < 0 ? Direction.DECREASE : Direction.SAME;
        }
    }

    /** Para telas que sincronizam somente a Oficina. Não mascara ausência de dados como build completa. */
    public static MiningAttributes toolOnly(Gear gear, int level, Arsenal arsenal) {
        return new MiningAttributes(gear, gear == null ? 0 : Math.clamp(level, 1, Gear.MAX_LEVEL),
                ProgressionData.EMPTY, CardAlbum.EMPTY, null, arsenal);
    }

    /** Os candidatos já devem ser válidos para o cenário escolhido pelo chamador. */
    public static List<Change> compare(MiningAttributes before, MiningAttributes after) {
        return java.util.Arrays.stream(Metric.values())
                .map(metric -> new Change(metric, metric.value.applyAsDouble(before), metric.value.applyAsDouble(after),
                        metric.atCap(before), metric.atCap(after)))
                .toList();
    }

    private static double areaTargets(MiningAttributes a) {
        return 1 + MiningPattern.toolArea(ORIGIN, MiningPattern.Axis.Z, MiningPattern.Axis.X,
                a.area(), a.wideOnly(), p -> true).size();
    }

    private BuildComparison() {}
}
