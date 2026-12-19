package br.com.mineflux.client;

import br.com.mineflux.core.BuildComparison;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ToolModule;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.Workshop;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class WorkshopScreen extends Screen {
    private static final int W = 356, H = 280;
    private static final int COMPARE_W = 440, COMPARE_H = 285;
    private static final int MODULE_W = 430, MODULE_H = 286;
    private static final int TEXT = 0xFFE4EDF3;
    private static final int SUBTLE = 0xFF9FB2C2;
    private static final int ACCENT = 0xFFFFBD68;
    private final Map<Gear, ItemStack> icons = new EnumMap<>(Gear.class);
    private Network.WorkshopState state;
    private Gear viewed;
    private boolean moduleMode, compareMode, compareNext;
    private WorkshopPreview preview;
    private int left, top;
    private float uiScale = 1.0f;
    private int sx(int value) { return Math.round(value * uiScale); }

    WorkshopScreen(Network.WorkshopState state) {
        super(t("title"));
        this.state = state;
        viewed = state.loadout().active() == null ? Gear.INDUSTRIAL : state.loadout().active();
    }

    void focus(br.com.mineflux.core.NexusStations.Station station){
        compareMode = false;
        compareNext = false;
        if(station.kind()==br.com.mineflux.core.NexusStations.Kind.GEAR){
            viewed=Gear.values()[station.index()];moduleMode=false;
        }else if(station.index()==1){
            if(state.loadout().level(viewed)==0){
                for(Gear gear:Gear.values())if(state.loadout().level(gear)>0){viewed=gear;break;}
            }
            moduleMode=state.loadout().level(viewed)>0;
        }else moduleMode=false;
        rebuildWidgets();
    }
    void update(Network.WorkshopState next) {
        state = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        uiScale = Math.max(0.1f, Math.min(1.0f, Math.min((width - 12) / (float) panelWidth(), (height - 12) / (float) panelHeight())));
        left = (width - sx(panelWidth())) / 2;
        top = (height - sx(panelHeight())) / 2;
        int rank = state.loadout().level(viewed);
        preview = WorkshopPreview.of(state.loadout(), viewed, compareMode && compareNext,
                (state.eligible() & (1 << viewed.ordinal())) != 0, state.coins());
        if (compareMode) {
            initComparison();
            return;
        }
        icons.clear();
        for (Gear gear : Gear.values()) {
            int iconRank = state.loadout().level(gear);
            icons.put(gear, EvolvingTool.display(gear, Math.max(1, iconRank)));
            button(8, row(gear), 100, t(gear.id + ".short"), () -> {
                viewed = gear;
                rebuildWidgets();
            }, gear != viewed);
        }

        if (moduleMode) {
            initModules(rank);
            super.init();
            return;
        }
        button(8, 167, 106, t("modules"), () -> {
            moduleMode = true;
            rebuildWidgets();
        }, rank > 0);
        button(8, 189, 106, t("compare.open"), () -> {
            compareMode = true;
            compareNext = false;
            rebuildWidgets();
        }, true);
        if (rank == 0) {
            boolean eligible = (state.eligible() & (1 << viewed.ordinal())) != 0;
            button(140, 202, W - 150, t("buy", Economy.abbreviated(viewed.price)), () -> request(Workshop.BUY, 0),
                    eligible && state.coins() >= viewed.price);
        } else {
            button(140, 202, W - 150, t("equip"), () -> request(Workshop.SELECT, rank), viewed != state.loadout().active());
            button(140, 225, W - 150, rank == Gear.MAX_LEVEL ? t("max") : t("evolve", Economy.abbreviated(viewed.upgradeCost(rank))),
                    () -> request(Workshop.EVOLVE, rank), rank < Gear.MAX_LEVEL && state.coins() >= viewed.upgradeCost(rank));
        }
        int next = rank + 1;
        boolean masteryReady = rank > 0 && rank < Gear.MAX_LEVEL
                && state.masteryBlocks().getOrDefault(viewed.id, 0L) >= GearMastery.blocksFor(next)
                && state.masteryOres().getOrDefault(viewed.id, 0L) >= GearMastery.oresFor(next)
                && state.masteryFlux().getOrDefault(viewed.id, 0L) >= GearMastery.fluxFor(next);
        button(140, 248, W - 150, t("mastery_confirm"), () -> request(Workshop.CONFIRM_MASTERY, rank), masteryReady);
        button(8, 211, 106, t("service"), () -> request(Workshop.SERVICE, 0), state.loadout().active() != null);
        button(8, 233, 106, Component.translatable("gui.done"), this::onClose, true);
    }

    private void initComparison() {
        var back = button(12, 254, 176, t("compare.back"), this::onClose, true);
        var level = button(213, 254, COMPARE_W - 225, t(preview.quote().offer() == WorkshopPreview.Offer.EVOLVE
                ? "compare.current_level" : "compare.next_level"), () -> {
            compareNext = !compareNext;
            rebuildWidgets();
        }, preview.canPreviewNext());
        setInitialFocus(level.active ? level : back);
    }

    private void initModules(int rank) {
        for (ToolModule.Slot slot : ToolModule.Slot.values()) {
            ToolModule[] options = java.util.Arrays.stream(ToolModule.values())
                    .filter(module -> module.slot == slot).toArray(ToolModule[]::new);
            int y = moduleRow(slot);
            for (int i = 0; i < options.length; i++) {
                ToolModule module = options[i];
                boolean owned = state.loadout().arsenal().owns(module);
                boolean installed = state.loadout().arsenal().module(viewed, slot) == module;
                Component status = owned
                        ? Component.translatable(installed ? "workshop.mineflux.module.equipped"
                                : "workshop.mineflux.module.owned")
                        : Component.translatable("workshop.mineflux.module.price",
                                Economy.abbreviated(module.price));
                Component label = Component.translatable("workshop.mineflux.module.option",
                        Component.translatable(module.nameKey()), status);
                button(i == 0 ? 139 : 279, y, 133, label,
                        () -> requestModule(module, owned ? installed ? Workshop.REMOVE_MODULE
                                : Workshop.INSTALL_MODULE : Workshop.BUY_MODULE),
                        rank > 0 && (owned || state.coins() >= module.price));
            }
        }
        button(139, 256, 133, t("module.back"), () -> {
            moduleMode = false;
            rebuildWidgets();
        }, true);
        button(279, 256, 133, Component.translatable("gui.done"), this::onClose, true);
    }

    private void requestModule(ToolModule module, int action) {
        PacketDistributor.sendToServer(new Network.ModuleAction(action, viewed.id, module.id,
                state.loadout().level(viewed)));
    }

    private FluxButton button(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + sx(x), top + sx(y), sx(w), Math.max(1, sx(18)), name, b -> action.run());
        button.active = enabled;
        return addRenderableWidget(button);
    }

    private void request(int action, int rank) {
        PacketDistributor.sendToServer(new Network.WorkshopAction(action, viewed.id, rank));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        FluxUi.frame(g,left,top,panelWidth(),panelHeight(),ACCENT);
        if (compareMode) {
            g.fillGradient(left + 8, top + 28, left + COMPARE_W - 8, top + 245, 0xFF253348, 0xFF101C2C);
        } else {
            g.fillGradient(left+129,top+29,left+panelWidth()-6,top+panelHeight()-7,0xFF253348,0xFF101C2C);
            g.fill(left + 7, top + row(viewed) - 1, left + 129, top + row(viewed) + 19, 0xFF635137);
        }
        g.fill(left + 7, top + 24, left + panelWidth() - 7, top + 25, ACCENT);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        if (compareMode) {
            renderComparison(g);
            g.pose().popPose();
            return;
        }
        if (moduleMode) {
            renderModules(g);
            g.pose().popPose();
            return;
        }
        g.drawString(font, title, left + 10, top + 8, ACCENT);
        Component balance = t("balance", Economy.abbreviated(state.coins()));
        g.drawString(font, balance, left + W - font.width(balance) - 9, top + 8, TEXT);
        for (Gear gear : Gear.values()) {
            int y = top + row(gear);
            g.renderItem(icons.get(gear), left + 112, y + 1);
            if (state.loadout().active() == gear) g.fill(left + 8, y + 3, left + 10, y + 15, ACCENT);
        }
        renderDetails(g);
        g.pose().popPose();
    }

    private void renderModules(GuiGraphics g) {
        Component heading = t("module.title", Component.translatable("item.mineflux." + viewed.id).getString());
        g.drawString(font, heading, left + 139, top + 8, ACCENT);
        line(g, 28, t("module.subtitle", state.loadout().level(viewed)), SUBTLE);
        for (ToolModule.Slot slot : ToolModule.Slot.values()) {
            int y = moduleRow(slot);
            ToolModule[] options = java.util.Arrays.stream(ToolModule.values())
                    .filter(module -> module.slot == slot).toArray(ToolModule[]::new);
            line(g, y - 12, t("module.slot." + slot.name().toLowerCase(java.util.Locale.ROOT)), TEXT);
            for (int i = 0; i < options.length; i++) {
                g.drawWordWrap(font, Component.translatable(options[i].descKey()),
                        left + (i == 0 ? 139 : 279), top + y + 22, 132, SUBTLE);
            }
        }
        line(g, 238, t("module.hint"), ACCENT);
    }

    private static int moduleRow(ToolModule.Slot slot) {
        return switch (slot) {
            case HEAD -> 48;
            case CORE -> 108;
            case SOCKET -> 168;
        };
    }

    private int panelWidth() { return compareMode ? COMPARE_W : moduleMode ? MODULE_W : W; }
    private int panelHeight() { return compareMode ? COMPARE_H : moduleMode ? MODULE_H : H; }

    private void renderComparison(GuiGraphics g) {
        g.drawString(font, t("compare.title"), left + 12, top + 8, ACCENT);
        g.drawString(font, t("compare.scope"), left + 12, top + 32, SUBTLE);
        g.drawString(font, equippedName(preview), left + 12, top + 47, TEXT);
        g.drawString(font, t("compare.target", t(viewed.id + ".short"), preview.shownLevel()),
                left + 218, top + 47, ACCENT);
        g.drawString(font, t("compare.stat"), left + 12, top + 65, SUBTLE);
        g.drawString(font, t("compare.before"), left + 167, top + 65, SUBTLE);
        g.drawString(font, t("compare.after"), left + 248, top + 65, SUBTLE);
        g.drawString(font, t("compare.delta"), left + 339, top + 65, SUBTLE);
        int row = 0;
        for (var change : preview.changes()) {
            int y = top + 80 + row++ * 11;
            if (row % 2 != 0) g.fill(left + 10, y - 1, left + COMPARE_W - 10, y + 9, 0x60202B3B);
            var metric = change.metric();
            int color = switch (change.direction()) {
                case INCREASE -> 0xFF86EFAC;
                case DECREASE -> 0xFFFDA4AF;
                case SAME -> SUBTLE;
            };
            g.drawString(font, t("compare.metric." + metric.name().toLowerCase(Locale.ROOT)), left + 12, y, TEXT);
            g.drawString(font, amount(metric, change.before()), left + 167, y, SUBTLE);
            g.drawString(font, amount(metric, change.after()), left + 248, y, TEXT);
            g.drawString(font, delta(change), left + 339, y, color);
        }

        // O atributo de Fortuna não descreve efeito adicional ou fórmula de duplicação.
        // Preserve a identidade delas abaixo da tabela, sem somar sua chance à chance de crítico.
        g.drawWordWrap(font, t("compare.ability", EvolvingTool.ability(viewed, preview.shownLevel())),
                left + 12, top + 194, COMPARE_W - 24, ACCENT);
        var quote = preview.quote();
        Component pricing = switch (quote.offer()) {
            case OWNED -> t("compare.owned");
            case BUY -> t("compare.buy", preview.shownLevel(), quote.cost());
            case EVOLVE -> t("compare.evolve", preview.shownLevel(), quote.cost());
        };
        g.drawString(font, pricing, left + 12, top + 218, TEXT);
        Component affordability = quote.missingCoins() > 0 ? t("compare.shortfall", quote.missingCoins())
                : t("compare.balance", state.coins());
        g.drawString(font, affordability, left + 283, top + 218,
                quote.missingCoins() > 0 ? 0xFFFDA4AF : SUBTLE);
        if (quote.offer() == WorkshopPreview.Offer.BUY) {
            int level = Math.max(ProgressionCatalog.requiredLevelGear(viewed.id),
                    ProgressionCatalog.requiredLevelMine(viewed.requiredMine.ordinal()));
            Component mine = Component.translatable("mine.mineflux." + viewed.requiredMine.name().toLowerCase(Locale.ROOT));
            g.drawString(font, t(quote.meetsRequirements() ? "compare.requirements_met" : "compare.requirements_missing",
                    level, viewed.requiredBagTier, mine), left + 12, top + 231,
                    quote.meetsRequirements() ? SUBTLE : 0xFFFDA4AF);
        }
    }

    private static Component equippedName(WorkshopPreview preview) {
        return preview.equipped() == null ? t("compare.service")
                : t("compare.equipped", t(preview.equipped().id + ".short"), preview.equippedLevel());
    }

    private static boolean percent(BuildComparison.Metric metric) {
        return switch (metric) {
            case CRITICAL_CHANCE, FORTUNE_BONUS, RARE_CHANCE, COOLDOWN_REDUCTION -> true;
            default -> false;
        };
    }

    private static Component amount(BuildComparison.Metric metric, double v) {
        return switch (metric) {
            case SPEED, SALE_MULTIPLIER -> Component.literal("×" + precise(v));
            case AREA_TARGETS -> v == 1 ? t("compare.area_single") : t(v == 3 ? "compare.area_line" : "compare.area_plane", (int) v);
            default -> Component.literal(percent(metric) ? precise(v * 100) + "%" : precise(v));
        };
    }

    private static Component delta(BuildComparison.Change change) {
        if (change.direction() == BuildComparison.Direction.SAME) return t("compare.same");
        double amount = percent(change.metric()) ? change.delta() * 100 : change.delta();
        String number = (amount > 0 ? "+" : "−") + precise(Math.abs(amount));
        return percent(change.metric()) ? t("compare.points", number) : Component.literal(number);
    }

    private static String precise(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private void renderDetails(GuiGraphics g) {
        int rank = state.loadout().level(viewed);
        int statsRank = Math.max(1, rank);
        g.drawString(font, icons.get(viewed).getHoverName(), left + 139, top + 36, viewed.rarity.color);
        line(g, 49, rank == 0 ? t("compare.unowned", Component.translatable(viewed.rarity.key()))
                : t("overview", Component.translatable(viewed.rarity.key()), rank, Gear.MAX_LEVEL), SUBTLE);
        line(g, 62, equippedName(preview), TEXT);
        var speed = BuildComparison.Metric.SPEED;
        var sale = BuildComparison.Metric.SALE_MULTIPLIER;
        line(g, 75, t("speed_vs", precise(preview.value(speed, true)), precise(preview.value(speed, false))), TEXT);
        line(g, 87, t("payout_vs", precise(preview.value(sale, true)), precise(preview.value(sale, false))), TEXT);
        g.drawWordWrap(font, EvolvingTool.ability(viewed, statsRank), left + 139, top + 101, W - 150, ACCENT);
        if (rank == 0) {
            g.drawWordWrap(font, EvolvingTool.requirement(viewed), left + 139, top + 125, W - 150, SUBTLE);
            line(g, 146, t("bag", state.bagTier()), TEXT);
            line(g, 156, t("progression", ProgressionCatalog.requiredLevelGear(viewed.id)), SUBTLE);
        } else if (rank < Gear.MAX_LEVEL) {
            line(g, 125, t("compare.preview_hint", rank + 1), SUBTLE);
        } else {
            line(g, 125, t("max"), SUBTLE);
        }
        int nextRank = Math.min(Gear.MAX_LEVEL, rank + 1);
        line(g, 166, t("mastery_blocks", state.masteryBlocks().getOrDefault(viewed.id, 0L),
                GearMastery.blocksFor(nextRank)), SUBTLE);
        line(g, 178, t("mastery_ores", state.masteryOres().getOrDefault(viewed.id, 0L),
                GearMastery.oresFor(nextRank)), SUBTLE);
        line(g, 190, t("mastery_flux", Economy.abbreviated(state.masteryFlux().getOrDefault(viewed.id, 0L)),
                Economy.abbreviated(GearMastery.fluxFor(nextRank))), SUBTLE);
    }

    private void line(GuiGraphics g, int y, Component line, int color) {
        g.drawString(font, line, left + 139, top + y, color);
    }

    private static int row(Gear gear) { return 31 + 22 * gear.ordinal(); }
    private static Component t(String key, Object... args) {
        return Component.translatable("workshop.mineflux." + key, args);
    }

    @Override
    public void onClose() {
        if (compareMode) {
            compareMode = false;
            compareNext = false;
            rebuildWidgets();
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
