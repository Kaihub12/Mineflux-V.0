package br.com.mineflux.client;

import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.Network;
import br.com.mineflux.net.ServerActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Entrada única em H, no menu M e na mochila. Abrir a tela não encerra a rodada. */
final class ExtractionScreen extends Screen {
    private static final int W = 352, H = 219;
    private String roundId;
    private boolean requested, bonusShown;
    private int left, top;
    private float scale;
    private FluxButton finish;

    private ExtractionScreen() {
        super(text("title"));
        var state = ClientHandlers.mining;
        if (state != null && state.round().active()) roundId = state.round().id();
    }

    static boolean inMines(Minecraft client) {
        return client.level != null && client.level.dimension().equals(MineManager.MINES);
    }

    static void open(Minecraft client) {
        if (inMines(client) && !(client.screen instanceof ExtractionScreen))
            client.setScreen(new ExtractionScreen());
    }

    static Component entryLabel() { return text("options"); }

    private static Component text(String key, Object... args) {
        return RoundScreen.text("exit." + key, args);
    }

    private int px(int value) { return Math.round(value * scale); }

    @Override
    protected void init() {
        scale = Math.max(.1F, Math.min(1F, Math.min((width - 12F) / W, (height - 12F) / H)));
        left = (width - px(W)) / 2;
        top = (height - px(H)) / 2;
        var keep = button(153, text("keep"), this::onClose);
        keep.setTooltip(Tooltip.create(text("keep_tip")));
        finish = button(180, text("finish"), this::requestFinish);
        finish.setTooltip(Tooltip.create(text("finish_tip")));
        updateControls();
        setInitialFocus(keep);
    }

    private FluxButton button(int y, Component label, Runnable action) {
        return addRenderableWidget(new FluxButton(left + px(12), top + px(y), px(W - 24),
                Math.max(1, px(21)), label, button -> action.run()));
    }

    private Network.MineState current() {
        var state = ClientHandlers.mining;
        return state != null && ReceiptJourney.finishMatches(roundId, state.round(), inMines(minecraft)) ? state : null;
    }

    private void updateControls() {
        var state = current();
        finish.active = !requested && state != null;
        bonusShown = state != null && state.veinStatus() == 3;
        finish.setMessage(text(requested ? "sending" : bonusShown ? "finish_without_bonus" : "finish"));
    }

    private void requestFinish() {
        var state = current();
        if (requested || state == null) return;
        // A Veia pode estabilizar entre a atualização do botão e o clique.
        // Não encerre até a escolha mostrar a renúncia ao bônus.
        if (!ReceiptJourney.bonusForfeitAcknowledged(bonusShown, state.veinStatus() == 3)) {
            updateControls();
            return;
        }
        requested = true;
        updateControls();
        // Continua sendo a ação antiga de atalho. Só o servidor reconhece a saída física.
        PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.FINISH, roundId, 0));
    }

    @Override
    public void tick() {
        super.tick();
        if (!inMines(minecraft)) {
            onClose();
            return;
        }
        var state = ClientHandlers.mining;
        // H pode ser acionado antes do primeiro snapshot. Depois de vinculado, nunca passa
        // os controles a uma nova rodada nem reativa o envio após fechar a atual.
        if (state != null && state.round().active()) {
            if (roundId == null) roundId = state.round().id();
            else if (!roundId.equals(state.round().id())) {
                onClose();
                return;
            }
        }
        updateControls();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static Component recommendation(Network.MineState state) {
        var contract = switch (state.veinStatus()) {
            case 2 -> ExtractionDecision.Contract.IN_PROGRESS;
            case 3 -> ExtractionDecision.Contract.CONFIRMED;
            default -> ExtractionDecision.Contract.NONE;
        };
        var next = ExtractionDecision.evaluate(state.round(), state.secondsLeft(), contract);
        return text(switch (next) {
            case CONTINUE -> "time_and_space";
            case EXTRACT_TIME -> "time_short";
            case EXTRACT_CAPACITY -> "full";
            case EXTRACT_CONTRACT -> "bonus_ready";
            case UNAVAILABLE -> "checking";
        });
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FluxUi.backdrop(g, width, height);
        g.pose().pushPose();
        g.pose().translate(left * (1 - scale), top * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        FluxUi.frame(g, left, top, W, H, 0xFF55E8E4);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var state = current();
        g.pose().pushPose();
        g.pose().translate(left * (1 - scale), top * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, title, left + W / 2, top + 9, 0xFF67E8F9);
        if (state == null) {
            line(g, 29, text("checking"), 0xFFB6CBD8);
        } else {
            var round = state.round();
            line(g, 29, text("snapshot", RoundScreen.clock(Math.max(0, state.secondsLeft())), round.used(), round.capacity()), 0xFFE2E8F0);
            line(g, 43, recommendation(state), 0xFFFACC15);
        }
        g.fill(left + 12, top + 59, left + W - 12, top + 60, 0xFF475569);
        line(g, 69, text("physical"), 0xFF67E8F9);
        g.drawWordWrap(font, text("physical_tip"), left + 12, top + 82, W - 24, 0xFFE2E8F0);
        if (state != null && ReceiptJourney.showPhysicalExitReminder(state.round(), true)) {
            Component vein = switch (state.veinStatus()) {
                case 2 -> text("vein_attempt");
                case 3 -> text("vein_bonus", FerroUnstableVein.BONUS);
                default -> RoundScreen.text("next.physical_exit");
            };
            g.drawWordWrap(font, vein, left + 12, top + 105, W - 24, 0xFFFACC15);
        }
        g.drawWordWrap(font, text("keeps_collection"), left + 12, top + 130, W - 24, 0xFFE2E8F0);
        g.pose().popPose();
    }

    private void line(GuiGraphics g, int y, Component line, int color) {
        g.drawString(font, line, left + 12, top + y, color);
    }
}
