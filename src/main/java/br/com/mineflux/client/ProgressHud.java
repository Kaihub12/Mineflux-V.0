package br.com.mineflux.client;

import br.com.mineflux.core.ProgressStrip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Régua de progresso sobre o cartão do Nexus. O detalhe numérico fica na árvore de talentos. */
final class ProgressHud {
    private static int lastLevel=-1,lastPoints=-1,lastPercent=-1;
    private static Component levelText,pointsText,xpText;

    private ProgressHud() {}

    private static void refresh(){
        int level=ClientHandlers.level,points=ClientHandlers.skillPoints,
            pct=ProgressStrip.percent(ClientHandlers.experience,ClientHandlers.nextExperience);
        if(level!=lastLevel){levelText=Component.translatable("hud.mineflux.progress.level",level);lastLevel=level;}
        if(points!=lastPoints){
            pointsText=points>0?Component.translatable("hud.mineflux.progress.points",points):Component.empty();
            lastPoints=points;
        }
        if(pct!=lastPercent){xpText=Component.translatable("hud.mineflux.progress.xp",pct);lastPercent=pct;}
    }

    static int width(Font font){
        refresh();
        return ProgressStrip.desired(font.width(levelText),font.width(pointsText),font.width(xpText));
    }

    /** Coordenadas absolutas no painel do chamador. Nunca pinta fora dos 23 px de altura ou da largura entregue. */
    static void draw(GuiGraphics g,Font font,int x,int y,int width){
        int left=x+ProgressStrip.PAD,right=x+width-ProgressStrip.PAD,inner=right-left;
        if(inner<=0)return;
        refresh();
        int lw=font.width(levelText),pw=font.width(pointsText),xw=font.width(xpText);
        var labels=ProgressStrip.labels(width,lw,pw,xw);
        if(lw<=labels.levelLimit())g.drawString(font,levelText,left,y+3,0xFFE5EBF0,false);
        else{
            String clipped=font.plainSubstrByWidth(levelText.getString(),labels.levelLimit());
            if(!clipped.isEmpty())g.drawString(font,clipped,left,y+3,0xFFE5EBF0,false);
        }
        if(labels.showPoints())g.drawString(font,pointsText,left+lw+ProgressStrip.GAP,y+3,0xFFFFD58B,false);
        if(labels.showXp())g.drawString(font,xpText,right-xw,y+3,0xFFAFC4D1,false);
        int fill=ProgressStrip.fill(ClientHandlers.experience,ClientHandlers.nextExperience,inner);
        g.fill(left,y+15,right,y+18,0xFF354454);
        if(fill>0)g.fill(left,y+15,left+fill,y+18,0xFF8CD8CE);
    }
}
