package br.com.mineflux.core;

/** Constantes de equilíbrio da 0.10.8, compartilhadas por servidor e cliente. */
public final class Balance {
    /** Fator global aplicado à quebra de blocos nas minas (cliente e servidor). */
    public static final float BREAK_SPEED_SCALE = 0.60F;
    /** Teto do produto das fontes de aceleração (carta, árvore, melhorias e sinergia). */
    public static final double ACCELERATION_CAP = 1.75;
    /** Multiplicador de velocidade do Frenesi. */
    public static final float FRENZY_SPEED = 1.40F;

    /** XP por unidade aceita: cresce 2 por mina, a partir de 2. */
    public static long xpPerUnit(int mineId) { return 2L + 2L * Math.max(0, mineId); }

    private Balance() {}
}
