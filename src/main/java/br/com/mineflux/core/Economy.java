package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Regras de economia sem dependência do Minecraft. */
public final class Economy {
    public static final double COST_GROWTH_RATE = 1.65;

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
        PRICES.put("minecraft:quartz", 95L);
        PRICES.put("minecraft:glowstone_dust", 34L);
        PRICES.put("minecraft:prismarine_crystals", 42L);
        PRICES.put("minecraft:echo_shard", 180L);
        PRICES.put("minecraft:ancient_debris", 650L);
    }

    /** Padrão da especificação do servidor; overrides continuam sendo lidos da configuração. */
    public static double defaultMineMultiplier(MineLayout.Mine mine) {
        return mine == MineLayout.Mine.FLUX ? 3.0 : 1.0 + mine.ordinal() * 0.25;
    }

    /** Multiplicadores acumulam por produto: 2 x 2 x 3 = 12. */
    public static double totalMultiplier(double... multipliers) {
        double total = 1.0;
        for (double m : multipliers) {
            double factor = Double.isFinite(m) ? Math.max(0.0, m) : m > 0 ? Double.MAX_VALUE : 0;
            if (factor == 0) return 0;
            total = total > Double.MAX_VALUE / factor ? Double.MAX_VALUE : total * factor;
        }
        return total;
    }

    public static long payout(long baseValue, double multiplier) {
        if (baseValue <= 0 || multiplier <= 0) return 0;
        if (!Double.isFinite(multiplier) || multiplier >= (double)Long.MAX_VALUE / baseValue) return Long.MAX_VALUE;
        return (long) Math.floor(baseValue * multiplier);
    }

    public static long saturatedAdd(long a, long b) {
        if (b > 0 && a > Long.MAX_VALUE - b) return Long.MAX_VALUE;
        if (b < 0 && a < Long.MIN_VALUE - b) return Long.MIN_VALUE;
        return a + b;
    }

    public static long saturatedMultiply(long a, long b) {
        if (a == 0 || b == 0) return 0;
        if (a == Long.MIN_VALUE && b == -1 || b == Long.MIN_VALUE && a == -1) return Long.MAX_VALUE;
        long result = a * b;
        if (result / b != a) return (a ^ b) < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        return result;
    }

    public static long exponentialCost(long baseCost, int level) {
        if (baseCost < 0 || level < 0) throw new IllegalArgumentException("baseCost and level must be non-negative");
        if (baseCost == 0) return 0;
        double cost = baseCost * Math.pow(COST_GROWTH_RATE, level);
        return !Double.isFinite(cost) || cost >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.ceil(cost);
    }

    public static String abbreviated(long value) {
        return abbreviated((double)value);
    }

    public static String abbreviated(double value) {
        return abbreviated(value, java.util.Locale.ROOT);
    }

    /** Formata só a apresentação; não altera o valor nem o cálculo da economia. */
    public static String abbreviated(double value, java.util.Locale locale) {
        if (!Double.isFinite(value)) return value > 0 ? "∞" : "0";
        double original=value;
        double abs=Math.abs(value);
        String[] suffix={"","K","M","B","T","Qa","Qi","Sx","Sp","Oc","No","Dc"};
        int unit=0;
        while(abs>=1000 && unit<suffix.length-1){value/=1000;abs/=1000;unit++;}
        if(unit==0) return String.format(locale,"%.0f",value);
        if(abs>=1000)return String.format(locale,"%.2e",original);
        return String.format(locale,abs>=100?"%.0f%s":abs>=10?"%.1f%s":"%.2f%s",value,suffix[unit]);
    }

    private Economy() {}
}
