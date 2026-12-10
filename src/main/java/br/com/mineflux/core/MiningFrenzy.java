package br.com.mineflux.core;

/** Regras puras do frenesi; carga vem de golpes manuais aceitos, nunca de quebras derivadas. */
public record MiningFrenzy(String roundId,int charge,long activeUntil,long readyAt) {
    public static final int MAX_CHARGE=100, BASE_GAIN=7, BASE_DURATION=240, BASE_COOLDOWN=600;
    public static final MiningFrenzy EMPTY=new MiningFrenzy("",0,0,0);
    public MiningFrenzy {
        roundId=roundId==null?"":roundId;
        charge=Math.clamp(charge,0,MAX_CHARGE);
        activeUntil=Math.max(0,activeUntil); readyAt=Math.max(0,readyAt);
    }
    public MiningFrenzy charge(int amount) {
        return new MiningFrenzy(roundId,Math.min(MAX_CHARGE,charge+Math.max(0,amount)),activeUntil,readyAt);
    }
    public boolean active(long tick) { return activeUntil>tick; }
    public boolean ready(long tick) { return charge>=MAX_CHARGE&&!active(tick)&&tick>=readyAt; }
    public MiningFrenzy activate(long tick,int rank) {
        if(!ready(tick))return this;
        long duration=BASE_DURATION+Math.clamp(rank,0,5)*40L;
        return new MiningFrenzy(roundId,0,tick+duration,tick+duration+Math.max(200,BASE_COOLDOWN-rank*40L));
    }
    public static int gainForManualHit(int combo,int rank) {
        return BASE_GAIN+Math.min(4,Math.max(0,combo)/5)+Math.clamp(rank,0,5);
    }
}
