package br.com.mineflux.core;

/** Contrato puramente cosmético: um bit por faixa e um bit de adesão. */
public final class StrataSample {
    public static final int NONE = 0;
    public static final int STARTED = 0b1000;
    private static final int ALL_BANDS = 0b0111;

    public static boolean active(int state) { return state >= STARTED && state <= (STARTED | ALL_BANDS); }
    public static int count(int state) { return active(state) ? Integer.bitCount(state & ALL_BANDS) : 0; }
    public static boolean complete(int state) { return state == (STARTED | ALL_BANDS); }

    /** O pacote deve corresponder ao recibo que estava aberto ao escolher o contrato. */
    public static boolean permitsOptIn(MiningRound round, String expectedRoundId) {
        return !round.active() && !round.pending() && round.id().equals(expectedRoundId);
    }

    public static int read(MiningRound round, String taggedRoundId, int state) {
        return round.exists() && round.mine() == MineLayout.Mine.IRON.ordinal()
                && round.id().equals(taggedRoundId) && active(state) ? state : NONE;
    }

    public static boolean isNativeOre(String blockId) {
        return blockId.endsWith("_ore") && MineLayout.Mine.IRON.generates(blockId);
    }

    public static int collect(int state, int y, boolean manual, int accepted, boolean nativeOre) {
        if (!active(state) || !manual || accepted <= 0 || !nativeOre) return state;
        int depth = MineLayout.FLOOR - y;
        if (depth < 0 || depth >= MineLayout.DEPTH) return state;
        return state | (1 << (depth * 3 / MineLayout.DEPTH));
    }

    private StrataSample() {}
}
