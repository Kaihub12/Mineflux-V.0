package br.com.mineflux.client;

/** Geometria pura do Planejador. O modo compacto usa texto nativo, não uma grade reduzida. */
public record MinePlannerLayout(int width,int height,int left,int top,float scale,boolean compact) {
    private static final int WIDE_WIDTH=452,WIDE_HEIGHT=322;
    public record Box(int x,int y,int width,int height) {
        public boolean overlaps(Box b) {
            return x<b.x+b.width&&b.x<x+width&&y<b.y+b.height&&b.y<y+height;
        }
    }

    public static MinePlannerLayout at(int screenWidth,int screenHeight) {
        boolean compact=screenWidth<WIDE_WIDTH+12||screenHeight<WIDE_HEIGHT+12;
        int w=compact?Math.clamp(screenWidth-12,236,440):WIDE_WIDTH;
        int h=compact?Math.clamp(screenHeight-12,166,240):WIDE_HEIGHT;
        float scale=Math.max(.1F,Math.min(1F,Math.min((screenWidth-12F)/w,(screenHeight-12F)/h)));
        return new MinePlannerLayout(w,h,(screenWidth-Math.round(w*scale))/2,(screenHeight-Math.round(h*scale))/2,scale,compact);
    }

    public int px(int n){return Math.round(n*scale);}
    public int footerY(){return height-26;}
    public int briefingModeY(){return compact?32:47;}
    public int briefingTextY(){return compact?55:86;}
    public int briefingStep(){return compact?11:17;}
    public int briefingStatusY(){return footerY()-12;}
    public Box tile(int mine) {
        if(!compact)return new Box(12+216*(mine%2),49+53*(mine/2),211,47);
        int tabWidth=(width-33)/4;
        return new Box(12+(tabWidth+3)*(mine%4),38+19*(mine/4),tabWidth,16);
    }
    public Box selector(int mine){
        Box t=tile(mine);
        return compact?t:new Box(t.x+110,t.y+4,93,16);
    }
    public Box button(int slot) {
        // Fechar, Recibo, Amostra e ação principal.
        int available=width-33,w0=available*17/100,w1=available*22/100,w2=available*27/100;
        return switch(slot){
            case 0 -> new Box(12,footerY(),w0,18);
            case 1 -> new Box(15+w0,footerY(),w1,18);
            case 2 -> new Box(18+w0+w1,footerY(),w2,18);
            case 3 -> new Box(21+w0+w1+w2,footerY(),available-w0-w1-w2,18);
            case 4 -> new Box(12,footerY(),(width-30)/2,18);
            case 5 -> new Box(18+(width-30)/2,footerY(),(width-30)/2,18);
            case 6 -> new Box(12,briefingModeY(),(width-30)/2,18);
            case 7 -> new Box(18+(width-30)/2,briefingModeY(),(width-30)/2,18);
            default -> throw new IllegalArgumentException("Botão terminal inexistente");
        };
    }
}
