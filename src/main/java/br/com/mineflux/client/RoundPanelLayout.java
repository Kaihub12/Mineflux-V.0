package br.com.mineflux.client;

import java.util.List;

/** Geometria e foco sem dependência de Minecraft, usados só por Recibo e Extração. */
final class RoundPanelLayout {
    static final int RECEIPT_W = 304, RECEIPT_H = 242, DETAIL_SHIFT = 88;
    static final int GUIDANCE_HEIGHT = 94, REMINDER_HEIGHT = 36;
    static final int EXTRACTION_KEEP = 144, EXTRACTION_FINISH = 170, VEIN_BAND = 23;
    static final int EXTRACTION_H = 199, EXTRACTION_BUTTON_H = 21;

    static final int EXTRA_UPGRADE_ROW = 24;

    enum Control { CLOSE, DETAILS, EXIT_OPTIONS, SELL, UPGRADE, REPLAY, NAVIGATE, WORKSHOP, GUIDE, CURATOR, TESTIMONY }
    record Slot(Control control, int x, int y) {}

    private static final List<Slot> POST_SALE = List.of(
            new Slot(Control.GUIDE, 10, 162), new Slot(Control.NAVIGATE, 156, 162),
            new Slot(Control.WORKSHOP, 10, 186), new Slot(Control.CURATOR, 156, 186),
            new Slot(Control.REPLAY, 10, 210), new Slot(Control.CLOSE, 156, 210));
    // A melhoria fica em Detalhes, depois de todas as rotas. Fechar segue por último no Tab.
    private static final List<Slot> POST_SALE_DETAILS = List.of(
            POST_SALE.get(0), POST_SALE.get(1), POST_SALE.get(2), POST_SALE.get(3), POST_SALE.get(4),
            new Slot(Control.UPGRADE, 10, 234), POST_SALE.get(5));

    static List<Slot> postSaleSlots(boolean upgradeInDetails) {
        return upgradeInDetails ? POST_SALE_DETAILS : POST_SALE;
    }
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

    static Control resizeControl(Control previous) {
        // Minimizar não deixa Enter armado para gastar, vender ou iniciar outra rodada.
        return previous == Control.UPGRADE || previous == Control.SELL || previous == Control.REPLAY
                ? Control.CLOSE : previous;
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
