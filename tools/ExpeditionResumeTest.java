import br.com.mineflux.client.NexusResumeHint;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.ExpeditionGuide.Action;
import br.com.mineflux.core.ExpeditionGuide.Destination;
import br.com.mineflux.core.ExpeditionGuide.Place;
import br.com.mineflux.core.ExpeditionGuide.Route;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAccessPlan.Status;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.NexusNavigation;
import br.com.mineflux.core.NexusNavigation.Target;
import br.com.mineflux.core.NexusServiceAdvice;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.RoundViewRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Simula chegada dos estados da sessão com as mesmas regras usadas por Guia, placas e recibo. */
public final class ExpeditionResumeTest {
    private static final String RAW_IRON = "minecraft:raw_iron";
    private static final Mine IRON = Mine.IRON, CRYSTAL = Mine.CRYSTAL;
    private static final int QUALIFIED = ProgressionCatalog.requiredLevelMine(CRYSTAL.ordinal());
    private static final long START = 1_000L, NOW = 30_000L, COST = 731L, INITIAL_COINS = 688L;
    private static final List<Long> COSTS = Arrays.stream(Mine.values())
            .map(mine -> mine == CRYSTAL ? COST : mine.unlockCost).toList();
    private static int count;

    private static void check(boolean valid, String problem) {
        count++;
        if (!valid) throw new AssertionError(problem);
    }

    private static MiningRound open(Mine mine, String id) {
        return new MiningRound(id, mine.ordinal(), START, 181_000L, 128,
                1.0, 1.0, Map.of(), -1, 0, false, "", 0);
    }

    private static MineAccessPlan access(MiningRound round, long coins, int level, int unlocked) {
        return MineAccessPlan.of(level, unlocked, coins, round, COSTS);
    }

    private static ExpeditionGuide.Guidance atHub(MiningRound round) {
        var returnPoint = NexusNavigation.MINE_RETURN;
        return ExpeditionGuide.resolve(Place.HUB, round, returnPoint.x(), returnPoint.z());
    }

    private static void firstVisit() {
        var waiting = atHub(null);
        check(waiting.route() == Route.SYNC && waiting.action() == Action.NONE && waiting.waypoint() == null,
                "chegar ao Nexus antes do snapshot não deve confundir sincronização com perfil sem rodada");
        var empty = MiningRound.EMPTY;
        var spawn = HubLayout.SPAWN;
        var first = ExpeditionGuide.resolve(Place.HUB, empty, spawn.x(), spawn.z());
        check(first.destination() == Destination.IRON && first.action() == Action.NONE && first.waypoint() != null,
                "próxima etapa inicial orienta Ferro, mas não abre automaticamente o Planejador");
        check(NexusServiceAdvice.dock(empty) == NexusServiceAdvice.Dock.FIRST_TRIP
                        && access(empty, 0, 1, 0).next().orElseThrow().mine() == IRON,
                "Doca e plano do perfil novo não inventam uma venda anterior");
        check(NexusResumeHint.action(true, false, true, Target.FIRST_MINE, false) == NexusResumeHint.Action.GUIDE,
                "quando a planta fica oculta, a orientação inicial é um convite ao Guia, não uma ação automática");
        check(!ReceiptJourney.replayMatches(empty, empty, true) && !ReceiptJourney.saleMatches(empty, empty, true)
                        && ReceiptJourney.postSalePlan(empty, true, 1, 0, 0L, COSTS).isEmpty(),
                "comandos antigos não iniciam expedição, pagam ou sugerem investimento");
        check(ExpeditionGuide.resolve(Place.OTHER, null, 0, 0).action() == Action.ENTER_HUB,
                "fora do Nexus, entrar é uma ação que o jogador precisa escolher");
    }

    private record Ore(int x, int z) {}

    private static long first(MineDynamics dynamics, MineDynamics.Phase phase) {
        for (long tick = 0; tick < MineDynamics.CYCLE_TICKS; tick++)
            if (dynamics.state(tick).phase() == phase) return tick;
        throw new AssertionError("sem fase de teste: " + phase);
    }

    private static MiningRound interrupted() {
        var started = open(IRON, "ferro-interrompida");
        var dynamics = new MineDynamics(IRON, 0L, 2);
        long warning = first(dynamics, MineDynamics.Phase.WARNING), pulse = first(dynamics, MineDynamics.Phase.ACTIVE);
        var contract = new FerroUnstableVein(started.id());
        check(contract.accept(started, START + warning * 50L, warning, dynamics.state(warning)),
                "controle da fixture: aceitação no aviso de pulso verdadeiro");
        var livePulse = dynamics.state(pulse);
        var ores = new java.util.ArrayList<Ore>();
        MineLayout.fillPit(IRON, 42L, (x, y, z, block) -> {
            if (y == MineLayout.FLOOR && block.equals("minecraft:iron_ore")
                    && MineLayout.isMineable(IRON, x, y, z)
                    && MineDynamics.zoneAt(x - IRON.originX(), z) == livePulse.zone()) ores.add(new Ore(x, z));
        });
        check(ores.size() >= FerroUnstableVein.ORE_BLOCKS, "dois minérios reais no quadrante do pulso");
        long atPulse = START + pulse * 50L;
        var active = started;
        for (int i = 0; i < FerroUnstableVein.ORE_BLOCKS; i++) {
            var ore = ores.get(i);
            var collected = active.collect(Map.of(RAW_IRON, 1), atPulse);
            check(contract.ore(collected, started.id(), atPulse, pulse, livePulse,
                            ore.x() - IRON.originX(), ore.z(), ((long) ore.x() << 32) | Integer.toUnsignedLong(ore.z()),
                            true, collected.used() - active.used()), "checkpoint aceito antes da desconexão");
            active = collected;
        }
        active = active.collect(Map.of(RAW_IRON, 7 - active.used()), atPulse + 100L);
        var beforeLeave = RoundViewRequest.from(active);
        check(beforeLeave.matches(started) && beforeLeave.matches(active) && !beforeLeave.matches(null)
                        && !beforeLeave.matches(open(IRON, "outro-ferro")),
                "leitura adiada pode acompanhar coleta do mesmo ID, nunca outra rodada ou snapshot ausente");
        check(atHub(active).route() == Route.SYNC
                        && ExpeditionGuide.resolve(Place.MINE, active, IRON.originX(), 0).route() == Route.MINE
                        && NexusServiceAdvice.dock(active) == NexusServiceAdvice.Dock.ROUND_ACTIVE,
                "rodada ativa só comunica condição da mina onde ela está, sem venda ou rota falsa na transição");
        check(ReceiptJourney.finishMatches(active.id(), active, true)
                        && !ReceiptJourney.finishMatches(active.id(), active, false)
                        && !ReceiptJourney.finishMatches("outro-ferro", active, true)
                        && contract.hudStatus(active, atPulse + 100L, pulse + 2, dynamics.state(pulse + 2))
                                == FerroUnstableVein.HUD_STABILIZED
                        && ExtractionDecision.evaluate(active, active.secondsLeft(atPulse), Contract.CONFIRMED)
                                == Recommendation.EXTRACT_CONTRACT,
                "antes de desconectar, a Veia estava estabilizada mas ainda dependia da saída física");
        check(access(active, INITIAL_COINS, QUALIFIED, 0).next().isEmpty()
                        && !access(active, INITIAL_COINS, QUALIFIED, 0).at(IRON).readyToEnter(),
                "uma rodada ativa não oferece segundo ingresso ou planejamento pós-venda");

        // Caminho de fechamento não físico: mesma liquidação do núcleo; não executa evento NeoForge.
        long noExtra = contract.finish(active, atPulse + 1_000, FerroUnstableVein.End.OTHER);
        var owed = active.finish(atPulse + 1_000, Economy.PRICES, noExtra);
        check(owed.pending() && !owed.sold() && owed.id().equals(active.id()) && owed.used() == 7
                        && owed.resources().equals(active.resources()) && owed.capacity() == active.capacity()
                        && owed.payout() == 42L && owed.exitBonus() == 0L && owed.finish(NOW + 5_000, Economy.PRICES) == owed,
                "interrupção preserva coleta, identificação e capacidade, liquida valor base uma vez, sem extra");
        check(!beforeLeave.matches(owed) && !ReceiptJourney.finishMatches(active.id(), owed, true),
                "uma mochila adiada da rodada que foi encerrada não vira tela de outra fase");
        check(ExpeditionGuide.resolve(Place.MINE, owed, IRON.originX(), 0).route() == Route.SYNC,
                "recibo antes da mudança de dimensão aguarda sincronização");
        return owed;
    }

    private static MiningRound pendingAndSale(MiningRound owed) {
        var guide = atHub(owed);
        var plan = access(owed, INITIAL_COINS, QUALIFIED, 0);
        check(guide.destination() == Destination.MARKET && guide.action() == Action.OPEN_RECEIPT && guide.waypoint() != null
                        && NexusServiceAdvice.dock(owed) == NexusServiceAdvice.Dock.SELL
                        && NexusServiceAdvice.gallery(owed, plan).action() == NexusServiceAdvice.GalleryAction.SELL_FIRST,
                "reconexão pendente repete orientação coerente em Guia, Doca e Galeria");
        check(NexusResumeHint.action(true, false, true, Target.SELL, false) == NexusResumeHint.Action.RECEIPT
                        && NexusResumeHint.action(true, true, true, Target.SELL, false) == NexusResumeHint.Action.NONE,
                "texto de recibo substitui planta desligada, sem ocupar espaço de novo se ela está ligada");
        check(ReceiptJourney.postSalePlan(owed, true, QUALIFIED, 0, INITIAL_COINS, COSTS).isEmpty()
                        && !ExpeditionGuide.mayPrepare(Place.HUB, owed)
                        && !ReceiptJourney.replayMatches(owed, owed, true)
                        && MineAdmission.entrance(plan.at(IRON), true) == MineAdmission.Block.RECEIPT_PENDING,
                "consulta não trata a coleta pendente como saldo, venda nem direito a repetir");
        var requested = RoundViewRequest.from(owed);
        check(requested.matches(owed) && !requested.matches(null) && !requested.matches(MiningRound.EMPTY)
                        && !requested.matches(open(IRON, "outra").collect(Map.of(RAW_IRON, 7), NOW).finish(NOW + 1, Economy.PRICES)),
                "recibo adiado só pode voltar ao mesmo ID e fase, não a outro servidor que ainda carrega");
        check(ReceiptJourney.saleMatches(owed, owed, true) && !ReceiptJourney.saleMatches(owed, owed, false)
                        && owed.sell("id-obsoleto") == owed,
                "fechar/reabrir não vende; venda real verifica ID e dimensão");
        var sold = owed.sell(owed.id());
        check(sold.sold() && sold.payout() == 42L && sold.id().equals(owed.id()) && sold.resources().equals(owed.resources())
                        && !requested.matches(sold) && !ReceiptJourney.saleMatches(owed, sold, true)
                        && !ReceiptJourney.navigationMatches(owed, sold, true) && sold.sell(owed.id()) == sold,
                "quando a fase muda, a tela adiada e o clique antigo perdem validade e não há receita repetida");
        return sold;
    }

    private static void nextMine(MiningRound sold) {
        long balance = Economy.saturatedAdd(INITIAL_COINS, sold.payout());
        var postSale = ReceiptJourney.postSalePlan(sold, true, QUALIFIED, 0, balance, COSTS).orElseThrow();
        var next = postSale.next().orElseThrow();
        var resumeAfterSale = atHub(sold);
        check(balance == 730L && resumeAfterSale.route() == Route.AFTER_SALE && resumeAfterSale.destination() == Destination.NONE
                        && NexusServiceAdvice.dock(sold) == NexusServiceAdvice.Dock.SOLD,
                "retomar recibo já pago dá orientação, não gasta, repete ou reaplica crédito");
        boolean postSaleChoice = ExpeditionGuide.mayPrepare(Place.HUB, sold);
        check(NexusResumeHint.action(true, false, true, null, postSaleChoice) == NexusResumeHint.Action.GUIDE
                        && NexusResumeHint.action(false, false, true, null, postSaleChoice) == NexusResumeHint.Action.NONE,
                "com HUD visível, voltar de venda mantém ação mesmo sem marca; com HUD oculto não reaparece");
        check(next.mine() == CRYSTAL && next.status() == Status.NEED_COINS && next.coinsMissing() == 1L
                        && ExpeditionGuide.galleryRecommendation(postSale).orElseThrow().mine() == IRON,
                "a meta continua Cristal com preço real, alternativa é uma mina aberta; não recobra a venda");
        var affordable = access(sold, COST, QUALIFIED, 0);
        var stop = ExpeditionGuide.galleryRecommendation(affordable).orElseThrow();
        check(stop.mine() == CRYSTAL && stop.canUnlock() && !stop.readyToEnter()
                        && NexusServiceAdvice.gallery(sold, affordable).recommended() == CRYSTAL,
                "ter nível e saldo exatos recomenda consultar Cristal, sem tratar como liberada");
        var mark = ExpeditionGuide.togglePreparation(Place.HUB, sold, null, sold.id(), Target.TERMINAL);
        var landing = NexusNavigation.MINE_RETURN;
        var guide = ExpeditionGuide.resolve(Place.HUB, sold, landing.x(), landing.z(), mark, stop.mine());
        var physical = NexusNavigation.galleryRoute(CRYSTAL);
        check(guide.destination() == Destination.TERMINAL && guide.waypoint().equals(physical.approach())
                        && MineLayout.hubPortal(physical.approach().x(), physical.consultationY(), physical.approach().z()) == null,
                "consultar Galeria leva ao ponto de leitura, não à soleira");
        int previouslyUnlocked = 1 << CRYSTAL.ordinal();
        var revisited = access(sold, 0, QUALIFIED, previouslyUnlocked).at(CRYSTAL);
        check(revisited.readyToEnter() && !revisited.canUnlock()
                        && MineAdmission.entrance(revisited, true) == MineAdmission.Block.READY,
                "mina liberada antes de sair continua aberta depois, sem cobrança com saldo zero");

        var explicitView = RoundViewRequest.from(sold);
        var newRound = open(CRYSTAL, "cristal-seguinte");
        check(ReceiptJourney.replayMatches(sold, sold, true) && sold.mine() == IRON.ordinal()
                        && !ReceiptJourney.replayMatches(sold, newRound, true)
                        && explicitView.matches(sold) && !explicitView.matches(newRound)
                        && ExpeditionGuide.validPreparation(Place.MINE, newRound, mark) == null,
                "replay explícito é da mina já jogada; abertura e waypoint velhos perdem validade na rodada seguinte");
        var empty = open(IRON, "sem-coleta").finish(NOW, Economy.PRICES);
        check(NexusServiceAdvice.dock(empty) == NexusServiceAdvice.Dock.NO_HAUL
                        && !empty.pending() && ReceiptJourney.postSalePlan(empty, true, QUALIFIED, 0, balance, COSTS).isEmpty(),
                "interrupção vazia não gera dívida, crédito ou meta de compra");
        var last = open(Mine.FLUX, "fim").collect(Map.of("minecraft:ancient_debris", 1), NOW)
                .finish(NOW + 5, Economy.PRICES).sell("fim");
        check(last.sold() && access(last, 0, ProgressionCatalog.requiredLevelMine(Mine.FLUX.ordinal()), 1 << Mine.FLUX.ordinal()).next().isEmpty(),
                "reabrir a última mina não oferece novamente Ferro como próxima");
    }

    public static void main(String[] args) {
        firstVisit();
        nextMine(pendingAndSale(interrupted()));
        System.out.println("Retomada: " + count + " verificações do estado inicial, rodada interrompida, venda, guia e próximo portal.");
    }
}
