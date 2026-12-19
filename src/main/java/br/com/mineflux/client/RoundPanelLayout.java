package br.com.mineflux.client;

/** Geometria e foco sem dependência de Minecraft, usados só por Recibo e Extração. */
final class RoundPanelLayout {
    static final int RECEIPT_W = 304, RECEIPT_H = 242, DETAIL_SHIFT = 88;
    static final int GUIDANCE_HEIGHT = 94, REMINDER_HEIGHT = 36;
    static final int EXTRACTION_KEEP = 144, EXTRACTION_FINISH = 170, VEIN_BAND = 23;
    static final int EXTRACTION_H = 199, EXTRACTION_BUTTON_H = 21;

    enum Control { CLOSE, DETAILS, EXIT_OPTIONS, SELL, UPGRADE, REPLAY, NAVIGATE, WORKSHOP }
    enum Phase { UNAVAILABLE, EMPTY, ACTIVE, PENDING, SOLD }
    record Context(String round, Phase phase, boolean hub, boolean mines, int tier, long upgradeCost) {}
    record Fit(int width, int height, int left, int top, float scale) {
        int px(int logical) { return Math.round(logical * scale); }
    }

    static Fit receipt(int width, int height, int extra, boolean details) {
        return fit(width, height, RECEIPT_W, RECEIPT_H + extra - (details ? 0 : DETAIL_SHIFT));
    }

    static boolean preferReceiptDetails(int width, int height, int extra) {
        return receipt(width, height, extra, true).scale() >= .86F;
    }

    static Fit extraction(int width, int height, boolean veinBand) {
        int logicalWidth = Math.clamp(width - 12, 248, 352);
        return fit(width, height, logicalWidth, EXTRACTION_H - (veinBand ? 0 : VEIN_BAND));
    }

    static Control preferredControl(Control previous, Context before, Context now, boolean available) {
        return previous != null && available && now.equals(before) ? previous : Control.CLOSE;
    }

    static boolean returnExtractionFocus(boolean hadBonusWarning, boolean hasBonusWarning, boolean atShortcut) {
        return !hadBonusWarning && hasBonusWarning && atShortcut;
    }

    private static Fit fit(int width, int height, int w, int h) {
        float scale = Math.min(1F, Math.min(Math.max(1, width - 12) / (float) w,
                Math.max(1, height - 12) / (float) h));
        return new Fit(w, h, (width - Math.round(w * scale)) / 2, (height - Math.round(h * scale)) / 2, scale);
    }

    private RoundPanelLayout() {}
}
