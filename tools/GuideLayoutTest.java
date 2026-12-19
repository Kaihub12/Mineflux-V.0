import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.GuideLayout.Rect;
import java.util.ArrayList;
import java.util.List;

/** Testa os retângulos que viram tanto hitbox quanto desenho no Guia, sem afirmar validação visual. */
public final class GuideLayoutTest {
    private static int checks;

    public static void main(String[] args){
        for(int width:new int[]{128,140,156,184,228,241,242,280,321,322,430,640}){
            for(int height:new int[]{90,94,101,109,116,117,128,145,192,248,320}){
                for(boolean prepare:new boolean[]{false,true})for(boolean action:new boolean[]{false,true})
                    help(width,height,prepare,action);
                menu(width,height);
            }
        }
        check(GuideLayout.pages(0,8)==1,"vazio ainda tem página");
        check(GuideLayout.pages(16,8)==2&&GuideLayout.pages(17,8)==3,"múltiplo exato não cria página fantasma");
        check(GuideLayout.page(-1,17,8)==0&&GuideLayout.page(99,17,8)==2,"teclas saturam no começo e fim");
        check(GuideLayout.menu(160,108).slots()<12&&GuideLayout.menu(440,250).slots()>=12,
                "janela pequena pagina; janela maior mostra todos os atalhos");
        System.out.println("Guia: " + checks + " verificações de reflow, páginas e áreas de interação.");
    }

    private static void help(int w,int h,boolean prepare,boolean action){
        var help=GuideLayout.help(w,h,prepare,action);
        var frame=help.frame();
        var footer=help.footer();
        var controls=new ArrayList<>(List.of(help.tab(0),help.tab(1),footer.next(),footer.previous(),footer.done()));
        for(int i=0;i<help.auxiliaryCount();i++)controls.add(help.auxiliary(i));
        if(footer.action()!=null)controls.add(footer.action());
        check(controls.size()==5+(prepare?3:0)+(action?1:0),"janela compacta não esconde ação ou preparo");
        check(help.pageSize()>=1,"pelo menos uma linha real por página");
        var text=new Rect(help.textX(),help.textY(),help.textWidth(),(help.pageSize()-1)*GuideLayout.LINE_HEIGHT+9);
        controls.add(text);
        bounds(frame,controls,w,h);
        if(footer.action()!=null)check(footer.action().x()>footer.counterX(),"há espaço do marcador de página antes de uma ação");
    }

    private static void menu(int w,int h){
        var menu=GuideLayout.menu(w,h);
        var footer=menu.footer();
        var frame=menu.frame();
        var controls=new ArrayList<>(List.of(footer.previous(),footer.next(),footer.done()));
        for(int i=0;i<menu.slots();i++)controls.add(menu.item(i));
        controls.add(new Rect(frame.x()+8,menu.routesY(),frame.width()-16,(menu.routesLines()-1)*GuideLayout.LINE_HEIGHT+9));
        bounds(frame,controls,w,h);
        check(menu.slots()>=2,"sempre mantém um par de controles selecionáveis");
        int visible=0,total=12;
        for(int i=0;i<GuideLayout.pages(total,menu.slots());i++)visible+=Math.min(menu.slots(),total-i*menu.slots());
        check(visible==total,"paginar não perde opção do Guia no Nexus");
    }

    private static void bounds(Rect frame,List<Rect> controls,int w,int h){
        check(frame.x()>=0&&frame.y()>=0&&frame.right()<=w&&frame.bottom()<=h,"painel dentro da janela");
        for(int i=0;i<controls.size();i++){
            var a=controls.get(i);
            check(a.width()>0&&a.height()>0&&a.x()>=frame.x()&&a.y()>=frame.y()
                    &&a.right()<=frame.right()&&a.bottom()<=frame.bottom(),"controle ou linha fora do painel: "+frame+": "+a);
            for(int j=0;j<i;j++){
                var b=controls.get(j);
                check(a.right()<=b.x()||b.right()<=a.x()||a.bottom()<=b.y()||b.bottom()<=a.y(),"sobreposição: "+frame+": "+a+" / "+b);
            }
        }
    }

    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);checks++;}
}
