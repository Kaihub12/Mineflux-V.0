package br.com.mineflux.client;

import br.com.mineflux.core.NexusNavigation;

/** Política visual do fallback, sem escolher rota ou acionar atalhos. */
public final class NexusResumeHint {
    public enum Action { NONE, GUIDE, RECEIPT }
    private NexusResumeHint() {}

    public static Action action(boolean visible,boolean minimap,boolean tutorial,
                                NexusNavigation.Target target,boolean postSaleChoice){
        if(!visible||minimap||!tutorial)return Action.NONE;
        if(target==NexusNavigation.Target.SELL)return Action.RECEIPT;
        return target!=null||postSaleChoice?Action.GUIDE:Action.NONE;
    }

    /** Preserva a escala da fonte; quebra em dois campos em vez de cortar a tecla. */
    public static boolean inlineFits(int columnWidth,int textWidth){
        return columnWidth>=16&&textWidth<=columnWidth-16;
    }
}
