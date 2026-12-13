package br.com.mineflux.core;
/** Context derived from actual synced round state; no rewards or persistent flags. */
public final class TutorialGuide {
    public enum Step { VISIT_PORTAL, MINE, USE_POWER, FINISH, SELL, UPGRADE, COMPLETE }
    public static Step step(MiningRound round,boolean inMine,int level,int tier){
        if(level>2||tier>1)return Step.COMPLETE;
        if(round==null)return Step.COMPLETE;
        if(!round.exists())return inMine?Step.COMPLETE:Step.VISIT_PORTAL;
        if(round.active()&&!inMine)return Step.COMPLETE;
        if(inMine&&!round.active())return Step.COMPLETE;
        if(inMine&&round.active()){
            if(round.used()==0)return Step.MINE;
            if(round.used()>=round.capacity())return Step.FINISH;
            return Step.USE_POWER;
        }
        if(round.pending())return Step.SELL;
        if(round.sold())return Step.UPGRADE;
        return Step.VISIT_PORTAL;
    }
    private TutorialGuide(){}
}
