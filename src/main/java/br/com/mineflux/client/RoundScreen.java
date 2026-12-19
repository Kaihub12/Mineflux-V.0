package br.com.mineflux.client;

import br.com.mineflux.core.Economy;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.IronPulse;
import br.com.mineflux.core.MineAccessPlan;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.TutorialGuide;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.StrataSample;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MiningConfig;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import br.com.mineflux.client.RoundPanelLayout.Control;
import br.com.mineflux.client.RoundPanelLayout.Phase;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class RoundScreen extends Screen {
    private static final int W = RoundPanelLayout.RECEIPT_W;
    private static final int GUIDANCE_HEIGHT = RoundPanelLayout.GUIDANCE_HEIGHT;
    private static final int REMINDER_HEIGHT = RoundPanelLayout.REMINDER_HEIGHT;
    private static final int EFFECTS_DETAILS = 60, EFFECTS_SUMMARY = 27;
    private final EnumMap<Control, FluxButton> controls = new EnumMap<>(Control.class);
    private static final long SALE_WAIT = TimeUnit.SECONDS.toNanos(6);
    enum SaleView { NONE, PENDING, WAITING, RETRY, PAID }
    /** Exclusivamente feedback local, sem marcar recibo como vendido antes do servidor. */
    private record SaleAttempt(WeakReference<ClientPacketListener> connection, String receipt,
                               long payout, long sentAt) {}
    private static SaleAttempt lastSale;
    private final MarketServiceScreen origin;
    private final String originReceipt;
    private SaleView saleAtInit;
    private RoundPanelLayout.Context previousContext;
    private Control focusRequest;
    private Boolean forceDetails;
    private boolean details, testimonyAtInit;
    private int left, top;
    private int actionOffset, detailsShift, effectsInset, frameHeight;
    private MineAccessPlan postSale;
    private boolean hubAtInit, minesAtInit, activeMiningAtInit;
    private float uiScale=1F;
    private int sx(int n){return Math.round(n*uiScale);}

    RoundScreen() { this(null, ""); }

    RoundScreen(MarketServiceScreen origin, String receipt) {
        super(text("title"));
        this.origin = origin;
        originReceipt = receipt;
    }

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
        saleAtInit = saleView(state);
        testimonyAtInit = canShowTestimony(state);
        activeMiningAtInit = minesAtInit && round != null && round.active();
        postSale = state == null ? null : ReceiptJourney.postSalePlan(round, hub, ClientHandlers.level,
                ClientHandlers.unlocked, ClientHandlers.coins, state.unlockCosts()).orElse(null);
        boolean pending=hub && round!=null && round.pending();
        boolean physicalExit=ReceiptJourney.showPhysicalExitReminder(round,minesAtInit);
        actionOffset=postSale!=null?GUIDANCE_HEIGHT:pending||physicalExit?REMINDER_HEIGHT:0;
        boolean recorded = round != null && round.exists();
        boolean optionalUpgrade = postSale != null && state.tier() < MiningConfig.MAX_TIER;
        int upgradeRow = optionalUpgrade ? RoundPanelLayout.EXTRA_UPGRADE_ROW : 0;
        details = state != null && (forceDetails != null ? forceDetails : RoundPanelLayout.preferReceiptDetails(
                width, height, actionOffset + (recorded ? EFFECTS_DETAILS : 0) + upgradeRow));
        detailsShift = details ? 0 : RoundPanelLayout.DETAIL_SHIFT;
        effectsInset = !recorded ? 0 : details ? EFFECTS_DETAILS : EFFECTS_SUMMARY;
        var panel = RoundPanelLayout.receipt(width, height, actionOffset + effectsInset + (details ? upgradeRow : 0), details);
        frameHeight = panel.height();
        uiScale = panel.scale();
        left = panel.left();
        top = panel.top();
        controls.clear();
        if(state==null){
            addAction(Control.CLOSE,10,210,284,text("close"),this::onClose,true);
            restoreFocus(state);
            return;
        }
        addControl(Control.DETAILS, 224, 4, 70, 16, text(details ? "show_summary" : "show_details"),
                this::toggleDetails, true);
        if (testimonyAtInit) addControl(Control.TESTIMONY, 127, 4, 92, 16, IronPulseScreen.text("open"),
                () -> openTestimony(state), true);
        if (round.active()) {
            addAction(Control.EXIT_OPTIONS, 10, 162, 284, ExtractionScreen.entryLabel(), () -> ExtractionScreen.open(minecraft), minesAtInit);
        } else if (postSale != null) {
            initPostSale(state, details && optionalUpgrade);
            restoreFocus(state);
            return;
        } else if (hub) {
            addAction(Control.SELL, 10, 162, 138, saleLabel(state),
                    () -> sellShown(state), saleAtInit == SaleView.PENDING || saleAtInit == SaleView.RETRY);
            if (!round.sold()) addAction(Control.UPGRADE, 156, 162, 138, state.tier() >= MiningConfig.MAX_TIER ? text("max_tier") :
                    text("upgrade", Economy.abbreviated(state.upgradeCost())), () -> transact(ServerActions.UPGRADE,state),
                    state.tier() < MiningConfig.MAX_TIER && ClientHandlers.coins >= state.upgradeCost());
            addReplay(state, 10, 186);
            var destination = pending ? HubLayout.Sector.MARKET : HubLayout.Sector.PORTALS;
            var travel = addAction(Control.NAVIGATE, 156, 186, 138, text(pending ? "next.dock" : "next.go_gallery"),
                    () -> navigate(state, destination), true);
            travel.setTooltip(Tooltip.create(text(pending ? "next.dock_tip" : "next.gallery_tip")));
        }
        if (hub && !round.active()) {
            var workshop = addAction(Control.WORKSHOP, 10, 210, 138, text("next.go_workshop"),
                    () -> navigate(state, HubLayout.Sector.WORKSHOP), true);
            workshop.setTooltip(Tooltip.create(text("next.workshop_tip")));
            addAction(Control.CLOSE, 156, 210, 138,
                    origin != null ? text("resume.back_dock") : pending ? text("next.keep_receipt") : text("close"),
                    this::onClose, true);
        } else {
            addAction(Control.CLOSE, 10, 210, 284, round.active()&&minesAtInit?text("next.keep_mining"):text("close"),
                    this::onClose, true);
        }
        restoreFocus(state);
    }

    private boolean canShowTestimony(Network.MineState state) {
        return state!=null && IronPulseScreen.atDock(minecraft) && IronPulse.testimony(state.round())>0;
    }

    private void openTestimony(Network.MineState shown) {
        var current=ClientHandlers.mining;
        if(canShowTestimony(current) && IronPulse.sameTestimony(shown.round(),current.round()))
            minecraft.setScreen(new IronPulseScreen(this,current.round()));
    }

    private void initPostSale(Network.MineState state, boolean upgradeInDetails) {
        for (var slot : RoundPanelLayout.postSaleSlots(upgradeInDetails)) {
            int x = slot.x(), y = slot.y();
            switch (slot.control()) {
                case GUIDE -> addAction(Control.GUIDE, x, y, 138, text("resume.open_guide"),
                        () -> openGuide(state), true).setTooltip(Tooltip.create(text("resume.guide_tip")));
                case NAVIGATE -> addPostSaleTravel(state, slot, HubLayout.Sector.PORTALS, "next.go_gallery", "next.gallery_tip");
                case WORKSHOP -> addPostSaleTravel(state, slot, HubLayout.Sector.WORKSHOP, "plan.compare_workshop", "plan.workshop_tip");
                case CURATOR -> addPostSaleTravel(state, slot, HubLayout.Sector.ARCHIVE, "plan.compare_curator", "plan.curator_tip");
                case REPLAY -> addReplay(state, x, y);
                case CLOSE -> addAction(Control.CLOSE, x, y, 138, origin != null ? text("resume.back_dock") : text("close"),
                        this::onClose, true);
                case UPGRADE -> addAction(Control.UPGRADE, x, y, 284, text("plan.optional_bag_action", state.upgradeCost()),
                        () -> transact(ServerActions.UPGRADE,state), ClientHandlers.coins >= state.upgradeCost());
                default -> throw new IllegalArgumentException("Controle não pertence ao recibo vendido: " + slot.control());
            }
        }
    }

    private void addPostSaleTravel(Network.MineState state, RoundPanelLayout.Slot slot, HubLayout.Sector sector,
                                   String label, String help) {
        addAction(slot.control(), slot.x(), slot.y(), 138, text(label), () -> navigate(state, sector), true)
                .setTooltip(Tooltip.create(text(help)));
    }

    private void addReplay(Network.MineState state, int x, int y) {
        var round = state.round();
        var replay = addAction(Control.REPLAY, x, y, 138, round.exists() ? text("next.replay_mine", mineName(Mine.byId(round.mine())))
                : text("replay"), () -> transact(ServerActions.REPLAY,state), ReceiptJourney.replayMatches(round, round, inHub()));
        if (replay.active) replay.setTooltip(Tooltip.create(text("next.replay_tip")));
    }

    private FluxButton addAction(Control control, int x, int y, int w, Component name, Runnable action, boolean enabled) {
        return addControl(control, x, y + actionOffset - detailsShift + effectsInset, w, 20, name, action, enabled);
    }

    private FluxButton addControl(Control control, int x, int y, int w, int h, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + sx(x), top + sx(y), Math.max(1, sx(w)), Math.max(1, sx(h)), name, b -> action.run());
        button.active = enabled;
        controls.put(control, button);
        return addRenderableWidget(button);
    }

    private void restoreFocus(Network.MineState state) {
        var round = state == null ? null : state.round();
        Phase phase = round == null ? Phase.UNAVAILABLE : round.active() ? Phase.ACTIVE
                : round.pending() ? Phase.PENDING : round.sold() ? Phase.SOLD : Phase.EMPTY;
        var now = new RoundPanelLayout.Context(round == null ? "" : round.id(), phase, hubAtInit, minesAtInit,
                state == null ? -1 : state.tier(), state == null ? 0 : state.upgradeCost());
        var candidate = controls.get(focusRequest);
        var focus = RoundPanelLayout.preferredControl(focusRequest, previousContext, now, candidate != null && candidate.active);
        previousContext = now;
        focusRequest = null;
        setInitialFocus(controls.get(focus));
    }

    private void toggleDetails() {
        forceDetails = !details;
        focusRequest = Control.DETAILS;
        rebuildWidgets();
    }

    private void navigate(Network.MineState shown, HubLayout.Sector sector) {
        var current = ClientHandlers.mining;
        if (current == null || !ReceiptJourney.navigationMatches(shown.round(), current.round(), inHub())) return;
        PacketDistributor.sendToServer(new Network.Action(sector.ordinal()));
        minecraft.setScreen(null);
    }

    private void openGuide(Network.MineState shown) {
        var current = ClientHandlers.mining;
        if (current != null && current.round().sold() &&
                ReceiptJourney.navigationMatches(shown.round(), current.round(), inHub()))
            minecraft.setScreen(new GuideScreen(this, true));
    }

    @Override public void onClose() {
        var state = ClientHandlers.mining;
        if (origin != null && inHub() && state != null && !state.round().active()
                && originReceipt.equals(state.round().id())) {
            minecraft.setScreen(origin);
        } else {
            super.onClose();
        }
    }

    private void transact(int action, Network.MineState shown) {
        var current=ClientHandlers.mining;
        if(current==null || shown.tier()!=current.tier()) return;
        if (action == ServerActions.UPGRADE && (current.upgradeCost() != shown.upgradeCost()
                || current.tier() >= MiningConfig.MAX_TIER || ClientHandlers.coins < shown.upgradeCost())) return;
        boolean matches = action == ServerActions.REPLAY
                ? ReceiptJourney.replayMatches(shown.round(), current.round(), inHub())
                : ReceiptJourney.navigationMatches(shown.round(), current.round(), inHub());
        if(matches) PacketDistributor.sendToServer(new Network.RoundAction(action,shown.round().id(),shown.tier()));
    }

    static SaleView saleView(Network.MineState shown) {
        if (shown == null) return SaleView.NONE;
        var round = shown.round();
        if (round.sold()) return SaleView.PAID;
        if (!round.pending()) return SaleView.NONE;
        var connection = Minecraft.getInstance().getConnection();
        var attempt = lastSale;
        if (connection != null && attempt != null && attempt.connection().get() == connection
                && attempt.receipt().equals(round.id()) && attempt.payout() == round.payout())
            return System.nanoTime() - attempt.sentAt() < SALE_WAIT ? SaleView.WAITING : SaleView.RETRY;
        return SaleView.PENDING;
    }

    static Component saleLabel(Network.MineState shown) {
        return switch (saleView(shown)) {
            case WAITING -> text("resume.sale_await_button");
            case RETRY -> text("resume.sale_retry", shown.round().payout());
            case PENDING -> text("sell_amount", shown.round().payout());
            case PAID -> text("sold");
            case NONE -> text("sell");
        };
    }

    static Component saleStatus(SaleView view) {
        return text(switch (view) {
            case PAID -> "status_sold";
            case WAITING -> "resume.sale_await_status";
            case PENDING, RETRY -> "status_pending";
            case NONE -> "status_empty";
        });
    }

    static Component saleValue(Network.MineState shown) {
        var round = shown.round();
        if (!round.sold() && !round.pending()) return text("resume.sale_no_value");
        return text(round.sold() ? "resume.sale_paid_value" : "resume.sale_pending_value", round.payout());
    }

    static void sellShown(Network.MineState shown) {
        var current = ClientHandlers.mining;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || current == null || !ReceiptJourney.saleMatches(shown.round(), current.round(), inHub())
                || saleView(current) == SaleView.WAITING) return;
        lastSale = new SaleAttempt(new WeakReference<>(connection), shown.round().id(), shown.round().payout(), System.nanoTime());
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
        focusRequest = focusedControl();
        rebuildWidgets();
    }

    @Override public void resize(Minecraft client, int newWidth, int newHeight) {
        focusRequest = RoundPanelLayout.resizeControl(focusedControl());
        super.resize(client, newWidth, newHeight);
    }

    private Control focusedControl() {
        for (var entry : controls.entrySet()) if (entry.getValue() == getFocused()) return entry.getKey();
        return null;
    }

    @Override public void tick(){
        super.tick();
        // O recibo pode chegar na mesma transição que a dimensão. Não depender de outro pacote.
        if(hubAtInit!=inHub() || minesAtInit!=inMines() || saleAtInit!=saleView(ClientHandlers.mining)
                ||testimonyAtInit!=canShowTestimony(ClientHandlers.mining))refresh();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        var state=ClientHandlers.mining;
        int accent=state==null?0xFF55E8E4:br.com.mineflux.core.MineTheme.of(Mine.byId(state.round().mine())).color;
        g.pose().pushPose();g.pose().translate(left*(1-uiScale),top*(1-uiScale),0);g.pose().scale(uiScale,uiScale,1);
        FluxUi.frame(g,left,top,W,frameHeight,accent);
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
        g.drawString(font, name, left + 10, top + 8, 0xFF22D3EE);
        if (round.exists()) {
            var mine = mineName(Mine.byId(round.mine()));
            line(g, 28, text(round.active() ? "time" : "duration", mine, clock(round.active() ? state.secondsLeft() : round.duration())));
            if (!round.active()) {
                Component status = saleStatus(saleAtInit);
                int statusColor = round.sold() ? 0xFF4ADE80 : round.pending() ? 0xFFFACC15 : 0xFF94A3B8;
                g.drawString(font, status, left + W - font.width(status) - 10, top + 28, statusColor);
                g.drawString(font, saleValue(state), left + 10, top + 39, 0xFFFACC15);
                // A tabela deste pacote é a cotação atual, não a que fechou o recibo.
                if (details && round.exitBonus() > 0) {
                    Component bonus = text("contracts.vein_credit", round.exitBonus());
                    g.drawString(font, bonus, left + W - font.width(bonus) - 10, top + 39, 0xFF86EFAC);
                }
            } else {
                line(g, 39, text("capacity", round.used(), round.capacity()));
            }
            if (details) g.drawWordWrap(font, text("effects.other_factors", multiplier(round.mineMultiplier()),
                    multiplier(round.equipmentMultiplier()), multiplier(round.progressionMultiplier())),
                    left + 10, top + 50, W - 20, 0xFFE2E8F0);
            Component total = text("total_multiplier", multiplier(round.totalMultiplier()));
            int sample = state.strataSample();
            if (StrataSample.active(sample)) {
                boolean complete = StrataSample.complete(sample);
                int bands = StrataSample.count(sample);
                String key = round.active() ? (complete ? "sample_ready" : "sample_active")
                        : complete ? "sample_seal" : "sample_no_seal";
                Component mark = text("contracts." + key, bands);
                if (details && font.width(mark) > W - 25 - font.width(total)) {
                    mark = Component.translatable("contract.mineflux.strata.progress", bands);
                }
                g.drawString(font, mark, left + 10, top + (details ? 71 : 62), complete ? 0xFF5EEAD4 : 0xFFB6CBD8);
            }
            if (details) {
                g.drawString(font, total, left + W - font.width(total) - 10, top + 71, 0xFFA78BFA);
            } else if (!round.active()) {
                line(g, 51, text("resume.historical_load", round.used(), round.capacity()));
                Component side = round.exitBonus() > 0 ? text("contracts.vein_credit", round.exitBonus())
                        : text("summary_balance", Economy.abbreviated(ClientHandlers.coins));
                g.drawString(font, side, left + W - font.width(side) - 10, top + 51,
                        round.exitBonus() > 0 ? 0xFF86EFAC : 0xFFE2E8F0);
            }
        } else {
            line(g, 33, text("empty"));
            if (details) line(g, 48, text("price_list"));
        }
        if (details) {
            Component equipment = round.exists() ? text("resume.historical_load", round.used(), round.capacity())
                    : text("equipment", state.tier(), state.nextBag(), Economy.abbreviated(ClientHandlers.coins));
            line(g, 82, equipment);
            if (round.exists()) {
                Component liveBalance = text("summary_balance", Economy.abbreviated(ClientHandlers.coins));
                g.drawString(font, liveBalance, left + W - font.width(liveBalance) - 10, top + 82, 0xFFE2E8F0);
            }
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
                boolean currentPrices = !round.exists() || round.active();
                long unitPrice = currentPrices ? state.prices().getOrDefault(item, Economy.PRICES.get(item)) : 0;
                String count = round.exists() ? "×" + qty : "$" + unitPrice;
                g.drawString(font, count, x + 20, y + 4, qty > 0 ? 0xFFF1F5F9 : 0xFF94A3B8);
                if (mouseX >= x && mouseX < x + 54 && mouseY >= y && mouseY < y + 16) {
                    hovered = !round.exists() ? text("effects.catalog_price", icon.getHoverName(), unitPrice)
                            : round.active() ? text("effects.active_quantity", icon.getHoverName(), qty, unitPrice)
                            : text("effects.recorded_quantity", icon.getHoverName(), qty);
                }
                i++;
            }
        }
        if (effectsInset > 0 && round.exists()) renderCardEffects(g, round);
        if(postSale!=null)renderNextStep(g,state);
        else if(actionOffset==REMINDER_HEIGHT){
            g.fill(left+9,bodyY(162),left+W-9,bodyY(193),0xFF151F31);
            g.fill(left+9,bodyY(162),left+11,bodyY(193),0xFFFACC15);
            String reason = round.active() ? "next.physical_exit" : saleAtInit == SaleView.WAITING
                    ? "resume.sale_await_note" : saleAtInit == SaleView.RETRY ? "resume.sale_retry_note" : "next.pending_dock";
            guidance(g, 167, text(reason), 0xFFE2E8F0);
        }
        g.pose().popPose();
        if(hovered!=null)g.renderTooltip(font,hovered,physicalX,physicalY);
    }

    private void renderCardEffects(GuiGraphics g, MiningRound round) {
        int y = top + 162 - detailsShift;
        g.fill(left + 9, y, left + W - 9, y + effectsInset - 4, 0xFF211C36);
        g.fill(left + 9, y, left + 11, y + effectsInset - 4, 0xFFC4B5FD);
        g.drawString(font, text("effects.card_sale", multiplier(round.cardMultiplier())), left + 17, y + 3, 0xFFC4B5FD);
        if (!details) {
            g.drawString(font, text("effects.compact_limit"), left + 17, y + 13, 0xFFE2E8F0);
            return;
        }
        var synergy = ProgressionCatalog.synergy(round.activeSynergy());
        Component recordedSynergy = synergy != null
                ? text("effects.synergy_named", Component.translatable("synergy.mineflux." + synergy.id + ".name"),
                        multiplier(round.synergyMultiplier()))
                : round.synergyMultiplier() == 1D ? text("effects.synergy_none")
                : text("effects.synergy_factor", multiplier(round.synergyMultiplier()));
        g.drawString(font, recordedSynergy, left + 17, y + 15, 0xFFE2E8F0);
        g.drawWordWrap(font, text("effects.detail_limit"), left + 17, y + 28, W - 34, 0xFFB6CBD8);
    }

    private int bodyY(int logicalY) { return top + logicalY - detailsShift + effectsInset; }

    private void renderNextStep(GuiGraphics g,Network.MineState state) {
        g.fill(left+9,bodyY(162),left+W-9,bodyY(250),0xFF151F31);
        g.fill(left+9,bodyY(162),left+11,bodyY(250),0xFF55E8E4);
        var next = postSale.next().orElse(null);
        if (next == null) {
            boolean last = state.round().mine() == Mine.FLUX.ordinal();
            guidance(g, 167, text(last ? "next.final_mine" : "next.awaiting_access"), 0xFFC4B5FD);
            if (last) guidance(g, 181, text("next.final_options"), 0xFFE2E8F0);
        } else {
            guidance(g, 167, text("next.next_mine", mineName(next.mine())), 0xFFC4B5FD);
            if (next.readyToEnter()) guidance(g, 181, text("next.portal_ready"), 0xFF86EFAC);
            else if (next.canUnlock()) guidance(g, 181, text("next.portal_can_unlock", next.unlockCost()), 0xFF86EFAC);
            else {
                int y = 181;
                if (next.levelsMissing() > 0) {
                    guidance(g, y, text("next.portal_need_level", next.requiredLevel(), next.levelsMissing()), 0xFFFACC15);
                    y += 20;
                }
                if (!next.unlocked()) {
                    Component cost = next.coinsMissing() > 0
                            ? text("next.portal_need_coins", next.unlockCost(), next.coinsMissing())
                            : text("next.portal_cost", next.unlockCost());
                    guidance(g, y, cost, next.coinsMissing() > 0 ? 0xFFFACC15 : 0xFFE2E8F0);
                }
            }
        }
        if (!details) {
            guidance(g, 224, text("plan.free_comparison"), 0xFFE2E8F0);
            return;
        }
        // A compra opcional e a prévia da próxima mochila ficam em Detalhes, não no resumo de rota.
        long missing = TutorialGuide.shortfall(state.upgradeCost(), ClientHandlers.coins);
        Component bag=state.tier()>=MiningConfig.MAX_TIER?text("resume.next_bag_max",state.nextBag()):
                missing>0?text("resume.next_bag_short",state.nextBag(),state.upgradedBag(),missing)
                :text("resume.next_bag_compare",state.nextBag(),state.upgradedBag(),state.upgradeCost());
        guidance(g, 224, bag, 0xFFE2E8F0);
    }

    private void guidance(GuiGraphics g, int y, Component component, int color) {
        g.drawWordWrap(font, component, left+17, bodyY(y), W-34, color);
    }

    private static Component mineName(Mine mine) {
        return Component.translatable("mine.mineflux." + mine.name().toLowerCase(Locale.ROOT));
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
