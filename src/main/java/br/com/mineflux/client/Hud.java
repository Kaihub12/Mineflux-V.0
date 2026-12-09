package br.com.mineflux.client;

import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class Hud {
    private record Line(Component text, int color) {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.getDebugOverlay().showDebugScreen()) return;
        boolean mining = mc.level.dimension() == MineManager.MINES;
        if (!mining && mc.level.dimension() != HubManager.HUB) return;

        var state = ClientHandlers.mining;
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(Component.literal("MINEFLUX"), 0xFF22D3EE));
        String place = mining
                ? "mine.mineflux." + MineLayout.Mine.byId(state == null ? 0 : state.round().mine()).name().toLowerCase(Locale.ROOT)
                : "sector.mineflux." + HubLayout.Sector.at(mc.player.getX(), mc.player.getZ()).name().toLowerCase(Locale.ROOT);
        lines.add(new Line(Component.translatable(place), 0xFFCBD5E1));
        lines.add(new Line(Component.translatable("hud.mineflux.coins", Economy.abbreviated(ClientHandlers.coins)), 0xFFFACC15));

        if (mining && state != null && state.round().active()) {
            var round = state.round();
            int s = state.secondsLeft();
            lines.add(new Line(Component.translatable("hud.mineflux.round", RoundScreen.clock(s)),
                    s <= 10 ? 0xFFF87171 : 0xFF4ADE80));
            lines.add(new Line(RoundScreen.text("capacity", round.used(), round.capacity()),
                    round.used() >= round.capacity() ? 0xFFF87171 : 0xFFCBD5E1));
            lines.add(new Line(Component.translatable("hud.mineflux.reset", RoundScreen.clock(state.resetLeft())),
                    0xFF94A3B8));
            lines.add(new Line(Component.translatable("hud.mineflux.multiplier",
                    RoundScreen.multiplier(round.totalMultiplier())), 0xFFA78BFA));
            if(!round.activeSynergy().isEmpty())lines.add(new Line(Component.translatable("hud.mineflux.synergy",
                    Component.translatable("synergy.mineflux."+round.activeSynergy()+".name")),0xFF67E8F9));
            Component bonus = formatDeckBonus(state.deckBonus());
            if (bonus != null) lines.add(new Line(bonus, 0xFFA6C8DC));
        } else if (!mining && state != null && state.round().pending()) {
            lines.add(new Line(Component.translatable("hud.mineflux.pending", state.round().payout()), 0xFF75F0D7));
        }

        int maxWidth = 0;
        for (Line line : lines) maxWidth = Math.max(maxWidth, mc.font.width(line.text()));
        var progress = Component.translatable("hud.mineflux.level", ClientHandlers.level,
                Economy.abbreviated(ClientHandlers.experience), Economy.abbreviated(ClientHandlers.nextExperience),
                ClientHandlers.skillPoints);
        int w = Math.max(maxWidth + 16, mc.font.width(progress) + 10);
        float scale = Math.min(0.85F, (float) (2.5 / mc.getWindow().getGuiScale()));
        scale = Math.min(scale, (g.guiWidth() - 12F) / w);
        g.pose().pushPose();
        g.pose().translate(6, 6, 0);
        g.pose().scale(scale, scale, 1);
        int x = 0, y = 0;

        int h = 10 + lines.size() * 12;
        g.fill(x, y, x + w, y + h, 0xD0101418);
        g.fill(x, y, x + 2, y + h, 0xFF22D3EE);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            g.drawString(mc.font, line.text(), x + 8, y + 6 + i * 12, line.color());
        }
        int barY=y+h+4;
        int barW = w;
        g.fill(x,barY,x+barW,barY+18,0xD0101418);
        g.fill(x,barY+14,x+barW,barY+18,0xFF334155);
        double fraction=Math.clamp(ClientHandlers.experience/(double)Math.max(1,ClientHandlers.nextExperience),0,1);
        g.fill(x,barY+14,x+(int)Math.round(barW*fraction),barY+18,0xFF22D3EE);
        g.drawString(mc.font,progress,x+5,barY+3,0xFFE2E8F0);
        g.pose().popPose();
        if (mc.screen == null && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() instanceof br.com.mineflux.entity.HubNpc) {
            g.drawCenteredString(mc.font, Component.translatable("npc.mineflux.interact",
                    mc.options.keyUse.getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() / 2 + 13, 0xFFF5E9D5);
        } else if (mc.screen == null && CardWall.choosing()
                && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) {
            var pos = hit.getBlockPos();
            if (HubLayout.cardWallSlot(pos.getX(), pos.getY(), pos.getZ()) >= 0) {
                g.drawCenteredString(mc.font, Component.translatable("wall.mineflux.choose",
                        mc.options.keyUse.getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() / 2 + 13, 0xFFF5E9D5);
            }
        }
    }

    private static Component formatDeckBonus(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        int sep = raw.indexOf('|');
        if (sep > 0) {
            FluxCard card = FluxCard.byId(raw.substring(0, sep));
            String factor = raw.substring(sep + 1);
            if (card != null) {
                return Component.translatable("card.mineflux.kind." + card.kind.name().toLowerCase(Locale.ROOT),
                        card.title, factor);
            }
        }
        return Component.literal(raw);
    }

    private Hud() {}
}
