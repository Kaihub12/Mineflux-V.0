package br.com.mineflux.core;

import br.com.mineflux.core.MineLayout.Mine;
import java.util.ArrayDeque;
import java.util.List;

/** Histórico local da conexão. Só compara XP sincronizada entre a entrada e o recibo da mesma rodada. */
public final class ProgressionPace {
    public static final int WINDOW = 5;
    public static final int MIN_SECONDS = 30;

    public record Sample(Mine mine, int seconds, long xp, int units, int capacity) {
        public double xpPerMinute() { return 60.0 * xp / seconds; }
        public boolean full() { return capacity > 0 && units >= capacity; }
    }

    public record Goal(int level, long remaining, Mine mine) {}
    public record Report(List<Sample> history, long seconds, long xp, long units, Goal nextLevel, Goal nextMine) {
        public boolean canEstimate() { return seconds >= MIN_SECONDS && xp > 0; }
        public double xpPerMinute() { return seconds == 0 ? 0 : 60.0 * xp / seconds; }
        public double unitsPerMinute() { return seconds == 0 ? 0 : 60.0 * units / seconds; }
        public long secondsTo(Goal goal) {
            return goal == null || !canEstimate() ? -1 : (long)Math.ceil(goal.remaining() * (double)seconds / xp);
        }
        public long roundsTo(Goal goal) {
            return goal == null || !canEstimate() ? -1 : (long)Math.ceil(goal.remaining() * (double)history.size() / xp);
        }
    }

    private record Entry(String id, int mine, int level, long xp) {}
    private final ArrayDeque<Sample> history = new ArrayDeque<>();
    private Entry entry;

    public void clear() {
        history.clear();
        entry = null;
    }

    /** ProfileSync precede MineState na entrada e no fechamento, inclusive no reforço de Magma. */
    public void observe(MiningRound round, int level, long xp) {
        if (!round.exists() || level < 1 || xp < 0) {
            entry = null;
            return;
        }
        if (round.active()) {
            if (entry == null || !entry.id.equals(round.id())) {
                // Uma primeira sincronização com itens já na mochila não representa a rodada completa.
                entry = round.used() == 0 ? new Entry(round.id(), round.mine(), level, xp) : null;
            }
            return;
        }
        Entry start = entry;
        entry = null;
        if (start == null || !start.id.equals(round.id()) || start.mine != round.mine()
                || round.sold() || round.duration() <= 0 || level < start.level) return;
        long earned = xp - start.xp;
        // Limite defensivo para um salto inválido recebido em rede.
        if (level - start.level > 1024) return;
        for (int i = start.level; i < level; i++) {
            long cost = ProgressionCatalog.experienceForNextLevel(i);
            earned = earned > Long.MAX_VALUE - cost ? Long.MAX_VALUE : earned + cost;
        }
        if (earned < 0) return;
        if (history.size() == WINDOW) history.removeLast();
        history.addFirst(new Sample(Mine.byId(round.mine()), round.duration(), earned, round.used(), round.capacity()));
    }

    /** Média ponderada pelo tempo efetivo na mina, incluindo tentativas que terminaram sem coleta. */
    public Report report(int level, long experience) {
        long seconds = 0, xp = 0, units = 0;
        for (Sample sample : history) {
            seconds += sample.seconds;
            xp = Economy.saturatedAdd(xp, sample.xp);
            units += sample.units;
        }
        long missing = Math.max(0, ProgressionCatalog.experienceForNextLevel(level) - Math.max(0, experience));
        Goal next = level == Integer.MAX_VALUE ? null : new Goal(level + 1, missing, null);
        Goal milestone = null;
        for (Mine mine : Mine.values()) {
            int target = ProgressionCatalog.requiredLevelMine(mine.ordinal());
            if (target <= level) continue;
            long distance = missing;
            for (int i = level + 1; i < target; i++)
                distance = Economy.saturatedAdd(distance, ProgressionCatalog.experienceForNextLevel(i));
            milestone = new Goal(target, distance, mine);
            break;
        }
        return new Report(List.copyOf(history), seconds, xp, units, next, milestone);
    }
}
