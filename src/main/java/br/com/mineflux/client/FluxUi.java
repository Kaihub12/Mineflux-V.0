package br.com.mineflux.client;

import net.minecraft.client.gui.GuiGraphics;

/** Unified understated RPG UI; layouts and hit targets remain in their own screens. */
final class FluxUi {
    static void backdrop(GuiGraphics g,int w,int h){
        g.fillGradient(0,0,w,h,0xBA090D18,0xDB0C1020);
    }
    static void frame(GuiGraphics g,int x,int y,int w,int h,int accent){
        if(w<12||h<12)return;
        int r=x+w,b=y+h;
        g.fill(x+2,y+3,r+2,b+3,0x5503060D);
        g.fillGradient(x,y,r,b,0xF31A2639,0xF30C1423);
        g.renderOutline(x,y,w,h,0xFF47546A);
        g.fill(x+1,y+1,r-1,y+2,0x6E768DA4);
        int length=Math.min(26,w/4);
        g.fill(x+2,y+2,x+2+length,y+4,accent);
        g.fill(r-2-length,b-3,r-2,b-1,accent);
    }
    static void tile(GuiGraphics g,int x,int y,int w,int h,int accent){
        if(w<6||h<6)return;
        g.fillGradient(x,y,x+w,y+h,0xFF24344A,0xFF101D2E);
        g.renderOutline(x,y,w,h,0xFF394C63);
        g.fill(x+1,y+1,x+3,y+h-1,accent);
    }
    private FluxUi(){}
}
