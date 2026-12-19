package br.com.mineflux.client;

import br.com.mineflux.core.HubLayout;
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
                y += sx(23);
                addRenderableWidget(new FluxButton(left + sx(20), y, sx(106), Math.max(12,sx(19)),
                        Component.translatable("menu.mineflux.leave"), b -> action(ServerActions.LEAVE)));
                addRenderableWidget(new FluxButton(left + sx(134), y, sx(106), Math.max(12,sx(19)),
                        RoundScreen.text("title"), b -> action(ServerActions.SHOW_ROUND)));
            } else {
                if (ExtractionScreen.inMines(minecraft)) {
                    addRenderableWidget(new FluxButton(left + sx(30), y, sx(W - 60), Math.max(12,sx(19)),
                            ExtractionScreen.entryLabel(), b -> ExtractionScreen.open(minecraft)));
                } else {
                    button(y, "menu.mineflux.go_hub", HubLayout.Sector.PLAZA.ordinal());
                }
                button(y + sx(23), "round.mineflux.title", ServerActions.SHOW_ROUND);
            }
        }
        if (role == HubLayout.Role.GUIDE) {
            addRenderableWidget(new FluxButton(left + sx(18), top + sx(192), sx(132), Math.max(12,sx(19)),
                    Component.translatable("guide.mineflux.see_route"), b -> minecraft.setScreen(new GuideScreen(this,true))));
            addRenderableWidget(new FluxButton(left + sx(8), top + sx(H - 26), sx(68), Math.max(12,sx(18)),
                    Component.translatable("performance.mineflux.menu"), b -> minecraft.setScreen(new PerformanceScreen(this))));
            addRenderableWidget(new FluxButton(left + sx(190), top + sx(H - 26), sx(76), Math.max(12,sx(18)),
                    Component.translatable("guide.mineflux.tutorial"), b -> minecraft.setScreen(new GuideScreen(this, true))));
            addRenderableWidget(new FluxButton(left + sx(274), top + sx(H - 26), sx(96), Math.max(12,sx(18)),
                    Component.translatable("guide.mineflux.patch_notes"), b -> minecraft.setScreen(new GuideScreen(this, false))));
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

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g,width,height);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        FluxUi.frame(g,left,top,W,H,0xFF55E8E4);
        g.fill(left, top + 22, left + W, top + 23, 0xFF22D3EE);
        if (role == HubLayout.Role.GUIDE) FluxUi.tile(g,left+10,top+146,W-20,70,0xFF55E8E4);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(left * (1 - uiScale), top * (1 - uiScale), 0);
        g.pose().scale(uiScale, uiScale, 1.0f);
        g.drawCenteredString(font, title, left + W / 2, top + 7, 0xFF22D3EE);
        switch (role) {
            case GUIDE -> {
                g.drawString(font,Component.translatable("guide.mineflux.current_route"),left+18,top+153,0xFF67E8F9);
                g.drawWordWrap(font,GuideScreen.detail(GuideScreen.currentGuidance(minecraft)),left+18,top+166,W-40,0xFFE2E8F0);
            }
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
