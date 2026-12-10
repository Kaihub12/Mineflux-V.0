package br.com.mineflux.core;

/** Estado exclusivamente da câmara. Usa o mesmo relógio em milissegundos da rodada. */
public final class CosmicSacrifice {
    public static final long SACRIFICE_MS = 10_000, EFFECT_MS = 30_000;
    public static final double SHADOW_CHANCE = .03;
    public enum Phase { READY, SACRIFICE, LIGHT, SHADOW, SPENT }
    private Phase phase = Phase.READY;
    private long until;
    private boolean shadow;

    public boolean start(long now, double roll) {
        if (phase != Phase.READY || !(roll >= 0 && roll < 1)) return false;
        shadow = roll < SHADOW_CHANCE;
        phase = Phase.SACRIFICE;
        until = now + SACRIFICE_MS;
        return true;
    }
    public Phase phase() { return phase; }
    public boolean blocked(long now) { return phase == Phase.SACRIFICE && now < until; }
    /** Retorna a extensão uma única vez; o relógio não é alterado na Sombra. */
    public long advance(long now) {
        if (phase == Phase.SACRIFICE && now >= until) {
            phase = shadow ? Phase.SHADOW : Phase.LIGHT;
            until = now + EFFECT_MS;
            return shadow ? 0 : EFFECT_MS;
        }
        if ((phase == Phase.LIGHT || phase == Phase.SHADOW) && now >= until) phase = Phase.SPENT;
        return 0;
    }
    public long freezeRemaining(long now) {
        return phase == Phase.LIGHT ? Math.max(0, until - now) : 0;
    }
    public double yieldFactor(long now) {
        if (now >= until) return 1;
        return phase == Phase.LIGHT ? 3 : phase == Phase.SHADOW ? .5 : 1;
    }
    public static int scale(int count, double factor, double roll) {
        double expected = Math.max(0, count) * factor;
        return (int)Math.min(Integer.MAX_VALUE, Math.floor(expected)
                + (roll < expected - Math.floor(expected) ? 1 : 0));
    }
}
