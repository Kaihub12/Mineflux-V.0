import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.GauntletCast;
import br.com.mineflux.core.Infinity;
import static br.com.mineflux.core.Infinity.*;

/** Nenhum Minecraft simulado: contrato de relógio entre resolução usada pelo serviço e rig usado pelo render. */
public final class ConfirmedGestureTest {
    private static void need(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        int withImpact=0,adjusted=0;
        for(int selected=1;selected<=ALL;selected++){
            boolean snap=selected==ALL;
            if(!snap && Integer.bitCount(selected)>3)continue; // Todas as seleções legítimas da 0.48.
            for(int spent:new int[]{0,SPACE,TIME,SPACE|TIME}){
                GauntletCast cast=new GauntletCast(selected,spent);
                int active=0,expectedGesture=0,gems=0;
                for(int bit:new int[]{POWER,SPACE,REALITY,SOUL,TIME,MIND})
                    if((selected&bit)!=0 && (spent&bit)==0){active|=bit;gems++;}
                if(gems!=0)expectedGesture=snap?ALL:active;
                String where=selected+"/"+spent;
                need(cast.effects()==active && cast.gesture()==expectedGesture,"máscara confirmada "+where);
                if((active&POWER)==0){need(cast.impactTicks()==0,"onda indevida "+where);continue;}
                // Tempos de impacto acordados na animação, não derivados do método de produção.
                int expectedTick=snap?18:switch(gems){case 1->12;case 2->6;case 3->4;default->throw new AssertionError(where);};
                need(cast.impactTicks()==expectedTick,"instante de impacto "+where);
                need(ArsenalMotion.gesture(cast.gesture(),expectedTick)==(snap?ALL:POWER),"gesto visível "+where);
                if(cast.impactTicks()!=Infinity.travelTicks(selected))adjusted++;
                withImpact++;
            }
        }
        need(withImpact==68 && adjusted==19,"cobertura das combinações com onda");
        System.out.println("68 relógios de impacto/Estalo; 19 casos de seleção parcialmente gasta sincronizados.");
    }
}
