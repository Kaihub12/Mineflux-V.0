package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.ExpeditionGuide;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class GuideScreen extends Screen {
    private static final Component PATCH_NOTES = Component.translatable("guide.mineflux.patch_notes");
    private static final Component TUTORIAL = Component.translatable("guide.mineflux.tutorial");
    private final Screen parent;
    private final List<Component> history;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private boolean tutorial;
    private ExpeditionGuide.Guidance guidance;
    private int page;
    private int pageSize;
    private int left, top, panelWidth, panelHeight;

    GuideScreen(Screen parent, boolean tutorial) {
        super(PATCH_NOTES);
        this.parent = parent;
        this.tutorial = tutorial;
        history = readHistory();
    }

    private static List<Component> readHistory() {
        var id = MineFlux.id("changelog.md");
        try (var reader = net.minecraft.client.Minecraft.getInstance().getResourceManager().openAsReader(id)) {
            return reader.lines().filter(line -> !line.equals("# Changelog")).<Component>map(line -> {
                if (line.startsWith("## ")) return Component.literal(line.substring(3)).withColor(0x67E8F9);
                return Component.literal(line.replace("`", ""));
            }).toList();
        } catch (IOException | java.io.UncheckedIOException error) {
            return List.of(Component.translatable("guide.mineflux.history_missing"));
        }
    }

    @Override
    protected void init() {
        panelWidth = Math.max(1, Math.min(430, width - 12));
        panelHeight = Math.max(1, Math.min(280, height - 12));
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        pageSize = Math.max(1, (panelHeight - 76) / 11);
        lines.clear();
        guidance = currentGuidance(minecraft);
        List<Component> content = tutorial ? List.of(
                Component.translatable("guide.mineflux.current_route").withColor(0x67E8F9),
                detail(guidance),
                Component.empty(),
                Component.translatable("guide.mineflux.step_hub", ClientSetup.hubKey()),
                Component.empty(),
                Component.translatable("guide.mineflux.step_portal", ClientSetup.menuKey()),
                Component.empty(),
                Component.translatable("guide.mineflux.step_mine", ClientSetup.roundKey()),
                Component.empty(),
                Component.translatable("guide.mineflux.step_sell", ClientSetup.roundKey()),
                Component.empty(),
                Component.translatable("guide.mineflux.step_upgrade")) : history;
        for (Component line : content) {
            if (line.getString().isEmpty()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(line, Math.max(1,panelWidth - 28)));
        }
        page = Math.clamp(page, 0, pageCount() - 1);
        button(left + 8, top + 10, Math.max(1,(panelWidth-24)/2), PATCH_NOTES, () -> tab(false), tutorial);
        button(left+panelWidth/2+4, top + 10, Math.max(1,(panelWidth-24)/2), TUTORIAL, () -> tab(true), !tutorial);
        int footer = top + panelHeight - 27;
        button(left + 12, footer, 26, Component.literal("<"), () -> move(-1), page > 0);
        button(left + 44, footer, 26, Component.literal(">"), () -> move(1), page + 1 < pageCount());
        button(left + Math.max(12, panelWidth - 94), footer, Math.min(82, Math.max(1, panelWidth - 24)), Component.translatable("gui.done"), this::onClose, true);
        if(tutorial && guidance.action()!=ExpeditionGuide.Action.NONE && panelWidth>=228){
            var action=guidance.action();
            int available=panelWidth-204;
            int actionWidth=Math.min(114,available);
            button(left+panelWidth-98-actionWidth,footer,actionWidth,
                    Component.translatable(actionKey(action,actionWidth>=98)), () -> request(action),true);
        }
    }

    static ExpeditionGuide.Guidance currentGuidance(Minecraft mc){
        var player=mc.player;
        var level=mc.level;
        var state=ClientHandlers.mining;
        if(player==null || level==null)return ExpeditionGuide.resolve(ExpeditionGuide.Place.HUB,null,0,0);
        var place=level.dimension()==HubManager.HUB?ExpeditionGuide.Place.HUB
                :level.dimension()==MineManager.MINES?ExpeditionGuide.Place.MINE:ExpeditionGuide.Place.OTHER;
        return ExpeditionGuide.resolve(place,state==null?null:state.round(),player.getBlockX(),player.getBlockZ());
    }

    static Component detail(ExpeditionGuide.Guidance guidance){
        return Component.translatable("guide.mineflux.route."+guidance.route().name().toLowerCase(Locale.ROOT));
    }

    private static String actionKey(ExpeditionGuide.Action action,boolean wide){
        return switch(action){
            case ENTER_HUB -> wide?"guide.mineflux.to_plaza":"guide.mineflux.plaza_short";
            case OPEN_RECEIPT -> wide?"guide.mineflux.open_receipt":"guide.mineflux.receipt_short";
            case NONE -> throw new IllegalArgumentException("O passo não oferece botão");
        };
    }

    private void request(ExpeditionGuide.Action expected){
        if(currentGuidance(minecraft).action()!=expected)return;
        if(expected==ExpeditionGuide.Action.NONE)return;
        int action=expected==ExpeditionGuide.Action.ENTER_HUB?HubLayout.Sector.PLAZA.ordinal():ServerActions.SHOW_ROUND;
        // GuideScreen pausa a fila de recibos; feche antes de solicitar a tela autorizada pelo servidor.
        minecraft.setScreen(null);
        PacketDistributor.sendToServer(new Network.Action(action));
    }

    @Override public void tick(){
        if(tutorial && !currentGuidance(minecraft).equals(guidance))rebuildWidgets();
    }

    private int pageCount() {
        return Math.max(1, (lines.size() + pageSize - 1) / pageSize);
    }

    private void tab(boolean tutorial) {
        this.tutorial = tutorial;
        page = 0;
        rebuildWidgets();
    }

    private void move(int delta) {
        page += delta;
        rebuildWidgets();
    }

    private void button(int x, int y, int width, Component title, Runnable action, boolean active) {
        var button = new FluxButton(x, y, Math.min(width, Math.max(1, this.width - x - 4)), Math.min(18, Math.max(12, this.height - y - 2)), title, b -> action.run());
        button.active = active;
        addRenderableWidget(button);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(graphics,width,height);
        FluxUi.frame(graphics,left,top,panelWidth,panelHeight,0xFF55E8E4);
        graphics.fill(left + 12, top + 35, left + panelWidth - 12, top + 36, 0xFF22D3EE);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int start = page * pageSize;
        for (int row = 0; row < pageSize && start + row < lines.size(); row++) {
            graphics.drawString(font, lines.get(start + row), left + 14, top + 44 + row * 11, 0xFFE2E8F0);
        }
        graphics.drawString(font, (page + 1) + " / " + pageCount(), left + 80,
                top + panelHeight - 22, 0xFFCBD5E1);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return true; }
}
