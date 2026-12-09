package br.com.mineflux.core;

/** Estado transitório de uma rodada, conservado na regeneração do poço. */
public final class MiningCombo {
    public static final int MILESTONE = 5;
    public static final int MAX_CHARGES = 3;
    public final int window;
    private int count;
    private int charges;
    private long last = -1;

    public MiningCombo(int window) { this.window = window; }

    public boolean collect(long tick, boolean manual, int accepted) {
        if (!manual || accepted <= 0 || tick <= last) return false;
        count = countAt(tick) + 1;
        last = tick;
        if (count % MILESTONE == 0) charges = Math.min(MAX_CHARGES, charges + 1);
        return true;
    }

    public long expires() { return last + window + 1; }
    public int countAt(long tick) { return tick < expires() ? count : 0; }
    public int charges() { return charges; }

    public boolean spend() {
        if (charges == 0) return false;
        charges--;
        return true;
    }
}
