package br.com.mineflux.core;

/** Orientação de rodada ativa. Não encerra a sessão, estima a rota ou concede bônus. */
public final class ExtractionDecision {
    public enum Recommendation { UNAVAILABLE, CONTINUE, EXTRACT_TIME, EXTRACT_CAPACITY, EXTRACT_CONTRACT }

    /** Estado autoritativo de um objetivo que depende da saída física; não inclui o selo da Amostra. */
    public enum Contract { NONE, IN_PROGRESS, CONFIRMED }

    // Margem de reação/retorno, da mesma ordem que a reserva da oferta da Veia. Não é um ETA.
    public static final int RETURN_RESERVE_SECONDS = 12;
    private static final int TICKS_PER_SECOND = 20;

    /** Usa o relógio e a capacidade efetiva da rodada, não a capacidade nominal do nível da mochila. */
    public static Recommendation evaluate(MiningRound round, int secondsLeft, Contract contract) {
        if (round == null || !round.active()) return Recommendation.UNAVAILABLE;
        // MineState já fornece os segundos do servidor, arredondados para cima. O round no cliente não carrega endsAt.
        return evaluateTicks((long) secondsLeft * TICKS_PER_SECOND, round.used(), round.capacity(), contract);
    }

    /** ticksLeft é tempo de rodada autoritativo em unidades de 1/20s, não o relógio do pulso ou do reset. */
    public static Recommendation evaluate(int ticksLeft, int occupied, int capacity, Contract contract) {
        return evaluateTicks(ticksLeft, occupied, capacity, contract);
    }

    private static Recommendation evaluateTicks(long ticksLeft, int occupied, int capacity, Contract contract) {
        if (ticksLeft < 0 || occupied < 0 || capacity <= 0) return Recommendation.UNAVAILABLE;
        if (ticksLeft <= RETURN_RESERVE_SECONDS * TICKS_PER_SECOND) return Recommendation.EXTRACT_TIME;
        if (contract == Contract.CONFIRMED) return Recommendation.EXTRACT_CONTRACT;
        if (occupied >= capacity) return Recommendation.EXTRACT_CAPACITY;
        return Recommendation.CONTINUE;
    }

    private ExtractionDecision() {}
}
