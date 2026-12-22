package br.com.mineflux.core;

import java.util.Arrays;

/** Orçamento global por cliente e por tick, apenas para traços cosméticos da manopla. */
public final class GemTraceBudget {
    public static final int MAX_PULSES = 80;
    public static final int MAX_PARTICLES = 24;
    private long lastTick;
    private boolean started;
    private int nextPulse;

    public static int limit(int intensity, boolean motion, boolean minimal, boolean decreased) {
        if (!motion || minimal) return 0;
        int normal = Math.clamp(intensity, 0, 3) * 8;
        return decreased ? normal / 2 : normal;
    }

    /** Usar uma vez por tick, não por frame. O primeiro tick após entrar no mundo também vale. */
    public boolean begin(long tick) {
        if (started && tick == lastTick) return false;
        if (started && tick < lastTick) nextPulse = 0;
        started = true;
        lastTick = tick;
        return true;
    }

    public void reset() {
        started = false;
        nextPulse = 0;
    }

    /**
     * Distribui uma amostra por pulso por rodada. Quando há mais pulsos que vagas,
     * o próximo tick recomeça após o último atendido. O resto não vira dívida.
     * Arrays reutilizáveis evitam alocação a cada renderização.
     */
    public int distribute(int[] needs, int[] quotas, int count, int limit) {
        if (count < 0 || count > MAX_PULSES || count > needs.length || count > quotas.length)
            throw new IllegalArgumentException("count");
        Arrays.fill(quotas, 0, count, 0);
        int remaining = Math.clamp(limit, 0, MAX_PARTICLES);
        if (count == 0 || remaining == 0) return 0;
        int idx = nextPulse % count, misses = 0, used = 0;
        while (remaining > 0 && misses < count) {
            if (quotas[idx] < needs[idx]) {
                quotas[idx]++;
                remaining--;
                used++;
                misses = 0;
                nextPulse = (idx + 1) % count;
            } else {
                misses++;
            }
            idx = (idx + 1) % count;
        }
        return used;
    }
}
