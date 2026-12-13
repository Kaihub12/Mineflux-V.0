package br.com.mineflux.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Botão plano no estilo do MineFlux. */
public class FluxButton extends Button {
    public FluxButton(int x, int y, int width, int height, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hot = active && isHoveredOrFocused();
        g.fill(getX(), getY(), getX() + width, getY() + height, hot ? 0xFF164E63 : 0xFF1E293B);
        g.renderOutline(getX(), getY(), width, height, hot ? 0xFF22D3EE : 0xFF475569);
        var font=Minecraft.getInstance().font;
        if(width<4||height<4)return;
        float scale=Math.min(1F,Math.min((width-4F)/Math.max(1,font.width(getMessage())),(height-3F)/9F));
        if(scale<=0)return;
        g.pose().pushPose();
        g.pose().translate(getX()+width/2F,getY()+height/2F,0);
        g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,getMessage(),0,-4,active?0xFFF1F5F9:0xFF94A3B8);
        g.pose().popPose();
    }
}
