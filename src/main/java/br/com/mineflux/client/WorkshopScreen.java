package br.com.mineflux.client;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearMastery;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.Economy;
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
    private static final int TEXT = 0xFFE4EDF3;
    private static final int SUBTLE = 0xFF9FB2C2;
    private static final int ACCENT = 0xFFFFBD68;
    private final Map<Gear, ItemStack> icons = new EnumMap<>(Gear.class);
    private Network.WorkshopState state;
    private Gear viewed;
    private int left, top;

    WorkshopScreen(Network.WorkshopState state) {
        super(t("title"));
        this.state = state;
        viewed = state.loadout().active() == null ? Gear.INDUSTRIAL : state.loadout().active();
    }

    void update(Network.WorkshopState next) {
        state = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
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

    private void button(int x, int y, int w, Component name, Runnable action, boolean enabled) {
        var button = new FluxButton(left + x, top + y, w, 18, name, b -> action.run());
        button.active = enabled;
        addRenderableWidget(button);
    }

    private void request(int action, int rank) {
        PacketDistributor.sendToServer(new Network.WorkshopAction(action, viewed.id, rank));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xA0080D13);
        g.fill(left, top, left + W, top + H, 0xFA121C25);
        g.fill(left + 129, top + 29, left + W - 6, top + H - 7, 0xFF1A2834);
        g.renderOutline(left, top, W, H, 0xFF3D5060);
        g.fill(left + 7, top + 24, left + W - 7, top + 25, ACCENT);
        g.fill(left + 7, top + row(viewed) - 1, left + 129, top + row(viewed) + 19, 0xFF635137);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, title, left + 10, top + 8, ACCENT);
        Component balance = t("balance", Economy.abbreviated(state.coins()));
        g.drawString(font, balance, left + W - font.width(balance) - 9, top + 8, TEXT);
        for (Gear gear : Gear.values()) {
            int y = top + row(gear);
            g.renderItem(icons.get(gear), left + 112, y + 1);
            if (state.loadout().active() == gear) g.fill(left + 8, y + 3, left + 10, y + 15, ACCENT);
        }
        renderDetails(g);
    }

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
