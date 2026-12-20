package br.com.mineflux.core;

import br.com.mineflux.core.ProgressionCatalog.Effect;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import java.util.Map;

/** Fontes imutáveis capturadas na entrada. O recibo conserva somente os fatores de liquidação. */
public record MiningAttributes(Gear gear, int gearLevel, ProgressionData progression, CardAlbum deck,
                               Synergy synergy, Arsenal arsenal) {
    public MiningAttributes(Gear gear, int gearLevel, ProgressionData progression, CardAlbum deck, Synergy synergy) {
        this(gear, gearLevel, progression, deck, synergy, Arsenal.EMPTY);
    }

    public MiningAttributes {
        arsenal = arsenal == null ? Arsenal.EMPTY : arsenal;
    }

    private double bonus(Effect effect) {
        return progression.skillBonus(effect) + progression.upgradeBonus(effect);
    }

    private double hyperdrive() { return synergy == Synergy.HYPERDRIVE ? synergy.saleFactor : 1; }

    /** A velocidade própria do modelo já está aplicada no componente TOOL. */
    public double acceleration() {
        return Math.min(Balance.ACCELERATION_CAP,
                Economy.totalMultiplier(deck.factor(FluxCard.SPEED), 1 + bonus(Effect.SPEED), hyperdrive(),
                        arsenal.speedFactor(gear)));
    }
    public double speed() { return (gear == null ? 1 : gear.stats(gearLevel).speed()) * acceleration(); }
    public double power() { return gear == null ? 1 : 1 + (gearLevel + 1) / 2; }
    public double criticalChance() {
        return Math.min(.5, (gear == null ? .05 : .05 + .02 * gearLevel) + arsenal.criticalBonus(gear) + deck.boundedBonus(FluxCard.JUSTICE,.20));
    }
    public int comboWindow(int base) { return base+(int)Math.round(base*deck.boundedBonus(FluxCard.STAR,.50)); }
    public double cooldownReduction() {
        return Math.clamp(cooldownReduction(progression) + arsenal.cooldownBonus(gear), 0, .85);
    }

    public static double cooldownReduction(ProgressionData progression) {
        return Math.clamp(progression.skillBonus(Effect.COOLDOWN) + progression.upgradeBonus(Effect.COOLDOWN), 0, .85);
    }
    public int fortuneLevel() { return gear == Gear.CRYSTAL ? gear.stats(gearLevel).fortune() : 0; }
    public double fortuneBonus() { return Math.max(0, bonus(Effect.FORTUNE)); }
    public double luck() { return Math.min(1, Math.max(0, bonus(Effect.RARE)) + arsenal.rareBonus(gear)); }

    /** Limites da passiva. Um poder ativado com energia usa seu próprio desenho. */
    public static final int MAX_AREA_TARGETS = 13;
    public static final int MAX_EXTRAS = 18;

    public static boolean canStudyPower(Gear equipped, int level) {
        return (equipped == Gear.VOLCANIC || equipped == Gear.ABYSSAL)
                && level >= ProgressionCatalog.requiredLevelGear(equipped.id);
    }

    public static boolean canLearn(ProgressionData data, ProgressionCatalog.Node node, Gear equipped) {
        return ProgressionCatalog.canBuy(data, node)
                && (node.path() != ProgressionCatalog.Path.DESTRUCTION || canStudyPower(equipped, data.level()));
    }

    public static Synergy activeSynergy(ProgressionData data, GearLoadout loadout, CardAlbum album) {
        for (Synergy synergy : ProgressionCatalog.activeSynergies(data, loadout, album)) {
            if (synergy.path != ProgressionCatalog.Path.DESTRUCTION) return synergy;
            if (!canStudyPower(loadout.active(), data.level())) continue;
            long learned = ProgressionCatalog.nodes(synergy.path).stream()
                    .filter(n -> data.skillRank(n.id()) > 0 && data.level() >= n.requiredLevel()).count();
            if (learned >= synergy.requiredNodes) return synergy;
        }
        return null;
    }

    /** Nunca transforma uma porcentagem em raio. Cartas melhoram apenas a ferramenta correspondente. */
    public static int cardExtras(CardAlbum deck, FluxCard card) {
        return cardExtras(deck.factor(card));
    }

    public static int cardExtras(double factor) {
        return (int)Math.round(2 * Math.clamp(factor - 1, 0, 2));
    }

    public static int volcanicTargets(int rank) {
        return 4 + Math.clamp(rank, 1, Gear.MAX_LEVEL);
    }

    /** Quantidade no golpe comum, incluindo o centro. Sem talentos sorteados nem sinergia temporária. */
    public int areaTargets() { return areaTargets(1, null); }

    public int areaTargets(double roll, Synergy triggered) {
        int wide = arsenal.areaBonus(gear) * 2;
        if (gear != Gear.VOLCANIC) return 1 + wide;
        return Math.min(MAX_AREA_TARGETS, volcanicTargets(gearLevel) + wide + cardExtras(deck, FluxCard.FRACTURE)
                + (roll < powerChance(Effect.AREA) ? 2 : 0) + (triggered == Synergy.ERUPTION ? 2 : 0));
    }

    public int chain() { return chain(1, null); }

    public int chain(double roll, Synergy triggered) {
        if (gear != Gear.ABYSSAL) return 0;
        return Math.min(MAX_EXTRAS, gear.stats(gearLevel).chainLimit() + cardExtras(deck, FluxCard.DOMINO)
                + (roll < powerChance(Effect.CHAIN) ? 2 : 0)
                + (triggered == Synergy.ABYSSAL_COLLAPSE ? triggered.extraChain : 0));
    }

    public MiningPattern.Passive passive(boolean ore, Synergy triggered, java.util.function.DoubleSupplier random) {
        double roll = canStudyPower(gear, progression.level()) ? random.getAsDouble() : 1;
        boolean blast = deck.equipped(FluxCard.UNSTABLE) > 0 && deck.proc(FluxCard.UNSTABLE, random.getAsDouble());
        return new MiningPattern.Passive(areaTargets(roll, triggered), ore ? chain(roll, triggered) : 0,
                blast, (int)deck.boundedBonus(FluxCard.SINGULARITY, 8));
    }

    private double powerChance(Effect effect) {
        // Perfis antigos podem guardar uma chave com rank zero. Só os nós aprendidos contam.
        if (!canStudyPower(gear, progression.level())) return 0;
        double chance = 0;
        for (var entry : progression.skills().entrySet()) {
            var node = ProgressionCatalog.node(entry.getKey());
            if (entry.getValue() > 0 && node != null && node.effect() == effect
                    && progression.level() >= node.requiredLevel()) chance += node.amount();
        }
        return chance;
    }

    public MiningRound start(String id, int mine, long now, int seconds, int capacity,
                             double mineFactor, double bagFactor) {
        long duration = Math.max(1, (long)Math.ceil((seconds + bonus(Effect.DURATION))
                * hyperdrive()));
        long end = Economy.saturatedAdd(now, Math.min(Long.MAX_VALUE / 1000, duration) * 1000L);
        return new MiningRound(id, mine, now, end, capacity, mineFactor,
                Economy.totalMultiplier(bagFactor, gear == null ? 1 : gear.stats(gearLevel).payout(),
                        arsenal.saleFactor(gear)),
                Map.of(), -1, 0, false, gear == null ? "" : gear.id, gearLevel, deck.sale(),
                1 + bonus(Effect.SALE), synergy == null ? 1 : synergy.saleFactor, synergy == null ? "" : synergy.id);
    }
}
