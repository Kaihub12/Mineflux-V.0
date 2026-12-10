package br.com.mineflux.core;

import java.util.Locale;

/** Catálogo compartilhado entre servidor, oficina e tooltip. IDs persistentes. */
public enum Gear {
    INDUSTRIAL("industrial_pickaxe", Rarity.COMMON, 120, MineLayout.Mine.IRON, 0, 1.00, 0.05, 1.00),
    CRYSTAL("crystalline_pickaxe", Rarity.RARE, 700, MineLayout.Mine.CRYSTAL, 1, 0.95, 0.05, 1.08),
    VOLCANIC("volcanic_pickaxe", Rarity.EPIC, 1550, MineLayout.Mine.MAGMA, 2, 0.90, 0.04, 1.12),
    PLASMA("plasma_drill", Rarity.EPIC, 1850, MineLayout.Mine.CRYSTAL, 3, 1.50, 0.10, 1.10),
    ABYSSAL("abyssal_extractor", Rarity.LEGENDARY, 3400, MineLayout.Mine.MAGMA, 4, 0.95, 0.04, 1.16),
    QUANTUM("quantum_shredder", Rarity.MYTHIC, 5600, MineLayout.Mine.MAGMA, 5, 1.10, 0.06, 1.22);

    public static final int MAX_LEVEL = 5;

    public enum Rarity {
        COMMON(0xFFB8C6D2), RARE(0xFF65C8FF), EPIC(0xFFC48FFF),
        LEGENDARY(0xFFFFBA56), MYTHIC(0xFFFF83CC);

        public final int color;
        Rarity(int color) { this.color = color; }
        public String key() { return "gear.mineflux.rarity." + name().toLowerCase(Locale.ROOT); }
    }

    public record Stats(double speed, double payout, int fortune, double procChance, int radius, int chainLimit) {}

    public final String id;
    public final Rarity rarity;
    public final long price;
    public final MineLayout.Mine requiredMine;
    public final int requiredBagTier;
    private final double speed, speedStep, payout;

    Gear(String id, Rarity rarity, long price, MineLayout.Mine requiredMine, int requiredBagTier,
         double speed, double speedStep, double payout) {
        this.id = id;
        this.rarity = rarity;
        this.price = price;
        this.requiredMine = requiredMine;
        this.requiredBagTier = requiredBagTier;
        this.speed = speed;
        this.speedStep = speedStep;
        this.payout = payout;
    }

    public static Gear byId(String id) {
        for (Gear gear : values()) if (gear.id.equals(id)) return gear;
        return null;
    }

    public Stats stats(int level) {
        int rank = Math.clamp(level, 1, MAX_LEVEL);
        return new Stats(speed + speedStep * (rank - 1), payout + 0.025 * (rank - 1),
                this == CRYSTAL ? 1 + (rank - 1) / 2 : 0,
                this == CRYSTAL ? (25 + 10 * (rank - 1)) / 100.0
                        : this == QUANTUM ? (12 + 5 * (rank - 1)) / 100.0 : 0,
                this == VOLCANIC ? (rank < 4 ? 1 : 2) : 0,
                this == ABYSSAL ? 4 + 2 * (rank - 1) : 0);
    }

    public long upgradeCost(int level) {
        if (level < 1 || level >= MAX_LEVEL) return Long.MAX_VALUE;
        return Economy.exponentialCost(price, level - 1);
    }

    public int bonusCount(int count, int level, double roll) {
        if (roll >= stats(level).procChance()) return count;
        return this == CRYSTAL ? count + 1 : count * 2;
    }
}
