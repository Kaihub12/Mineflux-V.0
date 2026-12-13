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
    private static final int W = 304;
    private static final int H = 242;
    private int left, top;
    private float uiScale=1F;
    private int sx(int n){return Math.round(n*uiScale);}

    RoundScreen() { super(text("title")); }

    static Component text(String key, Object... args) {
        return Component.translatable("round.mineflux." + key, args);
    }

    static String clock(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    protected void init() {
        uiScale=Math.max(.1F,Math.min(1F,Math.min((width-12F)/W,(height-12F)/H)));
        left=(width-sx(W))/2;top=(height-sx(H))/2;
        var state = ClientHandlers.mining;
        if(state==null){addButton(10,210,284,Component.translatable("gui.done"),this::onClose,true);return;}
        var round = state.round();
        boolean hub = minecraft.level != null && minecraft.level.dimension().equals(HubManager.HUB);
        if (round.active()) {
            addButton(10, 162, 284, text("finish"), () -> send(ServerActions.FINISH), true);
        } else if (hub) {
            addButton(10, 162, 138, text(round.sold() ? "sold" : "sell"),
                    () -> transact(ServerActions.SELL), round.pending());
            addButton(156, 162, 138, state.tier() >= MiningConfig.MAX_TIER ? text("max_tier") :
                    text("upgrade", Economy.abbreviated(state.upgradeCost())), () -> transact(ServerActions.UPGRADE),
                    state.tier() < MiningConfig.MAX_TIER && ClientHandlers.coins >= state.upgradeCost());
            addButton(10, 186, 138, text("replay"), () -> transact(ServerActions.REPLAY),
                    round.exists() && !round.pending());
            addButton(156, 186, 138, text("portals"), () -> {
                send(HubLayout.Sector.PORTALS.ordinal());
                onClose();
            }, true);
        }
        if (hub && !round.active()) {
            addButton(10, 210, 138, Component.translatable("workshop.mineflux.title"), () -> {
                send(HubLayout.Sector.WORKSHOP.ordinal());
                onClose();
            }, true);
            addButton(156, 210, 138, Component.translatable("gui.done"), this::onClose, true);
        } else {
            addButton(10, 210, 284, Component.translatable("gui.done"), this::onClose, true);
        }
    }

    private void addButton(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left+sx(x),top+sx(y),sx(w),Math.max(1,sx(20)), name, b -> action.run());
        button.active = enabled;
        addRenderableWidget(button);
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    private void transact(int action) {
        var state = ClientHandlers.mining;
        if(state!=null)PacketDistributor.sendToServer(new Network.RoundAction(action, state.round().id(), state.tier()));
    }

    void refresh() { rebuildWidgets(); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        var state=ClientHandlers.mining;
        int accent=state==null?0xFF55E8E4:br.com.mineflux.core.MineTheme.of(Mine.byId(state.round().mine())).color;
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        FluxUi.frame(g,left,top,W,H,accent);
        g.fill(left, top + 22, left + W, top + 23, 0xFF22D3EE);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var state = ClientHandlers.mining;
        if(state==null)return;
        int physicalX=mouseX,physicalY=mouseY;
        mouseX=(int)(left+(mouseX-left)/uiScale);mouseY=(int)(top+(mouseY-top)/uiScale);
        Component hovered=null;
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        var round = state.round();
        var name = text(round.active() ? "bag" : round.exists() ? "results" : "title");
        g.drawCenteredString(font, name, left+W/2, top + 8, 0xFF22D3EE);
        if (round.exists()) {
            var mine = Component.translatable("mine.mineflux." + Mine.byId(round.mine()).name().toLowerCase(Locale.ROOT));
            line(g, 28, text(round.active() ? "time" : "duration", mine, clock(round.active() ? state.secondsLeft() : round.duration())));
            if (!round.active()) {
                Component status = round.sold() ? text("status_sold")
                        : round.pending() ? text("status_pending") : text("status_empty");
                int statusColor = round.sold() ? 0xFF4ADE80 : round.pending() ? 0xFFFACC15 : 0xFF94A3B8;
                g.drawString(font, status, left + W - font.width(status) - 10, top + 28, statusColor);
                g.drawString(font, text("profit", Economy.abbreviated(round.payout())), left + 10, top + 39, 0xFFFACC15);
                long base = round.baseValue(state.prices());
                if (base > 0) {
                    Component breakdown = text("breakdown", Economy.abbreviated(base), multiplier(round.totalMultiplier()), Economy.abbreviated(round.payout()));
                    g.drawString(font, breakdown, left + W - font.width(breakdown) - 10, top + 39, 0xFF94A3B8);
                }
            } else {
                line(g, 39, text("capacity", round.used(), round.capacity()));
            }
            g.drawWordWrap(font, text("multipliers", multiplier(round.mineMultiplier()),
                    multiplier(round.equipmentMultiplier()), multiplier(round.cardMultiplier()),
                    multiplier(round.progressionMultiplier()), multiplier(round.synergyMultiplier())),
                    left + 10, top + 50, W - 20, 0xFFE2E8F0);
            Component total = text("total_multiplier", multiplier(round.totalMultiplier()));
            g.drawString(font, total, left + W - font.width(total) - 10, top + 71, 0xFFA78BFA);
        } else {
            line(g, 33, text("empty"));
            line(g, 48, text("price_list"));
        }
        line(g, 82, text("equipment", state.tier(), state.capacity(), Economy.abbreviated(ClientHandlers.coins)));
        Gear gear = Gear.byId(round.toolId());
        if (gear != null) {
            line(g, 93, text("tool", Component.translatable("item.mineflux." + gear.id), round.toolLevel()));
        } else if (round.exists()) {
            line(g, 93, text("service_tool"));
        }
        int i = 0;
        for (String item : Economy.PRICES.keySet()) {
            int x = left + 12 + i % 5 * 57;
            int y = top + 105 + i / 5 * 18;
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)));
            g.renderItem(icon, x, y);
            int qty = round.resources().getOrDefault(item, 0);
            long unitPrice = state.prices().getOrDefault(item, Economy.PRICES.get(item));
            String count = round.exists() ? "×" + qty : "$" + unitPrice;
            g.drawString(font, count, x + 20, y + 4, qty > 0 ? 0xFFF1F5F9 : 0xFF94A3B8);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                Component tip = round.exists()
                        ? text("priced_subtotal", icon.getHoverName(), qty, unitPrice, qty * unitPrice)
                        : text("priced_item", icon.getHoverName(), unitPrice);
                hovered=tip;
            }
            i++;
        }
        g.pose().popPose();
        if(hovered!=null)g.renderTooltip(font,hovered,physicalX,physicalY);
    }

    private void line(GuiGraphics g, int y, Component content) {
        g.drawString(font, content, left + 10, top + y, 0xFFE2E8F0);
    }

    static String multiplier(double value) {
        return value>=1000||!Double.isFinite(value)?Economy.abbreviated(value):String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
