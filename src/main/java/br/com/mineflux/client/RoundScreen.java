package br.com.mineflux.client;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.TutorialGuide;
import br.com.mineflux.core.ReceiptJourney;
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
    private static final int GUIDANCE_HEIGHT = 56;
    private static final int REMINDER_HEIGHT = 36;
    private int left, top;
    private int actionOffset;
    private boolean hubAtInit, minesAtInit, activeMiningAtInit;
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
        var state = ClientHandlers.mining;
        boolean hub=hubAtInit=inHub();
        minesAtInit=inMines();
        var round=state==null?null:state.round();
        activeMiningAtInit = minesAtInit && round != null && round.active();
        boolean soldIron=TutorialGuide.postSaleIron(round,hub);
        boolean pending=hub && round!=null && round.pending();
        boolean physicalExit=ReceiptJourney.showPhysicalExitReminder(round,minesAtInit);
        actionOffset=soldIron?GUIDANCE_HEIGHT:pending||physicalExit?REMINDER_HEIGHT:0;
        uiScale=Math.max(.1F,Math.min(1F,Math.min((width-12F)/W,(height-12F)/(H+actionOffset))));
        left=(width-sx(W))/2;top=(height-sx(H+actionOffset))/2;
        if(state==null){addButton(10,210,284,Component.translatable("gui.done"),this::onClose,true);return;}
        if (round.active()) {
            addButton(10, 162, 284, ExtractionScreen.entryLabel(), () -> ExtractionScreen.open(minecraft), minesAtInit);
        } else if (hub) {
            addButton(10, 162, 138, saleLabel(state),
                    () -> sellShown(state), round.pending());
            addButton(156, 162, 138, state.tier() >= MiningConfig.MAX_TIER ? text("max_tier") :
                    text("upgrade", Economy.abbreviated(state.upgradeCost())), () -> transact(ServerActions.UPGRADE,state),
                    state.tier() < MiningConfig.MAX_TIER && ClientHandlers.coins >= state.upgradeCost());
            addButton(10, 186, 138, text(soldIron?"next.replay_iron":"replay"), () -> transact(ServerActions.REPLAY,state),
                    round.exists() && !round.pending());
            var destination=ReceiptJourney.destination(round,hub,ClientHandlers.level,ClientHandlers.unlocked,
                    ClientHandlers.coins,state.unlockCosts().get(Mine.CRYSTAL.ordinal()));
            Component label=switch(destination){
                case DOCK -> text("next.dock");
                case CRYSTAL_GALLERY -> text("next.crystal_gallery");
                case GALLERY -> text("portals");
            };
            addButton(156, 186, 138, label, () -> {
                if(!inHub())return;
                send((destination==ReceiptJourney.Destination.DOCK?HubLayout.Sector.MARKET:HubLayout.Sector.PORTALS).ordinal());
                onClose();
            }, true);
        }
        if (hub && !round.active()) {
            addButton(10, 210, 138, Component.translatable("workshop.mineflux.title"), () -> {
                send(HubLayout.Sector.WORKSHOP.ordinal());
                onClose();
            }, true);
            addButton(156, 210, 138, pending?text("next.keep_receipt"):Component.translatable("gui.done"), this::onClose, true);
        } else {
            addButton(10, 210, 284, round.active()&&minesAtInit?text("next.keep_mining"):Component.translatable("gui.done"), this::onClose, true);
        }
    }

    private void addButton(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left+sx(x),top+sx(y+actionOffset),sx(w),Math.max(1,sx(20)), name, b -> action.run());
        button.active = enabled;
        addRenderableWidget(button);
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    private void transact(int action, Network.MineState shown) {
        var current=ClientHandlers.mining;
        if(inHub() && current!=null && !current.round().active()
                && shown.round().id().equals(current.round().id()) && shown.tier()==current.tier())
            PacketDistributor.sendToServer(new Network.RoundAction(action,shown.round().id(),shown.tier()));
    }

    static Component saleLabel(Network.MineState shown) {
        var round=shown.round();
        return round.pending()?text("sell_amount",round.payout()):text(round.sold()?"sold":"sell");
    }

    static void sellShown(Network.MineState shown) {
        var current=ClientHandlers.mining;
        if(current!=null && ReceiptJourney.saleMatches(shown.round(),current.round(),inHub()))
            PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.SELL,shown.round().id(),shown.tier()));
    }

    private static boolean inHub(){
        var level=net.minecraft.client.Minecraft.getInstance().level;
        return level!=null&&level.dimension().equals(HubManager.HUB);
    }

    private static boolean inMines(){
        return ExtractionScreen.inMines(net.minecraft.client.Minecraft.getInstance());
    }

    void refresh() {
        var state = ClientHandlers.mining;
        if (activeMiningAtInit && state != null && state.round().active() && inMines()) return;
        rebuildWidgets();
    }

    @Override public void tick(){
        super.tick();
        // O recibo pode chegar na mesma transição que a dimensão. Não depender de outro pacote.
        if(hubAtInit!=inHub() || minesAtInit!=inMines())refresh();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        var state=ClientHandlers.mining;
        int accent=state==null?0xFF55E8E4:br.com.mineflux.core.MineTheme.of(Mine.byId(state.round().mine())).color;
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        FluxUi.frame(g,left,top,W,H+actionOffset,accent);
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
                long extra = round.exitBonus();
                // Recibos antigos não ganham um bônus fantasma se a cotação mudou desde a coleta.
                if (extra > 0 || base > 0 && Economy.payout(base, round.totalMultiplier()) == round.payout()) {
                    Component breakdown = extra > 0
                            ? text("breakdown_extra", Economy.abbreviated(round.payout() - extra), Economy.abbreviated(extra))
                            : text("breakdown", Economy.abbreviated(base), multiplier(round.totalMultiplier()),
                                    Economy.abbreviated(Economy.payout(base, round.totalMultiplier())));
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
            int sample = state.strataSample();
            if (br.com.mineflux.core.StrataSample.active(sample)) {
                boolean sealed = !round.active() && br.com.mineflux.core.StrataSample.complete(sample);
                int bands = br.com.mineflux.core.StrataSample.count(sample);
                Component mark = Component.translatable(
                        sealed ? "contract.mineflux.strata.seal" : round.active()
                                ? "contract.mineflux.strata.progress" : "contract.mineflux.strata.incomplete", bands);
                if (font.width(mark) > W - 25 - font.width(total)) {
                    mark = Component.translatable("contract.mineflux.strata.progress", bands);
                }
                g.drawString(font, mark, left + 10, top + 71, sealed ? 0xFF5EEAD4 : 0xFFB6CBD8);
            }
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
        if(actionOffset==GUIDANCE_HEIGHT)renderNextStep(g,state);
        else if(actionOffset==REMINDER_HEIGHT){
            g.fill(left+9,top+162,left+W-9,top+193,0xFF151F31);
            g.fill(left+9,top+162,left+11,top+193,0xFFFACC15);
            g.drawWordWrap(font,text(round.active()?"next.physical_exit":"next.pending_dock"),
                    left+17,top+167,W-34,0xFFE2E8F0);
        }
        g.pose().popPose();
        if(hovered!=null)g.renderTooltip(font,hovered,physicalX,physicalY);
    }

    private void renderNextStep(GuiGraphics g,Network.MineState state) {
        g.fill(left+9,top+162,left+W-9,top+213,0xFF151F31);
        g.fill(left+9,top+162,left+11,top+213,0xFF55E8E4);
        long missing=TutorialGuide.shortfall(state.upgradeCost(),ClientHandlers.coins);
        Component bag=state.tier()>=MiningConfig.MAX_TIER?text("next.bag_max"):
                missing>0?text("next.bag_compare_short",state.nextBag(),state.upgradedBag(),missing)
                :text("next.bag_compare",state.nextBag(),state.upgradedBag(),state.upgradeCost());
        // A grade de minérios termina em y=157. Até duas linhas lógicas aqui
        // e uma por requisito, sem cobrir botões mesmo em escala pequena.
        g.drawWordWrap(font,bag,left+17,top+167,W-34,0xFFE2E8F0);

        var crystal=TutorialGuide.crystalGoal(ClientHandlers.level,ClientHandlers.unlocked,ClientHandlers.coins,
                state.unlockCosts().get(Mine.CRYSTAL.ordinal()));
        Component level=crystal.missingLevels()>0?text("next.crystal_level_short",crystal.requiredLevel(),crystal.missingLevels())
                :text("next.crystal_level_met",crystal.requiredLevel());
        Component cost=crystal.readyToEnter()?text("next.crystal_open")
                :crystal.purchasedOrFree()?text("next.crystal_cost_met")
                :crystal.readyToUnlock()?text("next.crystal_ready")
                :crystal.missingCoins()>0?text("next.crystal_cost_short",crystal.missingCoins())
                :text("next.crystal_coins_met");
        g.drawString(font,level,left+17,top+188,0xFFC4B5FD);
        g.drawString(font,cost,left+17,top+200,0xFFE2E8F0);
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
