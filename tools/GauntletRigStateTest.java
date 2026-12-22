import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.Infinity;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

/** Compara o desenho gerado do rig real. Não simula shaders, modelo de jogador ou FPS. */
public final class GauntletRigStateTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static final class Recorder implements ArsenalMotion.Draw {
        final List<Object> stream = new ArrayList<>();
        final int[] parts = new int[40];
        int depth;
        public void push() { depth++; stream.add("["); }
        public void pop() { check(depth-- > 0, "pop sem push"); stream.add("]"); }
        public void move(double x, double y, double z) {
            check(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z), "translação inválida");
            stream.add(List.of("m", x, y, z));
        }
        public void turn(int axis, double degrees) {
            check(axis >= 0 && axis <= 2 && Double.isFinite(degrees), "rotação inválida");
            stream.add(List.of("r", axis, degrees));
        }
        public void part(int id) { check(id >= 8 && id < parts.length, "peça inválida"); parts[id]++; stream.add(id); }
    }
    private static Recorder sample(int stage, int selected, int fired, double age, double tick, boolean motion) {
        Recorder r = new Recorder();
        ArsenalMotion.glove(r, stage, selected, fired, age, tick, false, motion);
        check(r.depth == 0, "pilha de pose não equilibrada");
        check(r.parts[8 + stage] == 1, "usar o modelo da fase");
        return r;
    }
    public static void main(String[] args) {
        for (int i = 0; i < 6; i++) {
            int stage = i + 1, bit = 1 << i;
            var idle = sample(stage, 0, 0, 0, 3.75, false);
            var selected = sample(stage, bit, 0, 200, 200, false);
            check(!idle.stream.equals(selected.stream), "selecionada deve ter silhueta própria em repouso");
            int marked = 0;
            for (int g = 0; g < 6; g++) {
                check(idle.parts[34 + g] == 0, "não revelar preparação a observadores");
                int markers = selected.parts[34 + g];
                if (i == g) check(markers >= 1 && markers <= 2, "marcadores estáticos da Joia");
                else check(markers == 0, "não marcar as outras Joias");
                marked += markers;
            }
            var still = sample(stage, bit, bit, 0.5, 101, false);
            var later = sample(stage, bit, bit, 31.5, 132, false);
            check(still.stream.equals(later.stream), "movimento reduzido exige pose fixa");
            check(Arrays.stream(still.parts, 34, 40).sum() == marked, "sem faíscas no gesto reduzido");
            check(!selected.stream.equals(still.stream), "gesto confirmado deve ser legível com movimento reduzido");
            check(sample(stage, bit, bit, 32, 133, false).stream.equals(selected.stream), "expiração volta ao repouso");
            check(!sample(stage, bit, bit, 8.5, 108, true).stream
                    .equals(sample(stage, bit, bit, 15.5, 115, true).stream), "movimento habilitado anima a pose");
        }
        var snap = sample(6, Infinity.POWER | Infinity.MIND, Infinity.ALL, 1, 777, false);
        var end = sample(6, Infinity.POWER | Infinity.MIND, Infinity.ALL, 30, 806, false);
        check(snap.stream.equals(end.stream), "Estalo reduzido não pisca nem sacode");
        System.out.println("Rig 0.48: encaixes preparados, gesto confirmado, pose estável e Estalo reduzido.");
    }
}
