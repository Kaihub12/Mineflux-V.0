package br.com.mineflux.core;

import java.util.List;
import java.util.Optional;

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

    /** Orienta pelo saldo já sincronizado, nunca soma uma coleta ainda pendente. */
    public static Optional<MineAccessPlan> postSalePlan(MiningRound shown, boolean inHub, int level, int unlocked,
                                                        long coins, List<Long> unlockCosts) {
        if (!inHub || shown == null || !shown.exists() || shown.active() || !shown.sold() || shown.payout() <= 0
                || unlockCosts == null || unlockCosts.size() != MineLayout.Mine.values().length)
            return Optional.empty();
        return Optional.of(MineAccessPlan.of(level, unlocked, coins, shown, unlockCosts));
    }

    /** Mesma tela e mesma fase; uma proposta antiga de ir à Doca não navega após a venda. */
    public static boolean navigationMatches(MiningRound shown, MiningRound current, boolean inHub) {
        return inHub && shown != null && current != null && !shown.active() && !current.active()
                && shown.id().equals(current.id()) && shown.sold() == current.sold()
                && shown.pending() == current.pending();
    }

    /** O atalho repetirá a própria mina do recibo, nunca o destino recomendado. */
    public static boolean replayMatches(MiningRound shown, MiningRound current, boolean inHub) {
        return navigationMatches(shown, current, inHub) && shown.exists() && !shown.pending();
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
