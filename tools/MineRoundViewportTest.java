import br.com.mineflux.core.MineRoundViewport;

/** Limites reais da coluna em pixels lógicos; não substitui o teste com cliente gráfico. */
public final class MineRoundViewportTest {
    static int checks;
    static void check(boolean value,String problem){if(!value)throw new AssertionError(problem);checks++;}
    public static void main(String[] args){
        for(int[] resolution : new int[][]{{640,360},{960,540},{1280,720},{1920,1080},{2560,1080}})
            for(int scale=1;scale<=6;scale++){
                int w=resolution[0]/scale,h=resolution[1]/scale;
                for(int edge : new int[]{0,10,30,72,w/3,w/2,w}){
                    var rail=MineRoundViewport.fit(w,h,edge);
                    if(!rail.visible())continue;
                    check(rail.width()+MineRoundViewport.PAD<=edge-MineRoundViewport.PAD,"placar invadido");
                    check(rail.width()+MineRoundViewport.PAD<=w/2-10,"retícula invadida");
                    check(rail.safeBottom()<=h-54,"hotbar invadida");
                    for(int top=0;top<=rail.safeBottom()+14;top++){
                        int count=rail.arcanaRows(top,rail.safeBottom());
                        check(count>=0&&count<=3,"número de linhas do Arcano");
                        check(count==0||top+14+10*(count-1)<=rail.safeBottom(),"carta fora do limite vertical");
                    }
                }
            }
        var normal=MineRoundViewport.fit(426,240,426);
        check(normal.visible()&&normal.width()==196&&normal.extractionRows()>=3,"720p escala 3");
        check(!MineRoundViewport.fit(320,180,59).visible(),"placar largo demais");
        check(!MineRoundViewport.fit(320,80,320).visible(),"não invade hotbar de viewport curta");
        check(MineRoundViewport.gauge(7,0,120)==0,"capacidade inválida");
        check(MineRoundViewport.gauge(5,10,120)==60,"mochila pela metade");
        check(MineRoundViewport.gauge(Integer.MAX_VALUE,21,190)==190,"barra não ultrapassa largura");
        check(MineRoundViewport.gauge(-1,21,190)==0,"barra não negativa");
        System.out.printf("Coluna de expedição: %d verificações de geometria e medidores.%n",checks);
    }
}
