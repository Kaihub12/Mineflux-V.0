package br.com.mineflux.client;

import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.StrataSample;

/** Seleciona apenas as instruções que o snapshot atual sustenta. Não resolve caminho nem autoriza ações. */
public final class MineBriefingHint {
    public enum Cue {
        NONE, TIME_OUT, EXIT_TIME, EXIT_FULL, VEIN_OFFER, VEIN_WAIT, VEIN_MINE, VEIN_EXIT, VEIN_INCOMPLETE,
        SAMPLE_MINE, SAMPLE_READY, SAMPLE_INCOMPLETE
    }

    public record View(Cue primary, Cue secondary, Recommendation decision, int sampleCount, StrataSample.Band band) {
        public boolean urgent() { return decision == Recommendation.EXTRACT_TIME || primary == Cue.TIME_OUT; }
        public boolean showDirection() { return primary != Cue.NONE && primary != Cue.TIME_OUT; }
        public boolean showEndHint() { return primary == Cue.EXIT_TIME || primary == Cue.EXIT_FULL; }
    }

    private static final View HIDDEN = new View(Cue.NONE, Cue.NONE, Recommendation.UNAVAILABLE, 0, null);

    public static View from(MiningRound round, int seconds, int veinStatus, int veinZone,
                            MineDynamics.Phase phase, int pulseZone, int sampleState) {
        if (round == null || !round.active()) return HIDDEN;
        boolean iron = round.mine() == MineLayout.Mine.IRON.ordinal();
        boolean veinReady = iron && veinStatus == FerroUnstableVein.HUD_STABILIZED;
        boolean veinAccepted = iron && veinStatus == FerroUnstableVein.HUD_IN_PROGRESS;
        boolean pulseZoneKnown = pulseZone >= 0 && pulseZone < 4;
        boolean veinOffered = iron && veinStatus == FerroUnstableVein.HUD_OFFERED && pulseZoneKnown
                && (phase == MineDynamics.Phase.WARNING || phase == MineDynamics.Phase.ACTIVE);
        boolean sample = iron && StrataSample.active(sampleState);
        boolean sampleReady = sample && StrataSample.complete(sampleState);
        int bands = sample ? StrataSample.count(sampleState) : 0;
        var decision = ExtractionDecision.evaluate(round, seconds,
                veinReady ? Contract.CONFIRMED : veinAccepted ? Contract.IN_PROGRESS : Contract.NONE);
        if (decision == Recommendation.UNAVAILABLE) return HIDDEN;
        if (seconds == 0)
            return new View(Cue.TIME_OUT, sampleReady ? Cue.SAMPLE_READY : Cue.NONE, decision, bands, null);
        if (veinReady)
            return new View(Cue.VEIN_EXIT, sampleReady ? Cue.SAMPLE_READY : sample ? Cue.SAMPLE_INCOMPLETE : Cue.NONE,
                    decision, bands, null);
        if (decision == Recommendation.EXTRACT_TIME || decision == Recommendation.EXTRACT_CAPACITY)
            return new View(decision == Recommendation.EXTRACT_TIME ? Cue.EXIT_TIME : Cue.EXIT_FULL,
                    sampleReady ? Cue.SAMPLE_READY : veinAccepted ? Cue.VEIN_INCOMPLETE
                            : sample ? Cue.SAMPLE_INCOMPLETE : Cue.NONE, decision, bands, null);

        // A próxima faixa é uma sugestão de minério, nunca um prazo ou uma rota. Não compete com uma extração.
        var band = sample ? StrataSample.nextMissingBand(sampleState) : null;
        if (veinAccepted) {
            boolean canMine = pulseZoneKnown && veinZone == pulseZone && phase == MineDynamics.Phase.ACTIVE;
            return new View(canMine ? Cue.VEIN_MINE : Cue.VEIN_WAIT,
                    sampleReady ? Cue.SAMPLE_READY : sample ? Cue.SAMPLE_INCOMPLETE : Cue.NONE, decision, bands, null);
        }
        if (sample)
            return new View(sampleReady ? Cue.SAMPLE_READY : Cue.SAMPLE_MINE,
                    veinOffered ? Cue.VEIN_OFFER : Cue.NONE, decision, bands, band);
        return new View(veinOffered ? Cue.VEIN_OFFER : Cue.NONE, Cue.NONE, decision, 0, null);
    }

    private MineBriefingHint() {}
}
