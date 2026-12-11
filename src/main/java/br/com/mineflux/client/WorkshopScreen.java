package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ToolModule;
import br.com.mineflux.item.EvolvingTool;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.Workshop;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class WorkshopScreen extends Screen {
    private static final int W = 314, H = 236;
    private static final int MODULE_W = 430, MODULE_H = 286;
    private static final int TEXT = 0xFFE4EDF3;
    private static final int SUBTLE = 0xFF9FB2C2;
    private static final int ACCENT = 0xFFFFBD68;
    private final Map<Gear, ItemStack> icons = new EnumMap<>(Gear.class);
    private Network.WorkshopState state;
    private Gear viewed;
    private boolean moduleMode;
    private int left, top;
    private float uiScale = 1.0f;
    private int sx(int value) { return Math.round(value * uiScale); }

    WorkshopScreen(Network.WorkshopState state) {
        super(t("title"));
        this.state = state;
        viewed = state.loadout().active() == null ? Gear.INDUSTRIAL : state.loadout().active();
    }

    void focus(br.com.mineflux.core.NexusStations.Station station){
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
        uiScale = Math.max(0.5f, Math.min(1.0f, Math.min((width - 12) / (float) panelWidth(), (height - 12) / (float) panelHeight())));
        left = (width - sx(panelWidth())) / 2;
        top = (height - sx(panelHeight())) / 2;
        icons.clear();
        for (Gear gear : Gear.values()) {
            int rank = state.loadout().level(gear);
            icons.put(gear, EvolvingTool.display(gear, Math.max(1, rank)));
            button(8, row(gear), 100, t(gear.id + ".short"), () -> {
                viewed = gear;
                rebuildWidgets();
            }, gear != viewed);
        }

        int rank = state.loadout().level(viewed);
        if (moduleMode) {
            initModules(rank);
            super.init();
            return;
        }
        button(8, 167, 106, t("modules"), () -> {
            moduleMode = true;
            rebuildWidgets();
        }, rank > 0);
        if (rank == 0) {
            boolean eligible = (state.eligible() & (1 << viewed.ordinal())) != 0;
            button(140, 167, 164, t("buy", Economy.abbreviated(viewed.price)), () -> request(Workshop.BUY, 0),
                    eligible && state.coins() >= viewed.price);
        } else {
            button(140, 167, 164, t("equip"), () -> request(Workshop.SELECT, rank), viewed != state.loadout().active());
            button(140, 189, 164, rank == Gear.MAX_LEVEL ? t("max") : t("evolve", Economy.abbreviated(viewed.upgradeCost(rank))),
                    () -> request(Workshop.EVOLVE, rank), rank < Gear.MAX_LEVEL && state.coins() >= viewed.upgradeCost(rank));
        }
        int next = rank + 1;
        boolean masteryReady = rank > 0 && rank < Gear.MAX_LEVEL
                && state.masteryBlocks().getOrDefault(viewed.id, 0L) >= GearMastery.blocksFor(next)
                && state.masteryOres().getOrDefault(viewed.id, 0L) >= GearMastery.oresFor(next)
                && state.masteryFlux().getOrDefault(viewed.id, 0L) >= GearMastery.fluxFor(next);
        button(140, 211, 164, t("mastery_confirm"), () -> request(Workshop.CONFIRM_MASTERY, rank), masteryReady);
        button(8, 211, 106, t("service"), () -> request(Workshop.SERVICE, 0), state.loadout().active() != null);
        button(8, 189, 106, Component.translatable("gui.done"), this::onClose, true);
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

    private void button(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + sx(x), top + sx(y), sx(w), Math.max(12, sx(18)), name, b -> action.run());
        button.active = enabled;
        addRenderableWidget(button);
    }

    private void request(int action, int rank) {
        PacketDistributor.sendToServer(new Network.WorkshopAction(action, viewed.id, rank));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        g.fill(0, 0, width, height, 0xA0080D13);
        g.fill(left, top, left + sx(panelWidth()), top + sx(panelHeight()), 0xFA121C25);
        g.fill(left + 129, top + 29, left + panelWidth() - 6, top + panelHeight() - 7, 0xFF1A2834);
        g.renderOutline(left, top, sx(panelWidth()), sx(panelHeight()), 0xFF3D5060);
        g.fill(left + 7, top + 24, left + panelWidth() - 7, top + 25, ACCENT);
        g.fill(left + 7, top + row(viewed) - 1, left + 129, top + row(viewed) + 19, 0xFF635137);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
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

    private int panelWidth() { return moduleMode ? MODULE_W : W; }
    private int panelHeight() { return moduleMode ? MODULE_H : H; }

    private void renderDetails(GuiGraphics g) {
        int rank = state.loadout().level(viewed);
        int statsRank = Math.max(1, rank);
        Gear active = state.loadout().active();
        Gear.Stats current = viewed.stats(statsRank);
        Gear.Stats equipped = active == null ? null : active.stats(state.loadout().level(active));
        g.drawString(font, icons.get(viewed).getHoverName(), left + 139, top + 36, viewed.rarity.color);
        line(g, 49, t("overview", Component.translatable(viewed.rarity.key()), rank, Gear.MAX_LEVEL), SUBTLE);
        line(g, 62, t("comparison", active == null ? t("service") : t(active.id + ".short")), TEXT);
        line(g, 75, t("speed_vs", decimal(equipped == null ? 1 : equipped.speed()), decimal(current.speed())), TEXT);
        line(g, 87, t("payout_vs", decimal(equipped == null ? 1 : equipped.payout()), decimal(current.payout())), TEXT);
        g.drawWordWrap(font, EvolvingTool.ability(viewed, statsRank), left + 139, top + 101, 162, ACCENT);
        if (rank == 0) {
            g.drawWordWrap(font, EvolvingTool.requirement(viewed), left + 139, top + 125, 162, SUBTLE);
            line(g, 146, t("bag", state.bagTier()), TEXT);
            line(g, 156, t("progression", ProgressionCatalog.requiredLevelGear(viewed.id)), SUBTLE);
        } else if (rank < Gear.MAX_LEVEL) {
            Gear.Stats next = viewed.stats(rank + 1);
            line(g, 125, t("preview", rank + 1, decimal(next.speed()), decimal(next.payout())), SUBTLE);
            g.drawWordWrap(font, EvolvingTool.ability(viewed, rank + 1), left + 139, top + 138, 162, TEXT);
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
    private static String decimal(double value) { return EvolvingTool.decimal(value); }
    private static Component t(String key, Object... args) {
        return Component.translatable("workshop.mineflux." + key, args);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
