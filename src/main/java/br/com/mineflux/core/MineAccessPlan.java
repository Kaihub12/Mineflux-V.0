package br.com.mineflux.core;

import br.com.mineflux.core.MineLayout.Mine;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToLongFunction;

/** Diagnóstico de acesso e sugestão de próxima mina, sem comprar, viajar ou modificar o perfil. */
public final class MineAccessPlan {
    public enum Status { READY, CAN_UNLOCK, NEED_LEVEL, NEED_COINS, NEED_BOTH, PENDING_SALE }

    /** A venda bloqueia entrada, não apaga nível, desbloqueio adquirido nem a elegibilidade de compra. */
    public record Entry(Mine mine, Status eligibility, boolean unlocked, int requiredLevel, int levelsMissing,
                        long unlockCost, long coinsMissing, boolean pendingSale, boolean activeRound) {
        public Status status() { return pendingSale ? Status.PENDING_SALE : eligibility; }
        /** Pronto em termos de progressão/recibo. O servidor ainda verifica local, jogador e inventário. */
        public boolean readyToEnter() { return !pendingSale && !activeRound && eligibility == Status.READY; }
        /** Regra de preço/nível para a compra explícita; presença junto ao Operador é validada fora do plano. */
        public boolean canUnlock() { return eligibility == Status.CAN_UNLOCK; }
    }

    private static final Mine[] ORDER = Mine.values();
    private final List<Entry> rows;
    private final boolean pendingSale;
    private final int nextIndex;

    private MineAccessPlan(List<Entry> rows, boolean pendingSale, int nextIndex) {
        this.rows = List.copyOf(rows);
        this.pendingSale = pendingSale;
        this.nextIndex = nextIndex;
    }

    /** Cliente: custos autoritativos de MineState, em ordem de Mine. Não há fallback para preço padrão. */
    public static MineAccessPlan of(int level, int unlocked, long coins, MiningRound round, List<Long> unlockCosts) {
        Objects.requireNonNull(unlockCosts, "custos da mina não sincronizados");
        if (unlockCosts.size() != ORDER.length)
            throw new IllegalArgumentException("a tabela de custos deve conter todas as minas");
        return of(level, unlocked, coins, round, mine -> unlockCosts.get(mine.ordinal()));
    }

    /** Servidor: fornece a configuração vigente (por exemplo MiningConfig::unlockCost). */
    public static MineAccessPlan of(int level, int unlocked, long coins, MiningRound round,
                                    ToLongFunction<Mine> configuredCosts) {
        Objects.requireNonNull(configuredCosts, "fonte da configuração ausente");
        boolean active = round != null && round.active();
        boolean pending = round != null && round.pending();
        List<Entry> result = new ArrayList<>(ORDER.length);
        for (Mine mine : ORDER)
            result.add(evaluate(mine, level, unlocked, coins, pending, active, configuredCosts.applyAsLong(mine)));
        int next = round == null || !round.exists() ? 0
                : !active && round.mine() >= 0 && round.mine() < ORDER.length - 1 ? round.mine() + 1 : -1;
        return new MineAccessPlan(result, pending, next);
    }

    /** Forma sem montar o catálogo, para o servidor consultar um portal específico. */
    public static Entry forMine(Mine mine, int level, int unlocked, long coins, MiningRound round, long unlockCost) {
        return evaluate(mine, level, unlocked, coins, round != null && round.pending(),
                round != null && round.active(), unlockCost);
    }

    private static Entry evaluate(Mine mine, int level, int mask, long coins, boolean pending, boolean active,
                                  long configuredCost) {
        if (configuredCost < 0) throw new IllegalArgumentException("custo configurado inválido");
        // Ferro é gratuito no servidor; os demais seguem a configuração ou a máscara persistida.
        long cost = mine == Mine.IRON ? 0 : configuredCost;
        int required = ProgressionCatalog.requiredLevelMine(mine.ordinal());
        int levelsMissing = Math.max(0, required - Math.max(0, level));
        boolean unlocked = cost == 0 || mine.unlockedBy(mask);
        long coinsMissing = unlocked ? 0 : TutorialGuide.shortfall(cost, coins);
        Status eligibility = levelsMissing > 0 ? (coinsMissing > 0 ? Status.NEED_BOTH : Status.NEED_LEVEL)
                : unlocked ? Status.READY : coinsMissing > 0 ? Status.NEED_COINS : Status.CAN_UNLOCK;
        return new Entry(mine, eligibility, unlocked, required, levelsMissing, cost, coinsMissing, pending, active);
    }

    public List<Entry> rows() { return rows; }
    public Entry at(Mine mine) { return rows.get(mine.ordinal()); }
    public boolean pendingSale() { return pendingSale; }

    /** Próximo na ordem após a última rodada encerrada, mesmo que ainda falte algo; não limita a escolha. */
    public Optional<Entry> next() { return nextIndex < 0 ? Optional.empty() : Optional.of(rows.get(nextIndex)); }

    /** Alternativa já jogável de maior ordem; não sugere entrar enquanto a venda estiver pendente. */
    public Optional<Entry> highestReady() { return rows.reversed().stream().filter(Entry::readyToEnter).findFirst(); }
}
