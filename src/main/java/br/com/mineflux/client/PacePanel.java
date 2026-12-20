package br.com.mineflux.client;

import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.ProgressStrip;
import br.com.mineflux.core.ProgressionPace;
import br.com.mineflux.core.ProgressionPace.Goal;
import br.com.mineflux.core.ProgressionPace.Report;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Painel somente de leitura, no mesmo espaço lógico das outras abas de Talentos. */
final class PacePanel {
    private static final int TEXT = 0xFFE2E8F0, MUTED = 0xFF9FB2C2, CYAN = 0xFF22D3EE, GOLD = 0xFFFACC15;
    private static Component t(String key, Object... args) {
        return Component.translatable("progression.mineflux.pace." + key, args);
    }

    private static Component mine(Mine mine) {
        return Component.translatable("mine.mineflux." + mine.name().toLowerCase(Locale.ROOT) + ".short");
    }

    private static String rate(double value) {
        return value >= 1000 ? HudNumber.shortValue(value) : HudNumber.format("%.1f", value);
    }

    static void render(GuiGraphics g, Font font, int left, int top, Report report, long xp, long needed) {
        int x = left + 16, right = left + 294;
        var rows = report.history();
        g.drawString(font, t("history", rows.size(), ProgressionPace.WINDOW), x, top + 64, CYAN);
        g.drawString(font, t("projection"), right, top + 64, CYAN);
        if (rows.isEmpty()) {
            g.drawWordWrap(font, t("empty"), x, top + 95, 242, TEXT);
        } else {
            g.drawString(font, t("rates", rate(report.xpPerMinute()), rate(report.unitsPerMinute())), x, top + 87, TEXT);
            g.drawString(font, t("totals", HudNumber.shortValue(report.xp()), time(report.seconds())), x, top + 105, MUTED);
            double peak = rows.stream().mapToDouble(ProgressionPace.Sample::xpPerMinute).max().orElse(0);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.get(i);
                int y = top + 131 + i * 29;
                int color = i == 0 ? CYAN : MUTED;
                g.drawString(font, mine(row.mine()), x, y, color);
                g.drawString(font, time(row.seconds()), x + 75, y, TEXT);
                Component amount = t("rate", rate(row.xpPerMinute()));
                g.drawString(font, amount, x + 244 - font.width(amount), y, TEXT);
                g.fill(x, y + 13, x + 244, y + 16, 0xFF334155);
                if (row.xp() > 0) {
                    int fill = Math.max(1, (int)Math.round(244 * row.xpPerMinute() / peak));
                    g.fill(x, y + 13, x + fill, y + 16, color);
                }
            }
            g.drawString(font, t("latest"), x, top + 284, MUTED);
        }
        if (report.nextLevel() != null) {
            g.drawString(font, t("level", report.nextLevel().level(), ProgressStrip.percent(xp, needed)), right, top + 87, TEXT);
            g.fill(right, top + 103, right + 244, top + 108, 0xFF334155);
            g.fill(right, top + 103, right + ProgressStrip.fill(xp, needed, 244), top + 108, CYAN);
            forecast(g, font, right, top + 117, report, report.nextLevel());
        }
        var goal = report.nextMine();
        if (goal == null) {
            g.drawWordWrap(font, t("all_mines"), right, top + 168, 244, GOLD);
        } else {
            g.drawString(font, t("gate", mine(goal.mine()), goal.level()), right, top + 168, GOLD);
            forecast(g, font, right, top + 186, report, goal);
        }
        String hint = rows.isEmpty() ? "first" : report.xp() == 0 ? "no_xp"
                : !report.canEstimate() ? "short" : rows.getFirst().full() ? "full" : "improve";
        g.drawWordWrap(font, t(hint), right, top + 242, 244, TEXT);
        g.drawWordWrap(font, t("note"), x, top + 317, 528, MUTED);
    }

    private static void forecast(GuiGraphics g, Font font, int x, int y, Report report, Goal goal) {
        g.drawString(font, t("missing", HudNumber.shortValue(goal.remaining())), x, y, MUTED);
        if (report.canEstimate()) {
            Component estimate = t("estimate", time(report.secondsTo(goal)), HudNumber.shortValue(report.roundsTo(goal)));
            g.drawWordWrap(font, estimate, x, y + 14, 244, CYAN);
        }
    }

    private static String time(long seconds) {
        if (seconds < 3600) return HudNumber.format("%d:%02d", seconds / 60, seconds % 60);
        return HudNumber.format("%dh %02dm", seconds / 3600, seconds / 60 % 60);
    }

    private PacePanel() {}
}
