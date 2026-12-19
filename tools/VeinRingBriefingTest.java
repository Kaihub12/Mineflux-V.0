import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.FerroUnstableVein.RingCue;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import java.util.Map;

/** O briefing lê o mesmo relógio e a mesma autorização usados pelo clique de adesão. */
public final class VeinRingBriefingTest {
    private static final String ID = "briefing";
    private static final MineDynamics DYNAMICS = new MineDynamics(Mine.IRON, 0L, 2);
    private static final int BAG = 8;
    private static int checks;

    private static MiningRound round(String id, Mine mine, long end, int used) {
        return new MiningRound(id, mine.ordinal(), 0L, end, BAG, 1, 1,
                Map.of("minecraft:raw_iron", used), -1, 0, false, "", 0);
    }

    private static long first(MineDynamics.Phase phase) {
        for (long tick = 0; tick < MineDynamics.CYCLE_TICKS; tick++)
            if (DYNAMICS.state(tick).phase() == phase) return tick;
        throw new AssertionError("fase não encontrada: " + phase);
    }

    private static void require(boolean actual, String label) {
        checks++;
        if (!actual) throw new AssertionError(label);
    }

    private static void expect(RingCue expected, FerroUnstableVein vein, MiningRound round, long tick,
                               boolean crouching, boolean loan) {
        var state = DYNAMICS.state(tick);
        var phaseBefore = vein.phase();
        int progressBefore = vein.progress();
        var actual = vein.ringCue(round, tick * 50L, tick, state, crouching, loan);
        require(actual == expected, "esperava " + expected + ", recebido " + actual);
        require(vein.phase() == phaseBefore && vein.progress() == progressBefore, "consulta não altera a tentativa");
    }

    public static void main(String[] args) {
        long warning = first(MineDynamics.Phase.WARNING);
        long active = first(MineDynamics.Phase.ACTIVE);
        long pulseEnd = active + DYNAMICS.state(active).ticksRemaining();
        var round = round(ID, Mine.IRON, 90_000L, 0);
        var vein = new FerroUnstableVein(ID);

        expect(RingCue.NONE, vein, round, warning, false, false);
        expect(RingCue.WAIT_FOR_WARNING, vein, round, warning - 1, false, true);
        expect(RingCue.USE_WHILE_CROUCHED, vein, round, warning, false, true);
        expect(RingCue.EQUIP_LOAN, vein, round, warning, true, false);
        expect(RingCue.ACCEPT, vein, round, warning, true, true);
        expect(RingCue.NO_SPACE, vein, round(ID, Mine.IRON, 90_000L, BAG - 1), warning, true, true);
        expect(RingCue.ACCEPT, vein, round(ID, Mine.IRON, 90_000L, BAG - 2), warning, true, true);
        expect(RingCue.WINDOW_CLOSED, vein, round(ID, Mine.IRON, warning * 50L + 12_000, 0),
                warning, true, true); // não sobra a reserva mínima depois de aguardar o pulso
        expect(RingCue.WINDOW_CLOSED, vein, round, pulseEnd - 159, true, true);
        expect(RingCue.ACCEPT, vein, round, pulseEnd - 160, true, true);
        expect(RingCue.NONE, vein, round(ID, Mine.CRYSTAL, 90_000L, 0), warning, true, true);
        expect(RingCue.NONE, vein, round("outra", Mine.IRON, 90_000L, 0), warning, true, true);
        expect(RingCue.NONE, vein, round(ID, Mine.IRON, warning * 50L, 0), warning, true, true);
        expect(RingCue.NONE, vein, round.finish(0L, Map.of()), warning, true, true);

        require(vein.accept(round, warning * 50L, warning, DYNAMICS.state(warning)), "adesão original");
        expect(RingCue.ACCEPTED_WAITING, vein, round, warning, false, true);
        expect(RingCue.ACCEPTED_ACTIVE, vein, round, active, true, true);
        expect(RingCue.ATTEMPT_FULL, vein, round(ID, Mine.IRON, 90_000L, BAG), active, true, true);
        expect(RingCue.LOST, vein, round, pulseEnd, false, true);
        require(vein.phase() == FerroUnstableVein.Phase.STABILIZING, "clique não antecipa expiração");
        require(vein.expire(pulseEnd), "expiração continua sendo decidida pelo evento original");
        expect(RingCue.LOST, vein, round, pulseEnd, true, true);

        var ready = new FerroUnstableVein(ID);
        var state = DYNAMICS.state(active);
        require(ready.accept(round, active * 50L, active, state), "adesão durante pulso");
        for (int i = 0; i < FerroUnstableVein.ORE_BLOCKS; i++) {
            require(ready.ore(round, ID, active * 50L, active,
                    state, MineDynamics.zoneCenterX(state.zone()), MineDynamics.zoneCenterZ(state.zone()), i, true, 1),
                    "coleta válida " + i);
        }
        expect(RingCue.EXTRACT, ready, round, active, false, true);
        expect(RingCue.EXTRACT, ready, round(ID, Mine.IRON, 90_000L, BAG), active, true, true);
        expect(RingCue.NONE, ready, round, 1800, true, true);
        require(ready.finish(round, active * 50L, FerroUnstableVein.End.PHYSICAL_EXIT) == FerroUnstableVein.BONUS,
                "prévia não consome o bônus");
        expect(RingCue.NONE, ready, round, active, true, true);

        System.out.println("VeinRingBriefingTest: " + checks + " verificações");
    }
}
