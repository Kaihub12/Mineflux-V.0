package br.com.mineflux.client;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class RoundScreen extends Screen {
    private static final int W = 290;
    private static final int H = 220;
    private int left, top;

    RoundScreen() { super(text("title")); }

    static Component text(String key, Object... args) {
        return Component.translatable("round.mineflux." + key, args);
    }

    static String clock(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        var state = ClientHandlers.mining;
        var round = state.round();
        boolean hub = minecraft.level != null && minecraft.level.dimension().equals(HubManager.HUB);
        if (round.active()) {
            addButton(9, 144, 272, text("finish"), () -> send(ServerActions.FINISH), true);
        } else if (hub) {
            addButton(9, 144, 132, text(round.sold() ? "sold" : "sell"),
                    () -> transact(ServerActions.SELL), round.pending());
            addButton(149, 144, 132, state.tier() >= MiningConfig.MAX_TIER ? text("max_tier") :
                    text("upgrade", state.upgradeCost()), () -> transact(ServerActions.UPGRADE),
                    state.tier() < MiningConfig.MAX_TIER && ClientHandlers.coins >= state.upgradeCost());
            addButton(9, 168, 132, text("replay"), () -> transact(ServerActions.REPLAY),
                    round.exists() && !round.pending());
            addButton(149, 168, 132, text("portals"), () -> {
                send(HubLayout.Sector.PORTALS.ordinal());
                onClose();
            }, true);
        }
        if (hub && !round.active()) {
            addButton(9, 192, 132, Component.translatable("workshop.mineflux.title"), () -> {
                send(HubLayout.Sector.WORKSHOP.ordinal());
                onClose();
            }, true);
            addButton(149, 192, 132, Component.translatable("gui.done"), this::onClose, true);
        } else {
            addButton(9, 192, 272, Component.translatable("gui.done"), this::onClose, true);
        }
    }

    private void addButton(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + x, top + y, w, 20, name, b -> action.run());
        button.active = enabled;
        addRenderableWidget(button);
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    private void transact(int action) {
        var state = ClientHandlers.mining;
        PacketDistributor.sendToServer(new Network.RoundAction(action, state.round().id(), state.tier()));
    }

    void refresh() { rebuildWidgets(); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x80000000);
        g.fill(left, top, left + W, top + H, 0xF00F172A);
        g.renderOutline(left, top, W, H, 0xFF334155);
        g.fill(left, top + 22, left + W, top + 23, 0xFF22D3EE);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var state = ClientHandlers.mining;
        var round = state.round();
        var name = text(round.active() ? "bag" : round.exists() ? "results" : "title");
        g.drawCenteredString(font, name, width / 2, top + 8, 0xFF22D3EE);
        if (round.exists()) {
            var mine = Component.translatable("mine.mineflux." + Mine.byId(round.mine()).name().toLowerCase(Locale.ROOT));
            line(g, 29, text(round.active() ? "time" : "duration", mine, clock(round.active() ? state.secondsLeft() : round.duration())));
            if (!round.active()) line(g, 40, text("profit", round.payout()));
            else line(g, 40, text("capacity", round.used(), round.capacity()));
            line(g, 51, text("multipliers", multiplier(round.mineMultiplier()),
                    multiplier(round.equipmentMultiplier()), multiplier(round.totalMultiplier())));
        } else {
            line(g, 35, text("empty"));
            line(g, 48, text("price_list"));
        }
        line(g, 62, text("equipment", state.tier(), state.capacity(), ClientHandlers.coins));
        Gear gear = Gear.byId(round.toolId());
        if (gear != null) line(g, 73, text("tool", Component.translatable("item.mineflux." + gear.id), round.toolLevel()));
        if (round.exists()) {
            Component cards = Component.literal("Cartas ×" + multiplier(round.cardMultiplier()));
            g.drawString(font,cards,left+W-font.width(cards)-10,top+73,0xff75ebcf);
        }
        int i = 0;
        for (String item : Economy.PRICES.keySet()) {
            int x = left + 16 + i % 3 * 90;
            int y = top + 85 + i / 3 * 18;
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)));
            g.renderItem(icon, x, y);
            String count = round.exists() ? "×" + round.resources().getOrDefault(item, 0) : "$" + state.prices().get(item);
            g.drawString(font, count, x + 20, y + 4, 0xFFCBD5E1);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                g.renderTooltip(font, text("priced_item", icon.getHoverName(), state.prices().get(item)), mouseX, mouseY);
            }
            i++;
        }
    }

    private void line(GuiGraphics g, int y, Component content) {
        g.drawString(font, content, left + 10, top + y, 0xFFE2E8F0);
    }

    static String multiplier(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
