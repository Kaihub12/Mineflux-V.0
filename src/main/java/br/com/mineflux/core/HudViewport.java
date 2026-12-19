package br.com.mineflux.core;

/** Decisões de espaço em pixels de GUI; nenhum texto é reduzido para salvar elementos decorativos. */
public final class HudViewport {
    public record Layout(float scale,boolean compact,int width,int height,int compactWidth) {}
    public record MapFit(int width,int mapSize,int header) {
        public int height(){return header+(mapSize==0?0:mapSize+8);}
    }
    private HudViewport(){}

    public static Layout layout(int width,int height,double guiScale,int left,int right,int badge,int sidebarLeft){
        float preferred=(float)Math.min(.76,2.38/Math.max(1,guiScale));
        float fit=Math.min(preferred,Math.max(1,width-12f)/(2*Math.max(left,right)+badge+12));
        boolean scoreboard=sidebarLeft<width;
        boolean compact=scoreboard||height<130||fit<preferred*.72f;
        float scale=compact?preferred:fit;
        int logicalWidth=(int)(width/scale),logicalHeight=(int)(height/scale);
        // Reserve a faixa real do placar, até quando ele ocupa mais da metade.
        int leftLimit=scoreboard?(int)Math.floor((sidebarLeft-4)/scale):logicalWidth-6;
        int compactWidth=Math.max(0,Math.min(206,Math.min(leftLimit-6,logicalWidth*2/3-12)));
        return new Layout(scale,compact,logicalWidth,logicalHeight,compactWidth);
    }

    public static MapFit minimap(int columnWidth,int height,boolean active){
        int width=Math.min(active?86:68,columnWidth), header=active?16:0;
        if(width<(active?44:52)||height<header)return new MapFit(0,0,0);
        int size=Math.min(56,Math.min(width-12,height-header-8));
        // O nome do objetivo vale mais que uma planta cortada ou microscópica.
        if(size<40)return active?new MapFit(width,0,header):new MapFit(0,0,0);
        return new MapFit(width,size,header);
    }

    public static int rightRows(int count,int safeBottom){
        return Math.clamp((Math.max(0,safeBottom)-35)/12,0,Math.max(0,count));
    }
}
