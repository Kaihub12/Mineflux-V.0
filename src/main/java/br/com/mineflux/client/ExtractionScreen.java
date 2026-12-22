package br.com.mineflux.client;

import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.StrataSample;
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
    private static final int SAMPLE_BAND = 33, RIM_BAND = 26;
    private static final int LOSE_VEIN_BONUS = 1, ABANDON_VEIN = 2, NO_SAMPLE_SEAL = 4;
    private String roundId;
    private boolean requested, veinBand, sampleBand, rimBand;
    private int shortcutWarnings, presentedWarnings;
    private RoundPanelLayout.Fit panel;
    private int left, top;
    private float scale;
    private FluxButton keep, finish;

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
        var state = current();
        veinBand = state == null || ReceiptJourney.showPhysicalExitReminder(state.round(), true);
        sampleBand = hasSample(state);
        panel = RoundPanelLayout.extraction(width, height, veinBand);
        rimBand = canReturnToRim(state);
        if (sampleBand || rimBand) {
            int logicalHeight = panel.height() + (sampleBand ? SAMPLE_BAND : 0) + (rimBand ? RIM_BAND : 0);
            float fit = Math.min(panel.scale(), Math.max(1, height - 12) / (float) logicalHeight);
            panel = new RoundPanelLayout.Fit(panel.width(), logicalHeight,
                    (width - Math.round(panel.width() * fit)) / 2,
                    (height - Math.round(logicalHeight * fit)) / 2, fit);
        }
        scale = panel.scale();
        left = panel.left();
        top = panel.top();
        int shift = (sampleBand ? SAMPLE_BAND : 0) - (veinBand ? 0 : RoundPanelLayout.VEIN_BAND);
        keep = button(RoundPanelLayout.EXTRACTION_KEEP + shift, text("keep"), this::onClose);
        keep.setTooltip(Tooltip.create(text("keep_tip")));
        if(rimBand) {
            var rim=button(RoundPanelLayout.EXTRACTION_FINISH+shift, Component.translatable("round.mineflux.rim.button"), this::requestRim);
            rim.setTooltip(Tooltip.create(Component.translatable("round.mineflux.rim.tip")));
        }
        finish = button(RoundPanelLayout.EXTRACTION_FINISH + shift + (rimBand ? RIM_BAND : 0), text("finish"), this::requestFinish);
        finish.setTooltip(Tooltip.create(text("finish_tip")));
        presentedWarnings = 0;
        updateControls();
        setInitialFocus(keep);
    }

    private FluxButton button(int y, Component label, Runnable action) {
        return addRenderableWidget(new FluxButton(left + px(12), top + px(y), Math.max(1, px(panel.width() - 24)),
                Math.max(1, px(RoundPanelLayout.EXTRACTION_BUTTON_H)), label, button -> action.run()));
    }

    private Network.MineState current() {
        var state = ClientHandlers.mining;
        return state != null && ReceiptJourney.finishMatches(roundId, state.round(), inMines(minecraft)) ? state : null;
    }

    private static boolean hasSample(Network.MineState state) {
        return state != null && StrataSample.active(state.strataSample());
    }

    private static int warningsFor(Network.MineState state) {
        if (state == null) return 0;
        int warnings = switch (state.veinStatus()) {
            case FerroUnstableVein.HUD_STABILIZED -> LOSE_VEIN_BONUS;
            case FerroUnstableVein.HUD_IN_PROGRESS -> ABANDON_VEIN;
            default -> 0;
        };
        if (hasSample(state) && !StrataSample.complete(state.strataSample())) warnings |= NO_SAMPLE_SEAL;
        return warnings;
    }

    private void updateControls() {
        var state = current();
        finish.active = !requested && state != null;
        int warnings = warningsFor(state);
        if (warnings != shortcutWarnings) {
            // Enter não confirma uma perda recém-sincronizada ou herdada do rótulo anterior.
            if ((warnings & ~shortcutWarnings) != 0 && getFocused() == finish) setInitialFocus(keep);
            presentedWarnings = 0;
            shortcutWarnings = warnings;
        }
        String key = switch (warnings) {
            case LOSE_VEIN_BONUS -> "finish_without_bonus";
            case LOSE_VEIN_BONUS | NO_SAMPLE_SEAL -> "finish_no_bonus_or_seal";
            case ABANDON_VEIN -> "finish_abandon_vein";
            case ABANDON_VEIN | NO_SAMPLE_SEAL -> "finish_abandon_both";
            case NO_SAMPLE_SEAL -> "finish_without_seal";
            default -> "finish";
        };
        Component label = text(requested ? "sending" : key);
        if (!label.equals(finish.getMessage())) finish.setMessage(label);
    }

    private boolean canReturnToRim(Network.MineState s) {
        var p=minecraft.player;
        return s!=null && p!=null && s.chamberX()!=Integer.MIN_VALUE
                && !p.isCreative() && !p.isSpectator() && p.isAlive() && !p.isPassenger()
                && br.com.mineflux.core.RimRescue.eligible(s.round(),roundId,s.secondsLeft(),p.getBlockX()-s.chamberX(),p.getBlockY(),p.getBlockZ());
    }

    private void requestRim() {
        if(requested || !canReturnToRim(current()))return;
        PacketDistributor.sendToServer(new Network.RoundAction(ServerActions.RETURN_TO_RIM,roundId,0));
        onClose();
    }

    private void requestFinish() {
        var state = current();
        if (requested || state == null) return;
        // Outra condição pode aparecer entre o clique e o último quadro desenhado.
        // Não envie até apresentar as consequências atuais (inclusive para o mouse).
        if ((warningsFor(state) & ~presentedWarnings) != 0) {
            updateControls();
            setInitialFocus(keep);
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
            if (roundId == null) {
                roundId = state.round().id();
                // Abriu antes da primeira atualização: use agora a altura real da mina.
                rebuildWidgets();
                return;
            }
            else if (!roundId.equals(state.round().id())) {
                onClose();
                return;
            }
        }
        if (sampleBand != hasSample(current()) || rimBand != canReturnToRim(current())) {
            rebuildWidgets();
            return;
        }
        updateControls();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static Component recommendation(Network.MineState state) {
        var contract = switch (state.veinStatus()) {
            case FerroUnstableVein.HUD_IN_PROGRESS -> ExtractionDecision.Contract.IN_PROGRESS;
            case FerroUnstableVein.HUD_STABILIZED -> ExtractionDecision.Contract.CONFIRMED;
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
        FluxUi.frame(g, left, top, panel.width(), panel.height(), 0xFF55E8E4);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        // Só aceite a perda depois de a nova opção ter sido desenhada, inclusive no mouse.
        presentedWarnings = finish.active ? shortcutWarnings : 0;
        var state = current();
        int contentWidth = panel.width() - 24;
        g.pose().pushPose();
        g.pose().translate(left * (1 - scale), top * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, title, left + panel.width() / 2, top + 8, 0xFF67E8F9);
        if (state == null) {
            line(g, 24, text("checking"), 0xFFB6CBD8);
        } else {
            var round = state.round();
            line(g, 24, text("snapshot", RoundScreen.clock(Math.max(0, state.secondsLeft())), round.used(), round.capacity()), 0xFFE2E8F0);
            line(g, 36, recommendation(state), 0xFFFACC15);
        }
        g.fill(left + 12, top + 49, left + panel.width() - 12, top + 50, 0xFF475569);
        line(g, 56, text("physical"), 0xFF67E8F9);
        g.drawWordWrap(font, text("physical_tip"), left + 12, top + 68, contentWidth, 0xFFE2E8F0);
        if (state != null && ReceiptJourney.showPhysicalExitReminder(state.round(), true)) {
            Component vein = switch (state.veinStatus()) {
                case FerroUnstableVein.HUD_IN_PROGRESS -> text("vein_attempt");
                case FerroUnstableVein.HUD_STABILIZED -> text("vein_bonus", FerroUnstableVein.BONUS);
                case FerroUnstableVein.HUD_OFFERED -> text("vein_offered_exit");
                default -> text("vein_no_confirmed_bonus");
            };
            g.drawWordWrap(font, vein, left + 12, top + 92, contentWidth, 0xFFFACC15);
        }
        int y = top + 116 - (veinBand ? 0 : RoundPanelLayout.VEIN_BAND);
        if (sampleBand && hasSample(state)) {
            int status = state.strataSample();
            boolean sealed = StrataSample.complete(status);
            g.drawWordWrap(font, text(sealed ? "sample_sealed" : "sample_unfinished", StrataSample.count(status)),
                    left + 12, y, contentWidth, sealed ? 0xFF86EFAC : 0xFFC4B5FD);
        }
        g.drawWordWrap(font, text("keeps_collection"), left + 12,
                y + (sampleBand ? SAMPLE_BAND : 0), contentWidth, 0xFFE2E8F0);
        g.pose().popPose();
    }

    private void line(GuiGraphics g, int y, Component line, int color) {
        g.drawString(font, line, left + 12, top + y, color);
    }
}
