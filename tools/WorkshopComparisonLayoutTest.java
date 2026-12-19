import br.com.mineflux.core.WorkshopComparisonLayout;
import br.com.mineflux.core.WorkshopComparisonLayout.Control;
import static br.com.mineflux.core.WorkshopComparisonLayout.*;

public final class WorkshopComparisonLayoutTest {
    private static int checks;
    private static void check(boolean pass,String note){checks++;if(!pass)throw new AssertionError(note);}

    private static void checkSmall(int w,int h){
        var layout=fit(w,h);
        check(layout.compact(),"comparador deve paginar quando tabela não cabe");
        if(w>=236&&h>=168)check(layout.width()<=w-12&&layout.height()<=h-12,"tipografia pode ficar em tamanho nativo");
        int lastRight=0;
        for(var control:Control.values()){
            var button=layout.compactButton(control);
            check(button.x()>lastRight&&button.x()+button.width()<=layout.width()-8,"botão independente: "+control);
            check(button.height()==18&&button.y()+button.height()<=layout.height()-6,"altura e margem: "+control);
            check(button.width()>=49,"rótulo de botão tem a largura mínima");
            lastRight=button.x()+button.width();
        }
        check(layout.quoteTop()+11+9<=layout.compactButton(Control.BACK).y(),"preço e saldo não se sobrepõem à navegação");
        int metricRows=layout.metricRows();
        check(BODY_TOP+metricRows*METRIC_ROW<=layout.quoteTop(),"a última métrica não passa sobre o preço");
        int detailRows=layout.detailRows();
        check(BODY_TOP+detailRows*LINE<=layout.quoteTop(),"página de habilidade/requisitos não invade o rodapé");
        for(int measured:new int[]{1,3,10,19}){
            check((layout.metricPages(measured)-1)*metricRows<measured
                    &&layout.metricPages(measured)*metricRows>=measured,"nenhum ganho/perda some da paginação");
            check((layout.detailPages(measured)-1)*detailRows<measured
                    &&layout.detailPages(measured)*detailRows>=measured,"nenhum requisito/descrição some");
        }
    }

    public static void main(String[] args){
        var normal=fit(452,297);
        check(!normal.compact()&&normal.width()==440&&normal.height()==285,"layout amplo original");
        for(int[] size:new int[][]{{320,180},{256,144},{236,168},{451,300},{460,220},{856,160},{520,296}})
            checkSmall(size[0],size[1]);
        check(focus(Control.NEXT,true,false,true)==Control.PREVIOUS,"última página mantém foco na paginação");
        check(focus(Control.PREVIOUS,false,true,true)==Control.NEXT,"primeira página mantém foco na paginação");
        check(focus(Control.LEVEL,false,false,false)==Control.BACK,"nível indisponível não recebe foco");
        check(focus(Control.NEXT,false,false,true)==Control.BACK,"resize amplo restaura ação segura");
        check(focus(Control.LEVEL,true,true,true)==Control.LEVEL&&focus(Control.NEXT,true,true,true)==Control.NEXT,
                "sincronização preserva o controle lógico ativo");
        System.out.println("Oficina compacta: "+checks+" verificações de área, paginação e fallback de foco.");
    }
}
