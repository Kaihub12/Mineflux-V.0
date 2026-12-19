package br.com.mineflux.core;

/** Decisões da tela de recibo; o servidor continua sendo a autoridade sobre a transação. */
public final class ReceiptJourney {
    public enum Destination { DOCK, CRYSTAL_GALLERY, GALLERY }

    public static Destination destination(MiningRound shown, boolean inHub, int level, int unlocked,
                                          long coins, long crystalPrice) {
        if (inHub && shown != null && shown.pending()) return Destination.DOCK;
        if (TutorialGuide.postSaleIron(shown, inHub)) {
            var goal=TutorialGuide.crystalGoal(level,unlocked,coins,crystalPrice);
            if (goal.readyToEnter() || goal.readyToUnlock()) return Destination.CRYSTAL_GALLERY;
        }
        return Destination.GALLERY;
    }

    /** O botão não deve escolher um recibo diferente se a sincronização mudou o que está em memória. */
    public static boolean saleMatches(MiningRound shown, MiningRound current, boolean inHub) {
        return inHub && shown != null && current != null && shown.pending() && current.pending()
                && shown.id().equals(current.id()) && shown.payout() == current.payout();
    }

    /** A confirmação da interface nunca pode alcançar uma rodada diferente da que foi mostrada. */
    public static boolean finishMatches(String shownRoundId, MiningRound current, boolean inMines) {
        return inMines && shownRoundId != null && current != null && current.active()
                && shownRoundId.equals(current.id());
    }

    /** Bloqueia o atalho se o bônus apareceu depois que o botão foi atualizado. */
    public static boolean bonusForfeitAcknowledged(boolean shown, boolean nowPossible) {
        return shown || !nowPossible;
    }

    /** Não afirma que o contrato está ativo: lembra só da condição para quem estabilizou uma Veia. */
    public static boolean showPhysicalExitReminder(MiningRound shown, boolean inMines) {
        return inMines && shown != null && shown.active() && shown.mine() == MineLayout.Mine.IRON.ordinal();
    }

    private ReceiptJourney(){}
}
