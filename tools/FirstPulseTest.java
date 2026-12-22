import br.com.mineflux.core.FirstPulse;
import static br.com.mineflux.core.FirstPulse.Action.*;

public final class FirstPulseTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int level=1;level<=4;level++){
            var pulse=new FirstPulse();
            for(int i=0;i<8;i++){
                check(pulse.collect(level,false,false,true)==NONE);
                check(pulse.collect(level,true,true,true)==NONE);
            }
            for(int attempt=0;attempt<2;attempt++){
                check(pulse.collect(level,true,false,false)==NONE);
                check(pulse.collect(level,true,false,true)==NONE);
                check(pulse.collect(level,true,false,false)==DISCOVER);
                check(pulse.collect(level,true,false,false)==DISCOVER);
                pulse.marked();
            }
            pulse.completed();
            for(int i=0;i<8;i++)check(pulse.collect(level,true,false,true)==NONE);
            check(pulse.collect(5,true,false,true)==BASIC_PULSE);
        }
        for(int level=5;level<=100;level++){
            var pulse=new FirstPulse();
            check(pulse.collect(level,true,false,false)==NONE);
            check(pulse.collect(level,false,false,true)==(level<41?BASIC_PULSE:COMBINE));
        }
        System.out.println("Primeiro pulso: descoberta, veia, nova tentativa, limites e níveis 1 a 100.");
    }
}
