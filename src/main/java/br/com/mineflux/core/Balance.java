package br.com.mineflux.core;

/** Constantes de equilíbrio da 0.10.8, compartilhadas por servidor e cliente. */
public final class Balance {
    /** Fator global aplicado à quebra de blocos nas minas (cliente e servidor). */
    public static final float BREAK_SPEED_SCALE = 0.60F;
    /** Teto do produto das fontes de aceleração (carta, árvore, melhorias e sinergia). */
    public static final double ACCELERATION_CAP = 1.75;
    /** Multiplicador de velocidade do Frenesi. */
    public static final float FRENZY_SPEED = 1.40F;

    private static final int MAGMA_BONUS_UNITS=24;
    private static final long MAGMA_XP_BONUS_PER_UNIT=26;

    /** XP base por unidade aceita. Magma pode receber reforço no encerramento. */
    public static long xpPerUnit(int mineId) {
        return switch(MineLayout.Mine.byId(mineId)) {
            case IRON -> 4;
            case CRYSTAL -> 6;
            case MAGMA -> 7;
            case GLACIAL -> 12;
            case RADIOACTIVE -> 15;
            case ABYSSAL -> 18;
            case COSMIC -> 21;
            case FLUX -> 24;
        };
    }

    /** Unidades aceitas, com os multiplicadores de XP da rodada. */
    public static long miningExperience(int acceptedUnits,int mineId,double factor) {
        if(acceptedUnits<=0)return 0;
        return Economy.payout(Economy.saturatedMultiply(acceptedUnits,xpPerUnit(mineId)),factor);
    }

    /**
     * Reforço fixo do recibo Magma, sem fatores de cartas. Só a duração registrada
     * no fechamento entra no cálculo. A partir de 90 s, acumula em proporção
     * à duração planejada; uma configuração mais curta exige toda a sessão.
     */
    public static long magmaSettlementExperience(MiningRound finished) {
        if(finished==null || !finished.exists() || finished.active() || finished.sold()
                || finished.mine()!=MineLayout.Mine.MAGMA.ordinal()
                || finished.startedAt()<0 || finished.endsAt()<=finished.startedAt())return 0;
        long planned=(finished.endsAt()-finished.startedAt())/1000L;
        long elapsed=Math.min(planned,finished.duration());
        if(planned<=0 || elapsed<Math.min(90,planned))return 0;
        long maximum=Math.min(MAGMA_BONUS_UNITS,finished.used())*MAGMA_XP_BONUS_PER_UNIT;
        return maximum*elapsed/planned;
    }

    /** Um recibo já fechado não é origem de outro crédito. O servidor valida o motivo de saída. */
    public static long magmaSettlementTransition(MiningRound before,MiningRound finished) {
        if(before==null || finished==null || !before.active()
                || before.mine()!=finished.mine() || !before.id().equals(finished.id()))return 0;
        return magmaSettlementExperience(finished);
    }

    private Balance() {}
}
