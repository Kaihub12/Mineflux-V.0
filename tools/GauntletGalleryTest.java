import br.com.mineflux.core.GauntletGallery;

/** Testa geometria de foco real da tela J, em pixels lógicos. Não substitui captura, fonte nem leitor de tela. */
public final class GauntletGalleryTest {
    record Box(int x,int y,int w,int h) {
        boolean contains(Box b){return b.x>=x&&b.y>=y&&b.x+b.w<=x+w&&b.y+b.h<=y+h;}
        boolean touches(Box b){return x<=b.x+b.w&&x+w>=b.x&&y<=b.y+b.h&&y+h>=b.y;}
    }
    private static void check(boolean b,String what,int w,int h){
        if(!b)throw new AssertionError(what+" @ "+w+"x"+h);
    }
    private static void checkViewport(int w,int h){
        var g=GauntletGallery.at(w,h);
        var window=new Box(0,0,w,h);
        var panel=new Box(g.x(),g.y(),g.w(),g.h());
        var field=new Box(g.fieldX(),g.fieldY(),g.fieldW(),g.fieldH());
        var detail=new Box(g.detailX(),g.fieldY(),g.detailW(),g.fieldH());
        var footer=new Box(g.x(),g.footerY(),g.w(),g.y()+g.h()-g.footerY());
        var kernel=new Box(g.middleX()-3,g.middleY()-3,6,6);
        check(window.contains(panel)&&panel.contains(field)&&panel.contains(detail)&&panel.contains(footer),"região fora da janela",w,h);
        check(!field.touches(detail) && !field.touches(footer) && !detail.touches(footer),"painéis sobrepostos",w,h);
        for(boolean prestige:new boolean[]{false,true}){
            Box old=null;
            for(int i=0;i<g.footerSlots(prestige);i++){
                Box b=new Box(g.buttonX(i,prestige),g.buttonY(),g.buttonW(prestige),17);
                check(footer.contains(b) && b.w>=70,"rodapé cortado no perfil mínimo",w,h);
                if(old!=null)check(!b.touches(old),"técnica sobrepõe caminho/Prova/Concluir",w,h);
                old=b;
            }
        }
        Box[] hits=new Box[6];
        for(int i=0;i<6;i++){
            Box hit=new Box(g.nodeX(i)-g.nodeSize()/2,g.nodeY(i)-g.nodeSize()/2,g.nodeSize(),g.nodeSize());
            check(hit.w>=12&&hit.h>=12&&field.contains(hit),"encaixe sem área clicável",w,h);
            check(!hit.touches(kernel),"encaixe bloqueia o centro arrastável",w,h);
            for(int k=0;k<i;k++)check(!hits[k].touches(hit),"encaixes sobrepostos",w,h);
            hits[i]=hit;
        }
    }
    public static void main(String[] args){
        int tested=0;
        for(int w=320;w<=900;w+=11)for(int h=180;h<=520;h+=7){checkViewport(w,h);tested++;}
        int[][] real={{320,180},{426,240},{640,360},{854,480},{1280,720},{1066,360}};
        for(int[] wh:real)checkViewport(wh[0],wh[1]);
        System.out.printf("Tela J: seis alvos, técnica com/sem prestígio e inspeção central em %d tamanhos lógicos.%n",tested+real.length);
    }
}
