package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Regras de economia sem dependência do Minecraft. */
public final class Economy {
    /** Preço base por item, em fluxcoins. */
    public static final Map<String, Long> PRICES = new LinkedHashMap<>();
    static {
        PRICES.put("minecraft:coal", 2L);
        PRICES.put("minecraft:raw_copper", 3L);
        PRICES.put("minecraft:raw_iron", 6L);
        PRICES.put("minecraft:redstone", 4L);
        PRICES.put("minecraft:lapis_lazuli", 5L);
        PRICES.put("minecraft:raw_gold", 12L);
        PRICES.put("minecraft:amethyst_shard", 15L);
        PRICES.put("minecraft:diamond", 60L);
        PRICES.put("minecraft:emerald", 80L);
    }

    /** Multiplicadores acumulam por produto: 2 x 2 x 3 = 12. */
    public static double totalMultiplier(double... multipliers) {
        double total = 1.0;
        for (double m : multipliers) total = Math.min(1.0e12, total * Math.max(0.0, m));
        return total;
    }

    public static long payout(long baseValue, double multiplier) {
        return (long) Math.floor(baseValue * multiplier);
    }

    public static long saturatedAdd(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    private Economy() {}
}
