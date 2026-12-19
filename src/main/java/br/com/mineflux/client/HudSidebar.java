package br.com.mineflux.client;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;

/** Reservamos a faixa do placar vanilla, inclusive o objetivo específico da equipe. */
final class HudSidebar {
    private static WeakReference<Objective> measured=new WeakReference<>(null);
    private static long measuredTick;
    private static int reserved;
    private HudSidebar(){}

    static int leftEdge(Minecraft mc,int guiWidth){
        var board=mc.level.getScoreboard();
        var team=board.getPlayersTeam(mc.player.getScoreboardName());
        var slot=team==null?null:DisplaySlot.teamColorToSlot(team.getColor());
        var objective=slot==null?null:board.getDisplayObjective(slot);
        if(objective==null)objective=board.getDisplayObjective(DisplaySlot.SIDEBAR);
        if(objective==null)return guiWidth;
        long tick=mc.level.getGameTime();
        if(measured.get()!=objective||tick!=measuredTick){
            var font=mc.font;
            int width=font.width(objective.getDisplayName());
            int gap=font.width(": ");
            var numberFormat=objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
            for(var row:board.listPlayerScores(objective)){
                if(row.isHidden())continue;
                var name=PlayerTeam.formatNameForTeam(board.getPlayersTeam(row.owner()),row.ownerName());
                int numberWidth=font.width(row.formatValue(numberFormat));
                width=Math.max(width,font.width(name)+(numberWidth>0?gap+numberWidth:0));
            }
            measured=new WeakReference<>(objective);measuredTick=tick;
            // Contabiliza borda, alinhamento à direita e separação da coluna do mod.
            reserved=width+8;
        }
        return Math.max(0,guiWidth-reserved);
    }
}
