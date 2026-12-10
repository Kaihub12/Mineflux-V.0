package br.com.mineflux.core;

import br.com.mineflux.core.ProgressionCatalog.Effect;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import java.util.Map;

/** Fontes imutáveis capturadas na entrada. O recibo conserva somente os fatores de liquidação. */
public record MiningAttributes(Gear gear, int gearLevel, ProgressionData progression, CardAlbum deck, Synergy synergy) {
    private double bonus(Effect effect) {
        return progression.skillBonus(effect) + progression.upgradeBonus(effect);
    }

    private double hyperdrive() { return synergy == Synergy.HYPERDRIVE ? synergy.saleFactor : 1; }

    /** A velocidade própria do modelo já está aplicada no componente TOOL. */
    public double acceleration() {
        return Math.min(Balance.ACCELERATION_CAP,
                Economy.totalMultiplier(deck.factor(FluxCard.SPEED), 1 + bonus(Effect.SPEED), hyperdrive()));
    }
    public double speed() { return (gear == null ? 1 : gear.stats(gearLevel).speed()) * acceleration(); }
    public double power() { return gear == null ? 1 : 1 + (gearLevel + 1) / 2; }
    public double criticalChance() { return gear == null ? .05 : .05 + .02 * gearLevel; }
    public double cooldownReduction() { return cooldownReduction(progression); }

    public static double cooldownReduction(ProgressionData progression) {
        return Math.clamp(progression.skillBonus(Effect.COOLDOWN) + progression.upgradeBonus(Effect.COOLDOWN), 0, .85);
    }
    public int fortuneLevel() { return gear == Gear.CRYSTAL ? gear.stats(gearLevel).fortune() : 0; }
    public double fortuneBonus() { return Math.max(0, bonus(Effect.FORTUNE)); }
    public double luck() { return Math.max(0, bonus(Effect.RARE)); }

    public int area() {
        int base = gear == Gear.VOLCANIC ? gear.stats(gearLevel).radius() : 0;
        return (int)Math.min(3, Math.ceil((base + 1) * deck.factor(FluxCard.FRACTURE)
                * (1 + progression.skillBonus(Effect.AREA))) - 1);
    }

    public int chain() {
        int base = gear == Gear.ABYSSAL ? gear.stats(gearLevel).chainLimit() : 0;
        return (int)Math.min(32, Math.ceil((base + 1) * deck.factor(FluxCard.DOMINO)
                * (1 + progression.skillBonus(Effect.CHAIN))) - 1);
    }

    public MiningRound start(String id, int mine, long now, int seconds, int capacity,
                             double mineFactor, double bagFactor) {
        long duration = Math.max(1, (long)Math.ceil((seconds + bonus(Effect.DURATION))
                * deck.factor(FluxCard.TIME) * hyperdrive()));
        long end = Economy.saturatedAdd(now, Math.min(Long.MAX_VALUE / 1000, duration) * 1000L);
        return new MiningRound(id, mine, now, end, capacity, mineFactor,
                Economy.totalMultiplier(bagFactor, gear == null ? 1 : gear.stats(gearLevel).payout()),
                Map.of(), -1, 0, false, gear == null ? "" : gear.id, gearLevel, deck.sale(),
                1 + bonus(Effect.SALE), synergy == null ? 1 : synergy.saleFactor, synergy == null ? "" : synergy.id);
    }
}
