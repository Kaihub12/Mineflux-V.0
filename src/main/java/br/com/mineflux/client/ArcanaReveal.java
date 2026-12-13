package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.FluxCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.mojang.math.Axis;

/** Apresentação local de um resultado já decidido pelo servidor. Sem interação ou sorteio local. */
public final class ArcanaReveal {
    private static FluxCard card;
    private static boolean shadow;
    private static long started;
    public static void receive(FluxCard value,boolean dark) {
        card=value;shadow=dark;started=System.nanoTime();
    }
    public static void render(GuiGraphics g) {
        var mc=Minecraft.getInstance();
        if(card==null||mc.player==null)return;
        double seconds=(System.nanoTime()-started)/1e9;
        double duration=card.rarity==6?3.4:2.6;
        if(seconds<0||seconds>=duration){card=null;return;}
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        int color=shadow?0xFFE879F9:card.rarity==6?0xFF93F8F9:0xFFFFD773;
        int w=106,h=146;
        double flip=Math.min(1,seconds/.65);
        float scale=(float)Math.max(.035,Math.abs(Math.cos(Math.PI*flip)));
        g.pose().pushPose();
        g.pose().translate(x,y,500);
        FluxUi.frame(g,-94,-100,188,203,color);
        int arcColor=0xFF000000 | (int)((color & 0xFFFFFF));
        for(int i=0;i<24;i++){
            double angle=seconds*.9+i*Math.PI/12;
            int px=(int)(Math.cos(angle)*85),py=(int)(Math.sin(angle)*86);
            g.fill(px,py,px+1,py+1,arcColor);
            if(i%3==0)g.fill(px-1,py-1,px+2,py+2,arcColor);
        }
        if(card.rarity==6) {
            for(int i=0;i<12;i++){
                double angle=seconds*2+i*Math.PI/6;
                int px=(int)(Math.cos(angle)*85),py=(int)(Math.sin(angle)*88);
                g.fill(px-1,py-1,px+2,py+2,color);
            }
        }
        g.pose().pushPose();
        g.pose().translate(0,-7,0);
        g.pose().scale(scale,1,1);
        if(flip<.5){
            FluxUi.frame(g,-w/2,-h/2,w,h,color);
            for(int a=-22;a<=22;a++){
                int b=22-Math.abs(a);
                g.fill(a,-b-17,a+1,-b-16,color);
                g.fill(a,b+17,a+1,b+18,color);
            }
            g.drawCenteredString(mc.font,"MINEFLUX",0,-4,color);
        }else{
            if(shadow)g.pose().mulPose(Axis.ZP.rotationDegrees(180));
            g.blit(MineFlux.id("textures/gui/cards/"+card.id()+".png"),-w/2,-h/2,w,h,0,0,128,176,128,176);
            g.renderOutline(-w/2,-h/2,w,h,color);
        }
        g.pose().popPose();
        if(flip>=.5){
            g.drawCenteredString(mc.font,card.title,0,-91,color);
            g.drawCenteredString(mc.font,Component.translatable(shadow?"hud.mineflux.reveal.shadow":"hud.mineflux.reveal.light"),0,77,color);
            g.drawCenteredString(mc.font,FluxCard.RARITIES[card.rarity],0,89,0xFFD8CFE5);
        }
        g.pose().popPose();
    }
    private ArcanaReveal(){}
}
