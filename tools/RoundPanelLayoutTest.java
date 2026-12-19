package br.com.mineflux.client;

import br.com.mineflux.client.RoundPanelLayout.Context;
import br.com.mineflux.client.RoundPanelLayout.Control;
import br.com.mineflux.client.RoundPanelLayout.Fit;
import br.com.mineflux.client.RoundPanelLayout.Phase;
import java.util.List;

/** Prova a geometria usada pelas telas e a escolha lógica de foco, não o motor gráfico. */
public final class RoundPanelLayoutTest {
    public static void main(String[] args) {
        int[][] screens = {{320, 240}, {240, 180}, {160, 120}, {426, 240}, {640, 360}, {960, 540}};
        int[] phases = {0, RoundPanelLayout.REMINDER_HEIGHT, RoundPanelLayout.GUIDANCE_HEIGHT};
        for (int[] screen : screens) {
            int w = screen[0], h = screen[1];
            for (int extra : phases) {
                Fit wide = RoundPanelLayout.receipt(w, h, extra, true);
                Fit compact = RoundPanelLayout.receipt(w, h, extra, false);
                inside(wide, w, h);
                inside(compact, w, h);
                require(compact.scale() >= wide.scale(), "resumo não reduz texto");
                for (boolean details : new boolean[]{false, true}) {
                    Fit panel = details ? wide : compact;
                    int shift = details ? 0 : RoundPanelLayout.DETAIL_SHIFT;
                    int first = panel.px(162 + extra - shift);
                    int second = panel.px(186 + extra - shift);
                    int last = panel.px(210 + extra - shift);
                    int button = Math.max(1, panel.px(20));
                    require(first > panel.px(23) && first + button <= second && second + button <= last
                            && last + button <= panel.px(panel.height()), "ações sem colidir com topo ou rodapé");
                    require(panel.px(10) + panel.px(138) <= panel.px(156)
                            && panel.px(156) + panel.px(138) <= panel.px(panel.width()), "colunas tocáveis sem sobreposição");
                }
            }
            for (boolean vein : new boolean[]{false, true}) {
                Fit fit = RoundPanelLayout.extraction(w, h, vein);
                inside(fit, w, h);
                int shift = vein ? 0 : RoundPanelLayout.VEIN_BAND;
                int keep = fit.px(RoundPanelLayout.EXTRACTION_KEEP - shift);
                int finish = fit.px(RoundPanelLayout.EXTRACTION_FINISH - shift);
                int ht = Math.max(1, fit.px(RoundPanelLayout.EXTRACTION_BUTTON_H));
                require(keep + ht <= finish && finish + ht <= fit.px(fit.height()), "ações da saída inteiras");
            }
        }
        int guide = RoundPanelLayout.GUIDANCE_HEIGHT;
        var compactActions = RoundPanelLayout.postSaleSlots(false);
        var detailedActions = RoundPanelLayout.postSaleSlots(true);
        require(compactActions.stream().map(RoundPanelLayout.Slot::control).toList().equals(List.of(
                Control.GUIDE, Control.NAVIGATE, Control.WORKSHOP, Control.CURATOR, Control.REPLAY, Control.CLOSE)),
                "resumo vendido só oferece três pares: plano, comparação ou retorno, sem compra");
        require(detailedActions.stream().filter(slot -> slot.control() == Control.UPGRADE).count() == 1
                && detailedActions.getLast().control() == Control.CLOSE,
                "detalhes mantêm a melhoria explícita sem tornar compra o controle inicial");
        for (int[] screen : screens) {
            for (boolean showUpgrade : new boolean[]{false, true}) {
                // O resumo e os detalhes têm a faixa informativa da 0.31, preservada nesta tela.
                int extra = guide + (showUpgrade ? 60 + RoundPanelLayout.EXTRA_UPGRADE_ROW : 27);
                Fit fit = RoundPanelLayout.receipt(screen[0], screen[1], extra, showUpgrade);
                inside(fit, screen[0], screen[1]);
                var displayed = RoundPanelLayout.postSaleSlots(showUpgrade);
                for (var slot : displayed) {
                    int y = slot.y() + guide + (showUpgrade ? 60 : 27 - RoundPanelLayout.DETAIL_SHIFT);
                    int buttonWidth = slot.control() == Control.UPGRADE ? 284 : 138;
                    require(fit.px(slot.x()) + fit.px(buttonWidth) <= fit.px(fit.width())
                            && fit.px(y) + Math.max(1, fit.px(20)) <= fit.px(fit.height()),
                            "controle pós-venda inteiro em cada resolução");
                }
            }
        }
        require(!RoundPanelLayout.preferReceiptDetails(320, 240, guide)
                && RoundPanelLayout.preferReceiptDetails(640, 360, guide), "resumo só por padrão quando o painel encolheria");
        require(RoundPanelLayout.receipt(320, 240, guide, false).scale() > .90F
                && RoundPanelLayout.receipt(320, 240, guide, true).scale() < .70F, "ganho de leitura medido no cálculo");
        require(RoundPanelLayout.extraction(320, 240, true).scale() == 1F, "largura ajusta no GUI lógico de 320");

        var pending = new Context("a", Phase.PENDING, true, false, 1, 300);
        var sold = new Context("a", Phase.SOLD, true, false, 1, 300);
        require(RoundPanelLayout.preferredControl(null, null, pending, false) == Control.CLOSE, "abertura segura");
        require(RoundPanelLayout.preferredControl(Control.SELL, pending, pending, true) == Control.SELL, "mesmo contexto retém foco");
        require(RoundPanelLayout.preferredControl(Control.SELL, pending, sold, true) == Control.CLOSE, "venda não passa foco a outra ação");
        require(RoundPanelLayout.preferredControl(Control.UPGRADE, sold, new Context("a", Phase.SOLD, true, false, 2, 500), true)
                == Control.CLOSE, "novo preço não conserva foco da compra");
        require(RoundPanelLayout.preferredControl(Control.UPGRADE, sold, sold, false) == Control.CLOSE, "botão desabilitado usa retorno seguro");
        require(RoundPanelLayout.preferredControl(Control.REPLAY, sold, new Context("a", Phase.SOLD, false, false, 1, 300), true)
                == Control.CLOSE, "mudança de dimensão não conserva atalho");
        require(RoundPanelLayout.preferredControl(Control.REPLAY, sold, new Context("b", Phase.SOLD, true, false, 1, 300), true)
                == Control.CLOSE, "outra rodada não conserva atalho");
        require(RoundPanelLayout.preferredControl(Control.DETAILS, sold, sold, true) == Control.DETAILS, "toggle conserva foco acessível");
        require(RoundPanelLayout.preferredControl(Control.CURATOR, sold, sold, true) == Control.CURATOR
                && RoundPanelLayout.preferredControl(Control.WORKSHOP, sold, sold, true) == Control.WORKSHOP,
                "redimensionar preserva a intenção de comparar, sem atribuir outro destino ao foco");
        require(RoundPanelLayout.preferredControl(Control.UPGRADE, sold, sold, false) == Control.CLOSE,
                "encolher e ocultar compra volta ao controle seguro");
        require(RoundPanelLayout.resizeControl(Control.UPGRADE) == Control.CLOSE
                && RoundPanelLayout.resizeControl(Control.SELL) == Control.CLOSE
                && RoundPanelLayout.resizeControl(Control.REPLAY) == Control.CLOSE
                && RoundPanelLayout.resizeControl(Control.CURATOR) == Control.CURATOR,
                "resize desfoca ações consequentes mesmo se ainda visíveis, mas mantém navegação");
        require(RoundPanelLayout.returnExtractionFocus(false, true, true)
                && !RoundPanelLayout.returnExtractionFocus(true, true, true)
                && !RoundPanelLayout.returnExtractionFocus(false, true, false), "bônus novo reorienta só quem estava no atalho");
        System.out.println("Recibo/Extração: seis viewports, três pares pós-venda, compra só em Detalhes, foco seguro e novo bônus.");
    }

    private static void inside(Fit panel, int width, int height) {
        require(panel.left() >= 5 && panel.top() >= 5 && panel.left() + panel.px(panel.width()) <= width - 5
                && panel.top() + panel.px(panel.height()) <= height - 5, "painel dentro da área útil");
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
