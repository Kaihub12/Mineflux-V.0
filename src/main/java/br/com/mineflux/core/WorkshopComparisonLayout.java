package br.com.mineflux.core;

/** Dimensões lógicas do comparador; janelas pequenas paginam em vez de espremer a tabela inteira. */
public record WorkshopComparisonLayout(boolean compact, int width, int height) {
    public static final int REGULAR_WIDTH=440, REGULAR_HEIGHT=285;
    public static final int BODY_TOP=65, METRIC_ROW=18, LINE=11;

    public enum Control { BACK, PREVIOUS, NEXT, LEVEL }
    public record Rect(int x,int y,int width,int height) {}

    public static WorkshopComparisonLayout fit(int screenWidth,int screenHeight){
        int width=screenWidth-12, height=screenHeight-12;
        if(width>=REGULAR_WIDTH && height>=REGULAR_HEIGHT)
            return new WorkshopComparisonLayout(false,REGULAR_WIDTH,REGULAR_HEIGHT);
        // Mantém tamanho de texto nativo em 236×168 ou maior. Abaixo disso usa a
        // escala já suportada pelo jogo, mas apenas em cima desta planta compacta.
        return new WorkshopComparisonLayout(true,Math.clamp(width,224,350),Math.clamp(height,156,265));
    }

    public int quoteTop(){return height-49;}
    public int metricRows(){return Math.max(1,(quoteTop()-BODY_TOP)/METRIC_ROW);}
    public int detailRows(){return Math.max(1,(quoteTop()-BODY_TOP)/LINE);}
    public int metricPages(int rows){return pages(rows,metricRows());}
    public int detailPages(int rows){return pages(rows,detailRows());}
    private static int pages(int rows,int capacity){return Math.max(1,(rows+capacity-1)/capacity);}

    public Rect compactButton(Control control){
        int inside=width-16, usable=inside-12;
        int step=usable/4;
        int index=control.ordinal();
        return new Rect(8+index*(step+4),height-24,index==3?usable-3*step:step,18);
    }

    /** O próximo/ anterior nunca perde foco para um botão de ação inesperado ao chegar no limite. */
    public static Control focus(Control requested,boolean previous,boolean next,boolean level){
        return switch(requested){
            case PREVIOUS -> previous?Control.PREVIOUS:next?Control.NEXT:Control.BACK;
            case NEXT -> next?Control.NEXT:previous?Control.PREVIOUS:Control.BACK;
            case LEVEL -> level?Control.LEVEL:Control.BACK;
            case BACK -> Control.BACK;
        };
    }
}
