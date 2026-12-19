package br.com.mineflux.core;

/** Orçamento local do HUD de poderes; dimensões em pixels na escala da interface. */
public final class ArcanaHudLayout {
    public record Plan(boolean header, int count, int height) {}
    public static Plan plan(int width, int rows, int items, boolean energy) {
        rows = Math.clamp(rows, 0, 3);
        if (width < 48 || rows == 0 || items <= 0) return new Plan(false, 0, 0);
        boolean header = energy && rows >= 2;
        int count = Math.min(items, rows - (header ? 1 : 0));
        return new Plan(header, count, 14 + 10 * (count + (header ? 1 : 0) - 1));
    }
    /** Não encurtar toda a instrução só para mostrar um indicador secundário. */
    public static boolean fitsEnergy(int contentWidth, int badgeWidth, int textWidth) {
        return contentWidth >= badgeWidth + 7 + Math.min(85, Math.max(36, textWidth));
    }
    private ArcanaHudLayout() {}
}
