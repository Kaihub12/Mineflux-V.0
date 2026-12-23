import br.com.mineflux.core.GauntletReadout;
import br.com.mineflux.core.Infinity;

/** Teste da apresentação: uma Joia adquirida não é necessariamente uma Joia preparada. */
public final class GauntletReadoutTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        // Diferentes contagens de mineração do perfil devem gerar a mesma ordem de desbloqueio.
        for (int stage = 0; stage <= 6; stage++) {
            int[] manual = {0, 0, 0, 0, 0, 0};
            for (int i = 0; i < stage; i++) manual[i] = Infinity.goal(i % 5);
            int available = (1 << stage) - 1;
            for (int mask = 0; mask <= 127; mask++) {
                int subset = mask & available;
                int expected = Integer.bitCount(subset) > 3 ? 0 : subset;
                String label = "etapa=" + stage + " máscara=" + mask;
                check(GauntletReadout.preparedMask(Infinity.stage(manual), mask) == expected, label);
                for (int gem = 0; gem < 6; gem++) {
                    var socket = gem >= stage ? GauntletReadout.Socket.EMPTY
                            : ((expected & (1 << gem)) == 0 ? GauntletReadout.Socket.UNLOCKED : GauntletReadout.Socket.PREPARED);
                    check(GauntletReadout.socket(gem, stage, mask) == socket, label + " encaixe=" + gem);
                }
            }
            check(GauntletReadout.socket(-1, stage, 0) == GauntletReadout.Socket.EMPTY, "índice inferior");
            check(GauntletReadout.socket(6, stage, 0) == GauntletReadout.Socket.EMPTY, "índice superior");
        }
        long now = 9_000_000L;
        long[] offsets = {-1000, -1, 0, 1, 999, 1000, 1001, 60_000, 180_000};
        int[] seconds = {0, 0, 0, 1, 1, 1, 2, 60, 180};
        for (int i = 0; i < offsets.length; i++)
            check(GauntletReadout.remainingSeconds(now + offsets[i], now) == seconds[i], "recarga " + offsets[i]);
        System.out.println("Manopla: HUD, seis encaixes, até três Joias preparadas e expiração da recarga.");
    }
}
