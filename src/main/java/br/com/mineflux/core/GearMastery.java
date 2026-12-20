package br.com.mineflux.core;

import java.util.Map;

/** Metas determinísticas de domínio; progresso só vem de eventos manuais aceitos. */
public final class GearMastery {
    private static final int[] BLOCKS = {0, 100, 350, 800, 1600};
    private static final int[] ORES = {0, 80, 280, 650, 1300};
    private static final long[] FLUX = {0, 1_000, 4_000, 12_000, 30_000};

    private GearMastery() {}

    public static long blocksFor(int nextLevel) { return at(BLOCKS, nextLevel); }
    public static long oresFor(int nextLevel) { return at(ORES, nextLevel); }
    public static long fluxFor(int nextLevel) { return at(FLUX, nextLevel); }

    /** A Varredura exige prática na ferramenta escolhida, inclusive após uma evolução paga. */
    public static boolean wideHeadReady(Gear gear, Map<String, Long> masteryBlocks) {
        return gear != null && masteryBlocks.getOrDefault(gear.id, 0L) >= blocksFor(2);
    }

    private static long at(int[] values, int level) {
        return level >= 1 && level <= Gear.MAX_LEVEL ? values[level - 1] : Long.MAX_VALUE;
    }

    private static long at(long[] values, int level) {
        return level >= 1 && level <= Gear.MAX_LEVEL ? values[level - 1] : Long.MAX_VALUE;
    }

    public static boolean eligible(long blocks, long ores, long flux, int nextLevel) {
        return nextLevel > 1 && blocks >= blocksFor(nextLevel) && ores >= oresFor(nextLevel)
                && flux >= fluxFor(nextLevel);
    }
}
