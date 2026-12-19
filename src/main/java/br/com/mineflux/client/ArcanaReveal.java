package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.ArcanaRevealOutcome;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import com.mojang.math.Axis;

/** Apresentação local de um resultado já decidido pelo servidor. Sem interação ou sorteio local. */
public final class ArcanaReveal {
    private static FluxCard card;
    private static boolean shadow;
    private static long started;
    private static ClientLevel world;
    private static CardAlbum before;
    private static ArcanaRevealOutcome outcome;

    public static void receive(FluxCard value,boolean dark) {
        card=value;
        shadow=dark;
        started=System.nanoTime();
        world=Minecraft.getInstance().level;
        before=CardWall.album();
        outcome=null;
    }

    static void albumUpdated(CardAlbum after){
        if(card==null||outcome!=null||world==null||world!=Minecraft.getInstance().level)return;
        // Reveal chega antes da sincronização do álbum. Não confunda a previsão do
        // pedestal com a cópia que o servidor de fato equipou ou guardou.
        outcome=ArcanaRevealOutcome.confirm(before,after,card);
        if(outcome!=null)before=null;
    }

    static void clear(){
        card=null;
        world=null;
        before=null;
        outcome=null;
    }

    public static void render(GuiGraphics g) {
        var mc=Minecraft.getInstance();
        if(card==null)return;
        double seconds=(System.nanoTime()-started)/1e9;
        double duration=card.rarity==6?3.4:2.6;
        if(mc.player==null||world==null||mc.level!=world||seconds<0||seconds>=duration){clear();return;}
        if(g.guiWidth()<150||g.guiHeight()<112)return;

        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        int color=shadow?0xFFE879F9:card.rarity==6?0xFF93F8F9:0xFFFFD773;
        int frameW=Math.min(252,g.guiWidth()-16), frameH=Math.min(242,g.guiHeight()-14);
        int frameLeft=-frameW/2, frameTop=-frameH/2;
        int h=Math.clamp(frameH-90,14,146),w=Math.round(h*106f/146);
        int artTop=frameTop+25;
        double flip=Math.min(1,seconds/.65);
        float scale=(float)Math.max(.035,Math.abs(Math.cos(Math.PI*flip)));
        g.pose().pushPose();
        g.pose().translate(x,y,500);
        FluxUi.frame(g,frameLeft,frameTop,frameW,frameH,color);
        for(int i=0;i<24;i++){
            double angle=seconds*.9+i*Math.PI/12;
            int px=(int)(Math.cos(angle)*(w/2.+10)),py=(int)(Math.sin(angle)*(h/2.+5))+artTop+h/2;
            g.fill(px,py,px+1,py+1,color);
            if(i%3==0)g.fill(px-1,py-1,px+1,py+1,color);
        }
        if(card.rarity==6) {
            for(int i=0;i<12;i++){
                double angle=seconds*2+i*Math.PI/6;
                int px=(int)(Math.cos(angle)*(w/2.+14)),py=(int)(Math.sin(angle)*(h/2.+6))+artTop+h/2;
                g.fill(px-1,py-1,px+2,py+2,color);
            }
        }
        g.pose().pushPose();
        g.pose().translate(0,artTop+h/2,0);
        g.pose().scale(scale,1,1);
        if(flip<.5){
            FluxUi.frame(g,-w/2,-h/2,w,h,color);
            if(w>=50)g.drawCenteredString(mc.font,"MINEFLUX",0,-4,color);
        }else{
            if(shadow)g.pose().mulPose(Axis.ZP.rotationDegrees(180));
            g.blit(MineFlux.id("textures/gui/cards/"+card.id()+".png"),-w/2,-h/2,w,h,0,0,128,176,128,176);
            g.renderOutline(-w/2,-h/2,w,h,color);
        }
        g.pose().popPose();
        if(flip>=.5)renderDetails(g,mc,fontWidth(frameW),frameTop,artTop+h+6,color);
        g.pose().popPose();
    }

    private static int fontWidth(int frameWidth){return frameWidth-18;}

    private static void renderDetails(GuiGraphics g,Minecraft mc,int width,int top,int footer,int color){
        var font=mc.font;
        fitted(g,font,ArcanaText.name(card),top+5,width,color);
        fitted(g,font,ArcanaText.rarity(card.rarity),top+15,width,0xFFD8CFE5);
        fitted(g,font,Component.translatable(shadow?"hud.mineflux.reveal.shadow":"hud.mineflux.reveal.light"),
                footer,width,color);
        Component status=outcome==null?result("syncing"):result(
                outcome.placement()==ArcanaRevealOutcome.Placement.EQUIPPED?"equipped":"collected",outcome.equippedCopies());
        fitted(g,font,status,footer+11,width,0xFFE8F4FF);

        Component effect=outcome==null?null:outcome.shadowPosition()>0?result("shadow_queue",outcome.shadowPosition())
                :outcome.equippedCopies()>0?ArcanaPreviewText.behavior(card):result("not_equipped");
        if(effect!=null){
            var rows=font.split(effect,width);
            for(int i=0;i<Math.min(rows.size(),2);i++)
                g.drawCenteredString(font,rows.get(i),0,footer+22+i*10,0xFFD8CFE5);
        }
        fitted(g,font,result("album",ClientSetup.CARD_INVENTORY_KEY.getTranslatedKeyMessage()),footer+44,width,0xFF91E6D0);
    }

    private static void fitted(GuiGraphics g,Font font,Component content,int y,int width,int color){
        String value=content.getString();
        if(font.width(value)>width)value=font.plainSubstrByWidth(value,width-font.width("…"))+"…";
        g.drawCenteredString(font,value,0,y,color);
    }

    private static Component result(String key,Object...args){
        return Component.translatable("hud.mineflux.reveal.result."+key,args);
    }

    private ArcanaReveal(){}
}
