import br.com.mineflux.core.HudViewport;

/** Viewport math only, not a client capture or font substitute. */
public final class HudViewportTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var regular=HudViewport.layout(640,360,2,140,172,84,640);
        check(!regular.compact()&&regular.scale()>.7,"layout normal mantém a tipografia");
        var small=HudViewport.layout(213,120,3,144,237,84,213);
        check(small.compact()&&small.scale()>.7&&small.compactWidth()>100,"janela baixa preserva o objetivo sem encolher pelo texto longo");
        for(int width:new int[]{126,260,480,900})for(int edge:new int[]{0,35,width/2,width-1}){
            var sidebar=HudViewport.layout(width,200,3,160,220,88,edge);
            check(sidebar.compact(),"placar desloca detalhes para o modo compacto");
            check(sidebar.compactWidth()==0||(6+sidebar.compactWidth())*sidebar.scale()<=edge-4.0,"coluna não invade o placar");
        }
        for(int w=30;w<=120;w+=2)for(int h=0;h<=100;h++){
            for(boolean active:new boolean[]{false,true}){
                var m=HudViewport.minimap(w,h,active);
                check(m.width()<=w&&m.height()<=h,"painel respeita margem e rodapé");
                if(active&&w>=44&&h>=16)check(m.header()==16,"não perde a identificação do destino");
                if(!active)check(m.header()==0&&(m.mapSize()==0||m.mapSize()>=40),"não apresenta rótulo sem destino");
                if(m.mapSize()>0)check(m.mapSize()>=40&&m.mapSize()<=56,"não espreme a planta a ponto de virar ruído");
            }
        }
        for(int bottom=0;bottom<220;bottom++){
            int rows=HudViewport.rightRows(12,bottom);
            check(rows>=0&&rows<=12&&(rows==0||35+rows*12<=bottom),"telemetria não encobre o hotbar");
        }
        System.out.printf("HUD: %d verificações de prioridade, reserva de placar e mapa compacto.%n",checks);
    }
}
