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
        // Entrar numa mina (inclusive Ferro) não muda manual[] nem concede a primeira Joia.
        int[] manual = new int[6];
        check(Infinity.next(manual,0)==-1,"Ferro não concede progresso de Poder");
        for(int mined:new int[]{0,1,39}){
            manual[0]=mined;
            int locked=Infinity.stage(manual);
            check(locked==0,"antes do selo");
            for(boolean armed:new boolean[]{false,true})for(boolean busy:new boolean[]{false,true})
                for(boolean twoHands:new boolean[]{false,true}){
                    check(!GauntletAppearance.shouldWear(locked,armed,busy,twoHands),
                            "dono sem Joia, mesmo com estado cosmético residual");
                    var observer=new GauntletAppearance(locked,armed,busy?Infinity.ALL:0,started);
                    check(!observer.wornAt(started,false,twoHands),"observador sem Joia não veste");
                    check(!observer.wornAt(started,busy,twoHands),"F5 sem Joia, mesmo na inserção");
                }
        }
        check(Infinity.next(manual,2)==0 && Infinity.accepts(0,39,"minecraft:"+Infinity.seal(0)),
                "selo da primeira Joia na terceira mina");
        manual[0]++;
        int first=Infinity.stage(manual);
        check(first==1 && Infinity.valid(Infinity.POWER,manual),"primeira Joia realmente conquistada");
        check(GauntletAppearance.shouldWear(first,true,false,false),"dono após primeiro desbloqueio");
        var unlocked=new GauntletAppearance(first,true,0,0);
        check(unlocked.wornAt(started,false,false),"observador vê a primeira Joia preparada");
        check(!unlocked.wornAt(started,false,true),"repouso não interfere na ferramenta bimanual");
        check(unlocked.wornAt(started,true,true),"primeira inserção confirmada tem prioridade no F5 do dono");
        var casting=new GauntletAppearance(first,false,Infinity.POWER,started);
        check(casting.wornAt(started,false,true),"gesto confirmado e temporário com as duas mãos");
        check(!casting.wornAt(started+ArsenalMotion.LENGTH,false,false),"sem Joia preparada após gesto");
        System.out.println("Manopla: estágios, gestos cosméticos isolados e expiração dos observadores.");
    }
}
