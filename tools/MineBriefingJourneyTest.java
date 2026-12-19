import br.com.mineflux.client.MineBriefingHint;
import br.com.mineflux.client.MineBriefingHint.Cue;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.ActivePowers.Slot;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.FerroUnstableVein.End;
import br.com.mineflux.core.FerroUnstableVein.RingCue;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineAdmission;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MineWayfinding;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.StrataSample;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Liga modelos reais de aceitação, orientação e pagamento; não simula a ação NeoForge. */
public final class MineBriefingJourneyTest {
    private static final Mine IRON = Mine.IRON;
    private static final String RAW_IRON = "minecraft:raw_iron", IRON_ORE = "minecraft:iron_ore";
    private static final int F = MineLayout.FLOOR, CHAMBER = 1536;
    private static final long START = 1_000L;
    private static final MiningAttributes INDUSTRIAL = new MiningAttributes(Gear.INDUSTRIAL, 1,
            ProgressionData.EMPTY, CardAlbum.EMPTY, null);
    private static final MineDynamics DYNAMICS = new MineDynamics(IRON, 0, 2);
    private static final long WARNING = first(MineDynamics.Phase.WARNING), PULSE = first(MineDynamics.Phase.ACTIVE);
    private static final MineDynamics.State WINDOW = DYNAMICS.state(PULSE);
    private static final List<Ore> GENERATED = oresInPulse();
    private static int checks;

    private record Ore(int x, int y, int z) {
        long key() { return (x + 16) * 8192L + (z + 16) * 256L + y; }
    }

    private enum Return { PHYSICAL, SHORTCUT, TIMEOUT, LATE_POSITION }
    private record Outcome(MiningRound receipt, int sample) {}

    private static void require(boolean condition, String explanation) {
        checks++;
        if (!condition) throw new AssertionError(explanation);
    }

    private static long first(MineDynamics.Phase phase) {
        for (long tick = 0; tick < MineDynamics.CYCLE_TICKS; tick++)
            if (DYNAMICS.state(tick).phase() == phase) return tick;
        throw new AssertionError("sem fase " + phase);
    }

    private static long time(long tick) { return START + 50L * tick; }

    private static MiningRound start(String id, Mine mine) {
        return INDUSTRIAL.start(id, mine.ordinal(), START, 180, 128, Economy.defaultMineMultiplier(mine), 1);
    }

    private static List<Ore> oresInPulse() {
        var candidates = new ArrayList<Ore>();
        MineLayout.fillPit(IRON, 42L, (x, y, z, block) -> {
            if (IRON_ORE.equals(block) && StrataSample.isNativeOre(block) && MineLayout.isMineable(IRON, x, y, z)
                    && MineDynamics.zoneAt(x - IRON.originX(), z) == WINDOW.zone()) {
                candidates.add(new Ore(x, y, z));
            }
        });
        // Escolhe uma célula que o gerador realmente produz em cada faixa e uma quarta para V.
        var top = candidates.stream().filter(ore -> ore.y() >= F - 3).findFirst().orElseThrow();
        var middle = candidates.stream().filter(ore -> ore.y() >= F - 7 && ore.y() < F - 3).findFirst().orElseThrow();
        var deep = candidates.stream().filter(ore -> ore.y() < F - 7).findFirst().orElseThrow();
        var power = candidates.stream().filter(ore -> ore.y() < F - 7 && !ore.equals(deep)).findFirst().orElseThrow();
        return List.of(top, middle, deep, power);
    }

    private static void realExitMarker() {
        var ladder = MineWayfinding.resolve(CHAMBER, true, -1, StrataSample.NONE,
                CHAMBER + .5, F - 6, MineLayout.PIT + .5, 0);
        var rim = MineWayfinding.resolve(CHAMBER, true, -1, StrataSample.NONE,
                CHAMBER + .5, F + 1, MineLayout.PIT + 2.5, 0);
        require(ladder.target() == MineWayfinding.Target.EXIT_LADDER && ladder.direction() == MineWayfinding.Direction.UP
                        && rim.target() == MineWayfinding.Target.EXIT,
                "extração sugere subir da escada e aponta à saída ao chegar no anel");
        var goal = rim.next();
        int x = (int)Math.floor(goal.x()) - CHAMBER + IRON.originX();
        int y = (int)Math.floor(goal.y()), z = (int)Math.floor(goal.z());
        require(MineLayout.onExit(IRON, x, y, z) && !MineLayout.onExit(IRON, x, y + 1, z)
                        && !MineLayout.onExit(IRON, IRON.spawn().x(), IRON.spawn().y(), IRON.spawn().z()),
                "a posição de saída é o gatilho real, não a chegada nem o bloco acima");
    }

    private static Outcome attempt(boolean sampleChosen, boolean acceptedVein, int bandsVisited, Return via) {
        String id = "ferro-" + sampleChosen + "-" + acceptedVein + "-" + bandsVisited + "-" + via;
        var round = start(id, IRON);
        var vein = new FerroUnstableVein(id);
        int sample = sampleChosen ? StrataSample.STARTED : StrataSample.NONE;
        var warning = DYNAMICS.state(WARNING);
        if (sampleChosen) {
            var open = MineBriefingHint.from(round, round.secondsLeft(time(WARNING)), FerroUnstableVein.HUD_OFFERED,
                    -1, warning.phase(), warning.zone(), sample);
            require(open.primary() == Cue.SAMPLE_MINE && open.secondary() == Cue.VEIN_OFFER
                            && open.sampleCount() == 0 && open.band().equals(StrataSample.nextMissingBand(sample)),
                    "ver oferta não substitui Amostra escolhida nem grava adesão à Veia");
        }
        if (acceptedVein) {
            require(vein.ringCue(round, time(WARNING), WARNING, warning, false, true) == RingCue.USE_WHILE_CROUCHED
                            && vein.ringCue(round, time(WARNING), WARNING, warning, true, false) == RingCue.EQUIP_LOAN
                            && vein.ringCue(round, time(WARNING), WARNING, warning, true, true) == RingCue.ACCEPT
                            && vein.phase() == FerroUnstableVein.Phase.AVAILABLE,
                    "ler aro distingue agachar/empréstimo sem aceitar automaticamente");
            require(vein.accept(round, time(WARNING), WARNING, DYNAMICS.state(WARNING))
                            && !vein.accept(round, time(WARNING), WARNING, DYNAMICS.state(WARNING)),
                    "aceitar uma única vez durante a janela não é bônus concedido");
            var waiting = MineBriefingHint.from(round, round.secondsLeft(time(WARNING)), FerroUnstableVein.HUD_IN_PROGRESS,
                    vein.zone(), warning.phase(), warning.zone(), sample);
            require(vein.ringCue(round, time(WARNING), WARNING, warning, true, true) == RingCue.ACCEPTED_WAITING
                            && waiting.primary() == Cue.VEIN_WAIT && waiting.secondary() == Cue.SAMPLE_INCOMPLETE && waiting.sampleCount() == 0 && waiting.band() == null,
                    "antes do pulso, esperar não conta como coleta nem aponta dois alvos de uma vez");
        }

        var powers = new ActivePowers(INDUSTRIAL);
        var cell = GENERATED.get(3);
        if (!powers.spend(Slot.TOOL, PULSE, time(PULSE)))
            throw new AssertionError("o poder industrial deve estar disponível no núcleo com energia suficiente");
        var powerCollection = round.collect(Map.of(RAW_IRON, 1), time(PULSE));
        int derived = powerCollection.used() - round.used();
        require(derived == 1 && StrataSample.collect(sample, cell.y(), false, derived, true) == sample
                        && !vein.ore(powerCollection, id, time(PULSE), PULSE, WINDOW,
                               cell.x() - IRON.originX(), cell.z(), cell.key(), false, derived),
                "V pode acrescentar recurso aceito, mas origem derivada não conta para Amostra nem Veia");
        round = powerCollection;

        for (int i = 0; i < bandsVisited; i++) {
            var ore = GENERATED.get(i);
            long tick = PULSE + 1 + i;
            var collected = round.collect(Map.of(RAW_IRON, 1), time(tick));
            int accepted = collected.used() - round.used();
            sample = StrataSample.collect(sample, ore.y(), true, accepted, StrataSample.isNativeOre(IRON_ORE));
            if (acceptedVein && i < FerroUnstableVein.ORE_BLOCKS) {
                require(!vein.ore(collected, "id-antigo", time(tick), tick, DYNAMICS.state(tick),
                                ore.x() - IRON.originX(), ore.z(), ore.key(), true, accepted),
                        "o evento de mineração de outra rodada não estabiliza");
                require(vein.ore(collected, id, time(tick), tick, DYNAMICS.state(tick),
                                ore.x() - IRON.originX(), ore.z(), ore.key(), true, accepted)
                                && !vein.ore(collected, id, time(tick), tick, DYNAMICS.state(tick),
                                ore.x() - IRON.originX(), ore.z(), ore.key(), true, accepted),
                        "o mesmo bloco aceito não conta duas vezes");
            }
            round = collected;
        }

        long handover = time(PULSE + 100);
        if (via == Return.TIMEOUT || via == Return.LATE_POSITION) handover = round.endsAt();
        boolean canEarn = acceptedVein && bandsVisited >= FerroUnstableVein.ORE_BLOCKS;
        int expectedBands = sampleChosen ? bandsVisited : 0;
        require(StrataSample.count(sample) == expectedBands && StrataSample.complete(sample) == (expectedBands == 3)
                        && (vein.phase() == FerroUnstableVein.Phase.STABILIZED) == canEarn,
                "cada faixa conta uma vez, e estabilização da Veia continua independente da Amostra");
        if (canEarn) {
            int status = vein.hudStatus(round, handover, PULSE + 100, DYNAMICS.state(PULSE + 100));
            var state = DYNAMICS.state(PULSE + 100);
            var brief = MineBriefingHint.from(round, round.secondsLeft(handover), status, vein.zone(),
                    state.phase(), state.zone(), sample);
            if (handover < round.endsAt())
                require(status == FerroUnstableVein.HUD_STABILIZED
                                && ExtractionDecision.evaluate(round, round.secondsLeft(handover), Contract.CONFIRMED)
                                == Recommendation.EXTRACT_CONTRACT
                                && brief.primary() == Cue.VEIN_EXIT && brief.secondary() == Cue.SAMPLE_READY
                                && vein.ringCue(round, handover, PULSE + 100, state, true, true) == RingCue.EXTRACT,
                        "orientação prioriza saída física sem confundir o selo já conquistado");
            else
                require(status == FerroUnstableVein.HUD_NONE && brief.primary() == Cue.TIME_OUT
                                && brief.secondary() == Cue.SAMPLE_READY && !brief.showDirection() && !brief.showEndHint()
                                && vein.ringCue(round, handover, PULSE + 100, state, true, true) == RingCue.NONE,
                        "tempo zero desativa seta/atalho para bônus sem apagar o selo");

        }

        End end = via == Return.PHYSICAL || via == Return.LATE_POSITION ? End.PHYSICAL_EXIT : End.OTHER;
        long actual = vein.finish(round, handover, end);
        var receipt = round.finish(handover, Economy.PRICES, actual);
        long extra = canEarn && via == Return.PHYSICAL ? FerroUnstableVein.BONUS : 0L;
        require(receipt.id().equals(id) && receipt.used() == bandsVisited + 1 && receipt.pending()
                        && receipt.exitBonus() == extra && receipt.payout() == 6L * (1 + bandsVisited) + extra
                        && vein.finish(receipt, handover + 100, end) == 0L,
                "recibo contém coleta base e somente o extra de saída válido");
        require(StrataSample.read(receipt, id, sample) == sample
                        && StrataSample.read(start(id + "-nova", IRON), id, sample) == StrataSample.NONE
                        && StrataSample.read(start(id, Mine.CRYSTAL), id, sample) == StrataSample.NONE,
                "selo/andamento acompanha o mesmo ID fechado, sem vazar a outra rodada ou mina");
        return new Outcome(receipt, sample);
    }

    private static void admission() {
        var service = new ActivePowers(new MiningAttributes(null, 0, ProgressionData.EMPTY, CardAlbum.EMPTY, null));
        require(service.power(Slot.TOOL) == ActivePower.NONE && !service.spend(Slot.TOOL, PULSE),
                "picareta de serviço não ganha ativação V ao entrar");
        require(new ActivePowers(INDUSTRIAL).power(Slot.TOOL) == ActivePower.STRIKE
                        && StrataSample.permitsOptIn(MiningRound.EMPTY, "")
                        && !StrataSample.permitsOptIn(start("ativa", IRON), "ativa"),
                "a ação V é do equipamento, a Amostra é uma escolha separada e anterior à entrada");
    }

    private static void closeAndReplay(Outcome outcome) {
        var receipt = outcome.receipt();
        var plan = MineAccessPlan.forMine(IRON, 1, 0, 0, receipt, 0);
        require(!StrataSample.permitsOptIn(receipt, receipt.id())
                        && MineAdmission.entrance(plan, true) == MineAdmission.Block.RECEIPT_PENDING,
                "nem rodada normal nem nova Amostra substituem recibo pendente");
        require(ReceiptJourney.saleMatches(receipt, receipt, true) && !ReceiptJourney.saleMatches(receipt, receipt, false),
                "venda continua explícita e vinculada ao recibo");
        var sold = receipt.sell(receipt.id());
        require(sold.sold() && sold.payout() == receipt.payout()
                        && sold.sell(sold.id()) == sold && StrataSample.read(sold, sold.id(), outcome.sample()) == outcome.sample()
                        && StrataSample.permitsOptIn(sold, sold.id()) && !StrataSample.permitsOptIn(sold, "outro-id"),
                "reabrir/marcar venda não altera selo nem duplica pagamento; pode escolher nova Amostra após vender");
    }

    public static void main(String[] args) {
        admission();
        realExitMarker();
        var normal = attempt(false, false, 3, Return.PHYSICAL);
        var sampleOnly = attempt(true, false, 3, Return.PHYSICAL);
        var both = attempt(true, true, 3, Return.PHYSICAL);
        var shortcut = attempt(true, true, 3, Return.SHORTCUT);
        var timeout = attempt(true, true, 3, Return.TIMEOUT);
        var late = attempt(true, true, 3, Return.LATE_POSITION);
        var partial = attempt(true, true, 1, Return.PHYSICAL);
        require(normal.sample() == StrataSample.NONE && StrataSample.complete(sampleOnly.sample())
                        && sampleOnly.receipt().payout() == normal.receipt().payout()
                        && normal.receipt().payout() == 24L && both.receipt().payout() == 48L,
                "Amostra não paga: comparação mesma coleta, mesmo equipamento, antes do extra da Veia");
        require(StrataSample.complete(shortcut.sample()) && StrataSample.complete(timeout.sample())
                        && StrataSample.complete(late.sample()) && StrataSample.count(partial.sample()) == 1
                        && !StrataSample.complete(partial.sample()) && partial.receipt().payout() == 12L,
                "atalho/expiração não anulam selo já conquistado; registro parcial não vira selo");
        closeAndReplay(shortcut);
        closeAndReplay(both);
        System.out.println("Briefing da mina: " + checks + " verificações de V, Amostra, Veia, saída, recibo e nova rodada.");
    }
}
