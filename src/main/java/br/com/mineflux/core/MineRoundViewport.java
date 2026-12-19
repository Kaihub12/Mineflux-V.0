package br.com.mineflux.core;

/** Pixels lógicos da interface do Minecraft. Nunca encolhe a fonte para encaixar telemetria. */
public final class MineRoundViewport {
    public static final int PAD = 6, GAP = 3, HEADER = 36;
    private MineRoundViewport() {}

    public record Rail(int width, int safeBottom) {
        public boolean visible() { return width >= 54 && PAD + HEADER <= safeBottom; }
        public int extractionRows() { return width >= 142 ? 4 : 2; }
        public int statusRows() { return width >= 142 ? 4 : 2; }
        public int arcanaRows(int top, int bottom) {
            return Math.clamp(1 + Math.floorDiv(bottom - top - 14, 10), 0, 3);
        }
    }

    public static Rail fit(int width, int height, int sidebarLeft) {
        int budget = Math.min(Math.min(196, width / 2 - PAD - 10), sidebarLeft - 2 * PAD);
        // A retícula e a coluna central do jogo permanecem livres, mesmo com texto PT-BR mais comprido.
        return new Rail(Math.max(0,budget), Math.max(0,height - 54));
    }

    public static int gauge(int used, int capacity, int width) {
        if (capacity <= 0 || width <= 0) return 0;
        return (int) (Math.clamp((long)used,0L,(long)capacity) * width / capacity);
    }
}
