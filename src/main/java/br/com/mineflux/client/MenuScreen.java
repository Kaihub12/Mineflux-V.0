package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.Economy;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Menu dos NPCs. GUIDE também é o menu principal (tecla M). */
public class MenuScreen extends Screen {
    private static final int W = 440;
    private static final int H = 250;
    private final HubLayout.Role role;
    private int left;
    private int top;
    private float uiScale = 1.0f;
    private int sx(int value) { return Math.round(value * uiScale); }

    public MenuScreen(HubLayout.Role role) {
        super(Component.translatable("npc.mineflux." + role.name().toLowerCase(Locale.ROOT)));
        this.role = role;
    }

    @Override
    protected void init() {
        uiScale = Math.max(0.1f, Math.min(1.0f, Math.min((width - 12) / (float) W, (height - 12) / (float) H)));
        left = (width - sx(W)) / 2;
        top = (height - sx(H)) / 2;
        boolean inHub = minecraft.level != null && minecraft.level.dimension() == HubManager.HUB;
        if (role == HubLayout.Role.GUIDE) {
            int y = top + sx(30);
            if (inHub) {
                for (HubLayout.Sector sector : HubLayout.Sector.values()) {
                    int i=sector.ordinal();
                    addRenderableWidget(new FluxButton(left+sx(20+(i%2)*205),y+sx((i/2)*23),sx(195),Math.max(12,sx(19)),Component.translatable("sector.mineflux."+sector.name().toLowerCase(Locale.ROOT)),b->action(i)));
                }
                y += sx(((HubLayout.Sector.values().length+1)/2)*23);
                addRenderableWidget(new FluxButton(left + sx(30), y, sx(W - 60), Math.max(12,sx(19)),
                        Component.translatable("progression.mineflux.menu"), b ->
                        PacketDistributor.sendToServer(new Network.ProgressionAction(0, "", 0))));
                y += 23;
                addRenderableWidget(new FluxButton(left + sx(20), y, sx(106), Math.max(12,sx(19)),
                        Component.translatable("menu.mineflux.leave"), b -> action(ServerActions.LEAVE)));
                addRenderableWidget(new FluxButton(left + sx(134), y, sx(106), Math.max(12,sx(19)),
                        RoundScreen.text("title"), b -> action(ServerActions.SHOW_ROUND)));
                addRenderableWidget(new FluxButton(left+sx(248),y,sx(172),Math.max(12,sx(19)),Component.translatable("training.mineflux.title"),b->minecraft.setScreen(new TrainingScreen(this))));
            } else {
                button(y, "menu.mineflux.go_hub", HubLayout.Sector.PLAZA.ordinal());
                button(y + sx(23), "round.mineflux.title", ServerActions.SHOW_ROUND);
            }
        } else if (role == HubLayout.Role.OPERATOR) {
            for (MineLayout.Mine mine : MineLayout.Mine.values()) {
                long cost = ClientHandlers.mining == null ? mine.unlockCost
                        : ClientHandlers.mining.unlockCosts().get(mine.ordinal());
                boolean levelReady=ClientHandlers.level>=ProgressionCatalog.requiredLevelMine(mine.ordinal());
                boolean open = levelReady && (cost == 0 || mine.unlockedBy(ClientHandlers.unlocked));
                Component label = !levelReady ? Component.translatable("progression.mineflux.mine_locked",
                        ProgressionCatalog.requiredLevelMine(mine.ordinal())) : open ? Component.translatable("menu.mineflux.enter")
                        : Component.translatable("menu.mineflux.unlock", Economy.abbreviated(cost));
                int action = (open ? ServerActions.ENTER_MINE : ServerActions.UNLOCK_MINE) + mine.ordinal();
                int col=mine.ordinal()%2;
                FluxButton button = new FluxButton(left + sx(10 + col*215 + 116), cardY(mine) + sx(4), sx(90), Math.max(12,sx(18)), label, b -> {
                    PacketDistributor.sendToServer(new Network.Action(action));
                    if (open) onClose();
                });
                button.active = levelReady && (open || ClientHandlers.coins >= cost);
                addRenderableWidget(button);
            }
        }
        if (role == HubLayout.Role.GUIDE) {
            addRenderableWidget(new FluxButton(left + sx(190), top + sx(H - 26), sx(76), Math.max(12,sx(18)),
                    Component.translatable("guide.mineflux.tutorial"), b -> minecraft.setScreen(new GuideScreen(this, true))));
            addRenderableWidget(new FluxButton(left + sx(274), top + sx(H - 26), sx(96), Math.max(12,sx(18)),
                    Component.literal("Patch Notes"), b -> minecraft.setScreen(new GuideScreen(this, false))));
        }
        addRenderableWidget(new FluxButton(left + sx(80), top + sx(H - 26), sx(100), Math.max(12,sx(18)),
                Component.translatable("gui.done"), b -> onClose()));
    }

    private void button(int y, String key, int action) {
        addRenderableWidget(new FluxButton(left + sx(30), y, sx(W - 60), Math.max(12,sx(19)), Component.translatable(key), b -> action(action)));
    }

    private void action(int action) {
        PacketDistributor.sendToServer(new Network.Action(action));
        onClose();
    }

    /** Chamado quando o perfil muda com o menu aberto. */
    void refresh() {
        rebuildWidgets();
    }

    private int cardY(MineLayout.Mine mine) {
        return top + sx(32 + (mine.ordinal()/2) * 46);
    }

    private void renderMines(GuiGraphics g) {
        for (MineLayout.Mine mine : MineLayout.Mine.values()) {
            int y = top + 32 + (mine.ordinal()/2) * 46;
            String key = mine.name().toLowerCase(Locale.ROOT);
            int color = mineColor(mine);
            int x=left+20+(mine.ordinal()%2)*215;
            g.drawString(font, Component.translatable("mine.mineflux." + key), x, y + 6, color);
            g.drawString(font, Component.translatable("mine.mineflux." + key + ".info"), x, y + 27, 0xFF94A3B8);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x80000000);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        g.fill(left, top, left + W, top + H, 0xF00F172A);
        g.fill(left, top, left + W, top + 22, 0xFF111C30);
        g.fill(left, top + 22, left + W, top + 23, 0xFF22D3EE);
        g.renderOutline(left, top, W, H, 0xFF334155);
        if (role == HubLayout.Role.OPERATOR) {
            for (MineLayout.Mine mine : MineLayout.Mine.values()) {
                int y = top + 32 + (mine.ordinal()/2) * 46;
                int x=left+10+(mine.ordinal()%2)*215;
                g.fill(x, y, x + 205, y + 40, 0xFF172033);
                g.fill(x, y, x + 3, y + 40, mineColor(mine));
            }
        }
        g.pose().popPose();
    }

    private static int mineColor(MineLayout.Mine mine) {
        return switch(mine.ordinal()) {
            case 0 -> 0xFFCBD5E1; case 1,5 -> 0xFFC084FC; case 2 -> 0xFFFB923C;
            case 3 -> 0xFF7DD3FC; case 4 -> 0xFF86EFAC; case 6 -> 0xFFD8B4FE; default -> 0xFF22D3EE;
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        g.drawCenteredString(font, title, left + W / 2, top + 7, 0xFF22D3EE);
        switch (role) {
            case OPERATOR -> renderMines(g);
            case CURATOR -> g.drawWordWrap(font,
                    Component.translatable("menu.mineflux.info." + role.name().toLowerCase(Locale.ROOT)),
                    left + 16, top + 40, W - 32, 0xFFCBD5E1);
            default -> {}
        }
        g.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
