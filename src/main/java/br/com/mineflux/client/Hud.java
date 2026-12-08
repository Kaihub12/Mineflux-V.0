package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.hub.HubManager;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class Hud {
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.getDebugOverlay().showDebugScreen()) return;
        boolean mining = mc.level.dimension() == MineManager.MINES;
        if (!mining && mc.level.dimension() != HubManager.HUB) return;
        int x = 6, y = 6, w = 155;
        var state = ClientHandlers.mining;
        int h = mining ? (state != null && !state.deckBonus().isEmpty() ? 117 : 105) : 46;
        g.fill(x, y, x + w, y + h, 0xD0101418);
        g.fill(x, y, x + 2, y + h, 0xFF22D3EE);
        g.drawString(mc.font, "MINEFLUX", x + 8, y + 6, 0xFF22D3EE);
        String place = mining
                ? "mine.mineflux." + MineLayout.Mine.byId(state == null ? 0 : state.round().mine()).name().toLowerCase(Locale.ROOT)
                : "sector.mineflux." + HubLayout.Sector.at(mc.player.getX(), mc.player.getZ()).name().toLowerCase(Locale.ROOT);
        g.drawString(mc.font, Component.translatable(place), x + 8, y + 18, 0xFFCBD5E1);
        g.drawString(mc.font, Component.translatable("hud.mineflux.coins", ClientHandlers.coins), x + 8, y + 30, 0xFFFACC15);
        if (mining && state != null && state.round().active()) {
            var round = state.round();
            g.drawString(mc.font,"Cartas ×"+RoundScreen.multiplier(round.cardMultiplier()),x+8,y+90,0xff78eed4);
            g.drawString(mc.font,state.deckBonus(),x+8,y+102,0xffa6c8dc);
            int s = state.secondsLeft();
            g.drawString(mc.font, Component.translatable("hud.mineflux.round", RoundScreen.clock(s)),
                    x + 8, y + 42, s <= 10 ? 0xFFF87171 : 0xFF4ADE80);
            g.drawString(mc.font, RoundScreen.text("capacity", round.used(), round.capacity()),
                    x + 8, y + 54, round.used() >= round.capacity() ? 0xFFF87171 : 0xFFCBD5E1);
            g.drawString(mc.font, Component.translatable("hud.mineflux.reset", RoundScreen.clock(state.resetLeft())),
                    x + 8, y + 66, 0xFF94A3B8);
            g.drawString(mc.font, Component.translatable("hud.mineflux.multiplier",
                    RoundScreen.multiplier(round.totalMultiplier())), x + 8, y + 78, 0xFFA78BFA);
        }
    }

    private Hud() {}
}
