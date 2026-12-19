import br.com.mineflux.core.Economy;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAccessPlan.Status;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Consultas puras com o relógio/recibo reais e preços de configuração injetados. */
public final class MineAccessPlanTest {
    private static final List<Long> COSTS = List.of(0L, 623L, 5_200L, 17_000L,
            62_123L, 320_987L, 1_127_875L, 8_800_777L);
    private static int checks;

    public static void main(String[] args) {
        thresholdsAndOverrides();
        pendingSaleAndPriorities();
        orderedRecommendationDoesNotLock();
        snapshotAndPerMineAgree();
        System.out.println("Acesso às minas: " + checks + " verificações de configuração, nível, saldo, recibo e ordem.");
    }

    private static MineAccessPlan plan(int level, int mask, long coins, MiningRound round) {
        return MineAccessPlan.of(level, mask, coins, round, COSTS);
    }

    private static void thresholdsAndOverrides() {
        check(plan(1, 0, 0, MiningRound.EMPTY).at(Mine.IRON).readyToEnter(), "Ferro aberto no nível inicial");
        var crystal = plan(4, 0, 623, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.status() == Status.NEED_LEVEL && crystal.levelsMissing() == 1 && crystal.coinsMissing() == 0,
                "saldo exato não compensa nível abaixo do limiar");
        crystal = plan(5, 0, 622, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.status() == Status.NEED_COINS && crystal.coinsMissing() == 1 && crystal.unlockCost() == 623,
                "FC faltante usa preço sincronizado, não o catálogo de 500");
        crystal = plan(4, 0, 622, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.status() == Status.NEED_BOTH && crystal.levelsMissing() == 1 && crystal.coinsMissing() == 1,
                "avisa nível e FC ao mesmo tempo");
        crystal = plan(5, 0, 623, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.status() == Status.CAN_UNLOCK && crystal.canUnlock() && !crystal.readyToEnter(),
                "ter saldo não equivale a já ter comprado");
        crystal = plan(5, bit(Mine.CRYSTAL), 0, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.status() == Status.READY && crystal.readyToEnter() && !crystal.canUnlock() && crystal.coinsMissing() == 0,
                "desbloqueio salvo permite entrar sem novo pagamento");
        crystal = plan(4, bit(Mine.CRYSTAL), 0, MiningRound.EMPTY).at(Mine.CRYSTAL);
        check(crystal.unlocked() && crystal.status() == Status.NEED_LEVEL && crystal.coinsMissing() == 0,
                "desbloqueio salvo não ignora limiar de nível");
        var free = MineAccessPlan.of(1, 0, 0, MiningRound.EMPTY, mine -> 0);
        check(free.at(Mine.FLUX).unlocked() && free.at(Mine.FLUX).status() == Status.NEED_LEVEL,
                "override gratuito respeita o nível configurado no catálogo");
        var freeAtLevel = MineAccessPlan.of(60, 0, 0, MiningRound.EMPTY, mine -> 0);
        check(freeAtLevel.at(Mine.FLUX).readyToEnter() && !freeAtLevel.at(Mine.FLUX).canUnlock(),
                "override gratuito não exige comprar nem gravar bit");
        check(plan(60, 1 << 20, 0, MiningRound.EMPTY).at(Mine.FLUX).status() == Status.NEED_COINS,
                "bit sem mina não libera outro ordinal");
    }

    private static void pendingSaleAndPriorities() {
        var round = round(Mine.IRON, true).finish(25_000, Economy.PRICES);
        check(round.pending(), "fixture é recibo realmente pagável");
        var before = plan(5, 0, 600, round);
        check(before.pendingSale() && before.rows().stream().allMatch(r -> r.status() == Status.PENDING_SALE),
                "nenhuma mina pode desviar da Doca com venda pendente");
        check(before.at(Mine.IRON).eligibility() == Status.READY && !before.at(Mine.IRON).readyToEnter()
                && before.highestReady().isEmpty(), "venda pendente precede entrada mesmo no Ferro");
        check(before.at(Mine.CRYSTAL).eligibility() == Status.NEED_COINS && before.at(Mine.CRYSTAL).coinsMissing() == 23,
                "recibo não vendido não vale saldo");
        check(plan(5, 0, 623, round).at(Mine.CRYSTAL).canUnlock(),
                "diagnóstico não adiciona bloqueio econômico a compradores junto ao Operador");
        var sold = round.sell(round.id());
        var after = plan(5, 0, 600 + sold.payout(), sold);
        check(!after.pendingSale() && after.at(Mine.IRON).readyToEnter()
                && after.at(Mine.CRYSTAL).status() == Status.CAN_UNLOCK, "venda real libera entrada e pode viabilizar compra");
        check(!round.sold() && sold.sold(), "planejamento não vende recibo nem reutiliza resposta anterior");
        var empty = new MiningRound("vazio", 0, 0, 30_000, 128, 1, 1, Map.of(), -1, 0, false, "", 0)
                .finish(8_000, Economy.PRICES);
        check(!plan(5, 0, 0, empty).pendingSale(), "fim sem coleta não esconde a rota");
    }

    private static void orderedRecommendationDoesNotLock() {
        check(plan(1, 0, 0, MiningRound.EMPTY).next().orElseThrow().mine() == Mine.IRON, "primeiro objetivo é Ferro");
        var early = plan(20, bit(Mine.GLACIAL), 0, round(Mine.IRON, false));
        check(early.next().orElseThrow().mine() == Mine.CRYSTAL
                && early.next().orElseThrow().status() == Status.NEED_COINS, "objetivo fica na ordem sem exigir que seja acessível");
        check(early.at(Mine.GLACIAL).readyToEnter() && early.highestReady().orElseThrow().mine() == Mine.GLACIAL,
                "uma mina adiantada, já desbloqueada, continua jogável");
        check(plan(40, 0, 0, round(Mine.RADIOACTIVE, false)).next().orElseThrow().mine() == Mine.ABYSSAL,
                "ordem após uma mina intermediária não volta ao Cristal");
        var all = plan(60, -1, 0, round(Mine.FLUX, false));
        check(all.next().isEmpty() && all.highestReady().orElseThrow().mine() == Mine.FLUX,
                "última mina não inventa uma nona e mantém repetição possível");
        var mining = plan(60, -1, 100_000_000, round(Mine.CRYSTAL, true));
        check(mining.next().isEmpty() && mining.highestReady().isEmpty(), "sem orientação de embarque durante rodada ativa");
    }

    private static void snapshotAndPerMineAgree() {
        AtomicInteger reads = new AtomicInteger();
        var round = round(Mine.IRON, false);
        var oneScan = MineAccessPlan.of(10, 0, 1_000, round, mine -> {
            reads.incrementAndGet();
            return COSTS.get(mine.ordinal());
        });
        var viaList = plan(10, 0, 1_000, round);
        check(oneScan.rows().equals(viaList.rows()) && reads.get() == Mine.values().length,
                "uma leitura por mina e cliente recebe o mesmo diagnóstico que a fonte do servidor");
        for (Mine mine : Mine.values()) {
            var entry = viaList.at(mine);
            check(entry.equals(MineAccessPlan.forMine(mine, 10, 0, 1_000, round, COSTS.get(mine.ordinal())))
                    && entry.requiredLevel() == ProgressionCatalog.requiredLevelMine(mine.ordinal()),
                    "consulta pontual confere com catálogo e progresso de " + mine);
        }
        boolean refused = false;
        try { MineAccessPlan.of(10, 0, 1000, round, Arrays.asList(0L, 1L)); }
        catch (IllegalArgumentException e) { refused = true; }
        check(refused, "tabela incompleta não pode substituir preços da configuração por defaults");
    }

    private static MiningRound round(Mine mine, boolean active) {
        return new MiningRound("teste", mine.ordinal(), 0, 60_000, 128, 1, 1,
                Map.of("minecraft:raw_iron", 4), active ? -1 : 25, active ? 0 : 24, !active, "", 0);
    }

    private static int bit(Mine mine) { return 1 << mine.ordinal(); }

    private static void check(boolean okay, String message) {
        if (!okay) throw new AssertionError(message);
        checks++;
    }
}
