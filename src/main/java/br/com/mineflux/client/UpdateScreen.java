package br.com.mineflux.client;

import java.util.concurrent.CancellationException;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Owned by a particular title screen. Leaving it cancels any uncommitted install. */
final class UpdateScreen extends Screen {
    private enum State { OFFER, DOWNLOAD, VERIFY, PREPARE, ERROR }
    private static final int ACCENT = 0xFF65E3C1, TEXT = 0xFFF2F6FF;
    private final Screen parent;
    private final MineFluxUpdater.Offer offer;
    private State state = State.OFFER;
    private Thread worker;
    volatile boolean cancelled;
    volatile long received;

    UpdateScreen(Screen parent, MineFluxUpdater.Offer offer) {
        super(t("title"));
        this.parent = parent;
        this.offer = offer;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("update.mineflux." + key, args);
    }

    private Component versions() { return t("versions", offer.local().version(), offer.release().version()); }
    private Component message() {
        return switch (state) {
            case OFFER -> t(offer.relaunch() ? "auto" : "manual");
            case DOWNLOAD -> t("download", Math.min(100, received * 100L / offer.release().size()));
            case VERIFY -> t("verifying");
            case PREPARE -> t("preparing");
            case ERROR -> t("error");
        };
    }
    @Override public Component getNarrationMessage() {
        var summary = title.copy().append(". ").append(versions()).append(". ").append(message());
        return state == State.OFFER ? summary.append(" ").append(t("server")) : summary;
    }

    private int serverLines() { return font.split(t("server"), innerWidth()).size(); }
    private int panelWidth() { return Math.min(360, Math.max(80, width - 16)); }
    private int innerWidth() { return panelWidth() - 24; }
    // Reserve the height of the longer initial prompt, so progress does not move the buttons.
    private int panelHeight() {
        int titleLines = font.split(title, innerWidth()).size();
        int bodyLines = Math.max(2, font.split(t(offer.relaunch() ? "auto" : "manual"), innerWidth()).size());
        return 80 + 11 * (titleLines + bodyLines + serverLines());
    }
    @Override protected void init() {
        int buttonY = (height + panelHeight()) / 2 - 32;
        int x = (width - innerWidth()) / 2, half = (innerWidth() - 6) / 2;
        if (state == State.OFFER) {
            addRenderableWidget(new FluxButton(x, buttonY, half, 20, t("yes"), b -> accept()));
            var later = addRenderableWidget(new FluxButton(x + half + 6, buttonY, half, 20, t("later"), b -> onClose()));
            setInitialFocus(later);
        } else {
            addRenderableWidget(new FluxButton(x, buttonY, innerWidth(), 20,
                    t(state == State.ERROR ? "back" : "cancel"), b -> onClose()));
        }
    }

    private void accept() {
        if (state != State.OFFER || cancelled || minecraft.screen != this || !MineFluxUpdater.atMenu(minecraft)) return;
        state = State.DOWNLOAD;
        rebuildWidgets();
        worker = MineFluxUpdater.download(minecraft, this, offer);
    }
    void verifying() { if (state == State.DOWNLOAD) state = State.VERIFY; }
    void preparing() { if (state == State.VERIFY || state == State.DOWNLOAD) state = State.PREPARE; }
    void failed() { state = State.ERROR; rebuildWidgets(); }
    void checkCancelled() {
        if (cancelled || Thread.currentThread().isInterrupted()) throw new CancellationException();
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() {
        cancelled = true;
        if (worker != null) worker.interrupt();
        super.removed();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float tick) {
        // Draw the menu and card together, immediately before the buttons.
    }
    @Override public void render(GuiGraphics g, int mx, int my, float tick) {
        super.renderBackground(g, mx, my, tick);
        int w = panelWidth(), h = panelHeight(), x = (width - w) / 2, y = (height - h) / 2;
        FluxUi.frame(g, x, y, w, h, ACCENT);
        x += 12; y += 12;
        for (var line : font.split(title, innerWidth())) {
            g.drawString(font, line, x, y, TEXT);
            y += 11;
        }
        g.drawString(font, versions(), x, y + 2, ACCENT);
        y += 21;
        for (var line : font.split(message(), innerWidth())) {
            g.drawString(font, line, x, y, state == State.ERROR ? 0xFFFFB6A6 : TEXT);
            y += 11;
        }
        if (state == State.OFFER) {
            y += 4;
            for (var line : font.split(t("server"), innerWidth())) {
                g.drawString(font, line, x, y, 0xFFBCCBDA);
                y += 11;
            }
        }
        if (state == State.DOWNLOAD || state == State.VERIFY || state == State.PREPARE) {
            int barY = (height + h) / 2 - 43;
            g.fill(x, barY, x + innerWidth(), barY + 3, 0xFF425260);
            g.fill(x, barY, x + (int) (innerWidth() * Math.min(received, offer.release().size()) / offer.release().size()),
                    barY + 3, ACCENT);
        }
        super.render(g, mx, my, tick);
    }
}
