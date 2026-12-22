import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.GauntletAppearance;
import br.com.mineflux.core.Infinity;

/** Dois observados com fases/cargas independentes. Nunca é uma simulação de dois clientes NeoForge. */
public final class GauntletAppearanceTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        long started = 1_300L;
        for (int stage = 0; stage <= 6; stage++) {
            int available = (1 << stage) - 1;
            for (int gesture = 0; gesture <= 127; gesture++) {
                boolean allowed = (gesture & ~available) == 0 && (Integer.bitCount(gesture) <= 3 || gesture == Infinity.ALL);
                var p = new GauntletAppearance(stage, true, gesture, started);
                int expected = allowed ? gesture : 0;
                check(p.activeGesture(started - 1) == 0, "não renderizar um gesto futuro");
                check(p.activeGesture(started) == expected, "início: etapa=" + stage + ", gesto=" + gesture);
                check(p.activeGesture(started + ArsenalMotion.LENGTH - 1) == expected, "último tick");
                check(p.activeGesture(started + ArsenalMotion.LENGTH) == 0, "gesto expirado");
            }
        }
        // Reconstrução da idade de um cast quando o observador começa a acompanhar alguém depois.
        var caster = new GauntletAppearance(2, true, Infinity.SPACE, started);
        long trackedAt = started + 23, remoteClock = 7_500;
        var late = new GauntletAppearance(caster.stage(), caster.armed(), caster.activeGesture(trackedAt),
                remoteClock - caster.elapsed(trackedAt));
        for (int after = 0; after <= 32; after++) {
            check(caster.activeGesture(trackedAt + after) == late.activeGesture(remoteClock + after), "gesto não pode reiniciar");
            check(caster.elapsed(trackedAt + after) == late.elapsed(remoteClock + after), "idade cosmética divergente");
        }
        // Sobreposição de gestos não compartilha o estágio, a máscara nem o instante de início.
        var amber = new GauntletAppearance(1, true, Infinity.POWER, started);
        var blue = new GauntletAppearance(6, false, Infinity.ALL, started + 24);
        check(amber.activeGesture(started + 27) == Infinity.POWER && blue.activeGesture(started + 27) == Infinity.ALL,
                "gestos simultâneos em instantes diferentes");
        check(amber.activeGesture(started + 48) == 0 && blue.activeGesture(started + 48) == Infinity.ALL,
                "uma expiração não cancela a outra");
        check(new GauntletAppearance(0, false, 0, 0).visible(started, true, false),
                "primeira visita à mina mostra a estrutura vazia");
        check(!new GauntletAppearance(0, false, 0, 0).visible(started, false, false),
                "não inserir item fantasma no Nexus");
        check(!new GauntletAppearance(2, true, 0, 0).visible(started, true, true),
                "ferramenta bimanual ociosa preservada");
        System.out.println("Manopla: estágios, gestos cosméticos isolados e expiração dos observadores.");
    }
}
