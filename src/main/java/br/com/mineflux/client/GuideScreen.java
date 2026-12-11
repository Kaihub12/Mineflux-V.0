package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class GuideScreen extends Screen {
    private static final Component PATCH_NOTES = Component.literal("Patch Notes");
    private static final Component TUTORIAL = Component.translatable("guide.mineflux.tutorial");
    private final Screen parent;
    private final List<Component> history;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private boolean tutorial;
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
        panelWidth = Math.min(430, width - 16);
        panelHeight = Math.min(280, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        pageSize = Math.max(1, (panelHeight - 76) / 11);
        lines.clear();
        List<Component> content = tutorial ? List.of(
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
            else lines.addAll(font.split(line, panelWidth - 28));
        }
        page = Math.clamp(page, 0, pageCount() - 1);
        button(left + 12, top + 10, 100, PATCH_NOTES, () -> tab(false), tutorial);
        button(Math.min(left + 118, Math.max(left + 12, left + panelWidth - 112)), top + 10, Math.min(100, Math.max(1, panelWidth - 24)), TUTORIAL, () -> tab(true), !tutorial);
        int footer = top + panelHeight - 27;
        button(left + 12, footer, 26, Component.literal("<"), () -> move(-1), page > 0);
        button(left + 44, footer, 26, Component.literal(">"), () -> move(1), page + 1 < pageCount());
        button(left + Math.max(12, panelWidth - 94), footer, Math.min(82, Math.max(1, panelWidth - 24)), Component.translatable("gui.done"), this::onClose, true);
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
        graphics.fill(0, 0, width, height, 0xB0080D13);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFA101A28);
        graphics.renderOutline(left, top, panelWidth, panelHeight, 0xFF334155);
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
