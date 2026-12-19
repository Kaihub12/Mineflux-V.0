package br.com.mineflux.core;

/** A instrução e a ação de cada pedestal vêm da mesma decisão, sem estado persistente. */
public final class ArcanaPedestalFlow {
    public static final int CENTER=1, SLOTS=3, REVEAL_TICKS=20;

    public enum Cue { NONE, SYNCING, ROUND_ACTIVE, CENTER_ONLY, OPEN_PACK, BUY_DRAW, SHORT_COINS, REVEALING, CHOOSE }
    public record Decision(Cue cue,long value) {
        public CardAlbum.Action action(){
            return switch(cue){
                case OPEN_PACK,BUY_DRAW -> CardAlbum.Action.OPEN;
                case CHOOSE -> CardAlbum.Action.CHOOSE;
                default -> null;
            };
        }
    }

    private ArcanaPedestalFlow(){}

    public static Decision inspect(int slot,CardAlbum album,boolean editable,long coins,long revealAge) {
        if(slot<0||slot>=SLOTS)return decision(Cue.NONE);
        if(album==null)return decision(Cue.SYNCING);
        if(!editable)return decision(Cue.ROUND_ACTIVE);
        if(!album.pending().isEmpty()){
            if(slot>=album.pending().size()||FluxCard.byId(album.pending().get(slot))==null)
                return decision(Cue.NONE);
            return revealAge<REVEAL_TICKS?decision(Cue.REVEALING):new Decision(Cue.CHOOSE,slot+1);
        }
        if(slot!=CENTER)return decision(Cue.CENTER_ONLY);
        if(album.packs()>0)return decision(Cue.OPEN_PACK);
        long missing=Math.max(0,CardAlbum.PACK_COST-Math.max(0,coins));
        return missing>0?new Decision(Cue.SHORT_COINS,missing):new Decision(Cue.BUY_DRAW,CardAlbum.PACK_COST);
    }

    private static Decision decision(Cue cue){return new Decision(cue,0);}
}
