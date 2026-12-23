package br.com.mineflux.client;

import br.com.mineflux.core.MiningRound;

/** Atalhos de apresentação: não envia ações nem substitui o estado da rodada e do recibo. */
public final class HudActionHint {
    public enum Action { NONE, RECEIPT, DOCK, EXTRACTION, GUIDE_EXTRACTION, PHYSICAL_ONLY }

    public static Action pending(boolean visible, boolean tutorial, MiningRound round, boolean receiptBound) {
        if (!visible || !tutorial || round == null || !round.pending()) return Action.NONE;
        return receiptBound ? Action.RECEIPT : Action.DOCK;
    }

    /** Keep the physical destination in the amount row even when the compact HUD drops the help row. */
    public static String receiptAmountKey(Action action) {
        return action==Action.DOCK ? "hud.mineflux.resume.sell_dock" : "hud.mineflux.pending_compact";
    }

    public static Action exit(MineBriefingHint.View view, boolean tutorial,
                              boolean extractionBound, boolean guideBound) {
        if (view == null) return Action.NONE;
        if (view.primary() == MineBriefingHint.Cue.VEIN_EXIT) return Action.PHYSICAL_ONLY;
        if (!view.showEndHint() || !tutorial) return Action.NONE;
        return extractionBound ? Action.EXTRACTION : guideBound ? Action.GUIDE_EXTRACTION : Action.NONE;
    }

    private HudActionHint() {}
}
