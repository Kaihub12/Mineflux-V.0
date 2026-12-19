package br.com.mineflux.core;

import br.com.mineflux.core.MineLayout.Mine;

/** Avisos das runas existentes. Não vendem, não definem destino e não alteram recibos. */
public final class NexusServiceAdvice {
    public enum Dock { FIRST_TRIP, ROUND_ACTIVE, SELL, SOLD, NO_HAUL }
    public enum GalleryAction { ROUND_ACTIVE, SELL_FIRST, CONSULT_PORTAL, CHOOSE_OPEN }
    public record Gallery(GalleryAction action, Mine recommended) {}

    public static Dock dock(MiningRound round){
        if(!round.exists())return Dock.FIRST_TRIP;
        if(round.active())return Dock.ROUND_ACTIVE;
        if(round.pending())return Dock.SELL;
        return round.sold()?Dock.SOLD:Dock.NO_HAUL;
    }

    public static Gallery gallery(MiningRound round,MineAccessPlan plan){
        if(round.active())return new Gallery(GalleryAction.ROUND_ACTIVE,null);
        if(plan.pendingSale())return new Gallery(GalleryAction.SELL_FIRST,null);
        return plan.next().map(entry->new Gallery(GalleryAction.CONSULT_PORTAL,entry.mine()))
                .orElseGet(()->new Gallery(GalleryAction.CHOOSE_OPEN,null));
    }

    private NexusServiceAdvice(){}
}
