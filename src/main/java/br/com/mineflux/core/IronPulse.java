package br.com.mineflux.core;

/** Apenas apresentação de fatos já confirmados; não concede itens ou FluxCoins. */
public final class IronPulse {
    public static final long REVEAL_MS = 2250;
    public static final long CRACK_MS = 850;
    public static final long GEM_MS = 1450;
    public enum Beat { RISE, CRACK, GEM, RESULT }

    private static boolean iron(MiningRound round) {
        return round != null && round.exists() && round.mine() == MineLayout.Mine.IRON.ordinal();
    }

    public static boolean firstCollection(MiningRound before, MiningRound after) {
        return iron(before) && iron(after) && before.active() && after.active()
                && before.id().equals(after.id()) && before.used() == 0 && after.used() > 0;
    }

    public static long testimony(MiningRound round) {
        return iron(round) && (round.pending() || round.sold()) ? round.exitBonus() : 0;
    }

    public static boolean sameTestimony(MiningRound shown, MiningRound current) {
        return testimony(shown) > 0 && testimony(shown) == testimony(current)
                && shown.id().equals(current.id());
    }

    public static Beat beat(long elapsed, boolean reduced, boolean skipped) {
        if (reduced || skipped || elapsed >= REVEAL_MS) return Beat.RESULT;
        if (elapsed >= GEM_MS) return Beat.GEM;
        return elapsed >= CRACK_MS ? Beat.CRACK : Beat.RISE;
    }

    private IronPulse() {}
}
