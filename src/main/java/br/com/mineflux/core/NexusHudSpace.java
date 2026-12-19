package br.com.mineflux.core;

/** Native GUI pixels. One shared left rail; preserve the crosshair, sidebar and hotbar before extras. */
public final class NexusHudSpace {
    public static final int X=6, Y=6, LINE=11, PROGRESS_HEIGHT=23;
    public record Fit(int width,int height,int rows,int mapSize,boolean progress) {
        public int textWidth(){return Math.max(0,width-12-(mapSize==0?0:mapSize+8));}
    }

    public static Fit fit(int width,int height,int scoreboardEdge,int tutorialTop,
                          int requestedRows,boolean wantMap) {
        // Above the crosshair and to its left, even with a wide vanilla scoreboard.
        int w=Math.min(216,Math.min(width/2-7,scoreboardEdge-4)-X);
        int h=Math.min(Math.min(height/2-5,height-52),tutorialTop-3)-Y;
        if(w<54||h<LINE+7)return new Fit(0,0,0,0,false);
        int rows=Math.min(Math.clamp(requestedRows,1,4),(h-7)/LINE);
        int textHeight=7+rows*LINE;
        int map=wantMap&&w>=140&&h>=50?Math.min(56,Math.min(w-100,h-6)):0;
        int base=Math.max(textHeight,map==0?0:map+6);
        boolean progress=w>=118&&h-base>=PROGRESS_HEIGHT;
        return new Fit(w,base+(progress?PROGRESS_HEIGHT:0),rows,map,progress);
    }
    private NexusHudSpace(){}
}
