package br.com.mineflux.client;
import net.minecraft.client.gui.GuiGraphics;
/** Shared visual language: dark glass, metallic corners and arcane light. */
final class FluxUi {
    static void backdrop(GuiGraphics g,int w,int h){
        g.fillGradient(0,0,w,h,0xCC090D1A,0xDD170D27);
        for(int i=0;i<8;i++){int y=h*i/8;g.fill(0,y,w,y+1,0x0922C7D9);}
    }
    static void frame(GuiGraphics g,int x,int y,int w,int h,int accent){
        if(w<12||h<12)return;
        int r=x+w,b=y+h;
        g.fill(x+3,y+3,r+3,b+3,0x66040812);
        g.fillGradient(x,y,r,b,0xFA1D2338,0xFA0B101E);
        g.renderOutline(x,y,w,h,0xFF7D6040);
        g.renderOutline(x+1,y+1,w-2,h-2,0xFFB99A5B);
        g.renderOutline(x+2,y+2,w-4,h-4,0xFF252B43);
        g.fillGradient(x+4,y+4,r-4,y+Math.min(20,h-4),0xB62F3654,0x06232D46);
        int k=Math.min(14,Math.min(w/4,h/2));
        for(int cx:new int[]{x,r-k}){g.fill(cx,y,cx+k,y+2,accent);g.fill(cx,b-2,cx+k,b,accent);}
        g.fill(x,y,x+2,y+k,accent);g.fill(r-2,y,r,y+k,accent);
        g.fill(x,b-k,x+2,b,accent);g.fill(r-2,b-k,r,b,accent);
        g.fill(x+w/2-6,y,x+w/2+6,y+1,accent);
        // Faceted metallic corners, sized for small HUD panels as well as full menus.
        for(int dx=0;dx<k;dx++){
            int d=Math.min(3,dx);
            g.fill(x+dx,y+d,x+dx+1,y+d+1,0xFFE7BC73);
            g.fill(r-dx-1,y+d,r-dx,y+d+1,0xFFE7BC73);
            g.fill(x+dx,b-d-1,x+dx+1,b-d,0xFF9E7448);
            g.fill(r-dx-1,b-d-1,r-dx,b-d,0xFF9E7448);
        }
    }
    static void tile(GuiGraphics g,int x,int y,int w,int h,int accent){
        g.fillGradient(x,y,x+w,y+h,0xFF26324A,0xFF11192A);
        g.renderOutline(x,y,w,h,0xFF3D4C64);
        g.fill(x,y,x+3,y+h,accent);
        g.fill(x+3,y,x+w,y+1,0xFF53607C);
        g.fill(x+w-5,y+h-5,x+w-2,y+h-2,accent);
        g.fill(x+w-9,y+h-2,x+w-2,y+h-1,0xFF8E774D);
    }
    private FluxUi(){}
}
