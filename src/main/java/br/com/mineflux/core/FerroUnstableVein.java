package br.com.mineflux.core;

import java.util.HashSet;
import java.util.Set;

/** Desafio opcional no Ferro, isolado ao tempo de vida de uma câmara de rodada. */
public final class FerroUnstableVein {
    public static final int ORE_BLOCKS = 2;
    public static final long BONUS = 24;
    public static final int HUD_NONE = 0, HUD_OFFERED = 1, HUD_IN_PROGRESS = 2, HUD_STABILIZED = 3;
    private static final int MIN_PULSE_TICKS = 160;
    private static final long MIN_ROUND_MS = 12_000;

    public enum Phase { AVAILABLE, STABILIZING, STABILIZED, LOST, CLOSED }
    public enum End { PHYSICAL_EXIT, OTHER }
    private final String roundId;
    private final Set<Long> marked = new HashSet<>();
    private Phase phase = Phase.AVAILABLE;
    private int zone = -1;
    private long pulseEnd;
    private boolean awaitingPulse;

    public FerroUnstableVein(String roundId) {
        this.roundId = roundId;
    }

    public Phase phase() { return phase; }
    public int zone() { return zone; }
    public int progress() { return marked.size(); }

    private boolean current(MiningRound round, long now) {
        return round.active() && round.mine() == MineLayout.Mine.IRON.ordinal()
                && roundId.equals(round.id()) && now < round.endsAt();
    }

    /** Snapshot informativo; decisões de coleta e bônus permanecem no servidor. */
    public int hudStatus(MiningRound round, long now, long gameTick, MineDynamics.State state) {
        if (!current(round, now)) return HUD_NONE;
        return switch (phase) {
            case AVAILABLE -> offered(round, now, state) ? HUD_OFFERED : HUD_NONE;
            case STABILIZING -> gameTick < pulseEnd ? HUD_IN_PROGRESS : HUD_NONE;
            case STABILIZED -> HUD_STABILIZED;
            default -> HUD_NONE;
        };
    }

    public enum RingCue {
        NONE, ACCEPT, USE_WHILE_CROUCHED, EQUIP_LOAN, WAIT_FOR_WARNING, NO_SPACE, WINDOW_CLOSED,
        ACCEPTED_WAITING, ACCEPTED_ACTIVE, ATTEMPT_FULL, EXTRACT, LOST
    }

    /** Leitura acionada por clique no aro. Não aceita, expira ou estabiliza a tentativa. */
    public RingCue ringCue(MiningRound round, long now, long gameTick, MineDynamics.State state,
                           boolean crouching, boolean loan) {
        if ((!crouching && !loan) || !current(round, now)) return RingCue.NONE;
        return switch (hudStatus(round, now, gameTick, state)) {
            case HUD_OFFERED -> !loan ? RingCue.EQUIP_LOAN
                    : crouching ? RingCue.ACCEPT : RingCue.USE_WHILE_CROUCHED;
            case HUD_IN_PROGRESS -> round.used() >= round.capacity() ? RingCue.ATTEMPT_FULL
                    : state.phase() == MineDynamics.Phase.ACTIVE && state.zone() == zone()
                            ? RingCue.ACCEPTED_ACTIVE : RingCue.ACCEPTED_WAITING;
            case HUD_STABILIZED -> RingCue.EXTRACT;
            default -> switch (phase) {
                case LOST, STABILIZING -> RingCue.LOST;
                case CLOSED, STABILIZED -> RingCue.NONE;
                case AVAILABLE -> round.capacity() - round.used() < ORE_BLOCKS ? RingCue.NO_SPACE
                        : state.phase() == MineDynamics.Phase.WAITING && round.endsAt() - now >= MIN_ROUND_MS
                                ? RingCue.WAIT_FOR_WARNING : RingCue.WINDOW_CLOSED;
            };
        };
    }

    public boolean offered(MiningRound round, long now, MineDynamics.State state) {
        if (phase != Phase.AVAILABLE || !current(round, now)
                || round.capacity() - round.used() < ORE_BLOCKS || state.zone() < 0 || state.zone() >= 4) return false;
        long left = round.endsAt() - now;
        // Antes do pulso, o jogador ainda não pode estabilizar. Não gaste no aguardo
        // a reserva mínima para trabalhar e voltar à saída em rodadas abreviadas.
        return switch (state.phase()) {
            case WARNING -> left >= MIN_ROUND_MS + state.ticksRemaining() * 50L;
            case ACTIVE -> left >= MIN_ROUND_MS && state.ticksRemaining() >= MIN_PULSE_TICKS;
            default -> false;
        };
    }

    public boolean accept(MiningRound round, long now, long gameTick, MineDynamics.State state) {
        if (!offered(round, now, state)) return false;
        zone = state.zone();
        pulseEnd = gameTick + state.ticksRemaining()
                + (state.phase() == MineDynamics.Phase.WARNING ? MineDynamics.ACTIVE_TICKS : 0);
        awaitingPulse = state.phase() == MineDynamics.Phase.WARNING;
        phase = Phase.STABILIZING;
        return true;
    }

    /** Um aviso ao abrir a janela real; quem aceitou no pulso já recebeu a instrução. */
    public boolean announcePulse(MineDynamics.State state) {
        if (!awaitingPulse || phase != Phase.STABILIZING || state.phase() != MineDynamics.Phase.ACTIVE
                || state.zone() != zone) return false;
        awaitingPulse = false;
        return marked.isEmpty();
    }

    public boolean expire(long gameTick) {
        if (phase != Phase.STABILIZING || gameTick < pulseEnd) return false;
        phase = Phase.LOST;
        return true;
    }

    /** Chamado apenas após a coleta da rodada. Um bloco não conta duas vezes após regeneração. */
    public boolean ore(MiningRound round, String eventRoundId, long now, long gameTick,
                       MineDynamics.State state, int localX, int localZ, long position,
                       boolean manualOre, int accepted) {
        if (gameTick >= pulseEnd || phase != Phase.STABILIZING || !current(round, now)
                || !roundId.equals(eventRoundId) || !manualOre || accepted <= 0
                || state.phase() != MineDynamics.Phase.ACTIVE || state.zone() != zone
                || MineDynamics.zoneAt(localX, localZ) != zone || !marked.add(position)) return false;
        if (marked.size() == ORE_BLOCKS) phase = Phase.STABILIZED;
        return true;
    }

    /** Consome no máximo uma vez. Até uma saída fora do prazo fecha a tentativa sem crédito. */
    public long finish(MiningRound round, long now, End end) {
        if (!roundId.equals(round.id())) return 0;
        boolean earned = phase == Phase.STABILIZED && current(round, now) && end == End.PHYSICAL_EXIT;
        phase = Phase.CLOSED;
        return earned ? BONUS : 0;
    }
}
