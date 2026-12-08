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
        boolean hot = isHoveredOrFocused();
        g.fill(getX(), getY(), getX() + width, getY() + height, hot ? 0xFF164E63 : 0xFF1E293B);
        g.renderOutline(getX(), getY(), width, height, hot ? 0xFF22D3EE : 0xFF475569);
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, active ? 0xFFF1F5F9 : 0xFF64748B);
    }
}
