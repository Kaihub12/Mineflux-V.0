package br.com.mineflux.core;
/** Context derived from actual synced round state; no rewards or persistent flags. */
public final class TutorialGuide {
    public enum Step { VISIT_PORTAL, MINE, USE_POWER, FINISH, SELL, UPGRADE, REPLAY, COMPLETE }

    public static Step step(MiningRound round,boolean inMine,int level,int tier){
        // A origem sem saldo sincronizado nunca promete uma compra disponível.
        return step(round,inMine,level,tier,0,Long.MAX_VALUE);
    }

    public static Step step(MiningRound round,boolean inMine,int level,int tier,long coins,long upgradeCost){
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
        if(postSaleIron(round,true))return shortfall(upgradeCost,coins)==0?Step.UPGRADE:Step.REPLAY;
        if(round.sold())return Step.COMPLETE;
        return Step.VISIT_PORTAL;
    }
    /** Somente o recibo liquidado de Ferro no Nexus; saldo pendente não conta. */
    public static boolean postSaleIron(MiningRound round,boolean inHub) {
        return inHub && round!=null && round.exists() && !round.active() && round.sold()
                && round.payout()>0 && round.mine()==MineLayout.Mine.IRON.ordinal();
    }

    public static long shortfall(long cost,long coins) {
        return Math.max(0,Math.max(0,cost)-Math.max(0,coins));
    }

    public record CrystalGoal(int requiredLevel,int missingLevels,long missingCoins,boolean purchasedOrFree) {
        public boolean readyToEnter(){return missingLevels==0 && purchasedOrFree;}
        public boolean readyToUnlock(){return missingLevels==0 && missingCoins==0 && !purchasedOrFree;}
    }

    public static CrystalGoal crystalGoal(int level,int unlocked,long coins,long configuredPrice) {
        var crystal=MineLayout.Mine.CRYSTAL;
        int required=ProgressionCatalog.requiredLevelMine(crystal.ordinal());
        boolean purchasedOrFree=crystal.unlockedBy(unlocked)||configuredPrice==0;
        return new CrystalGoal(required,Math.max(0,required-Math.max(0,level)),
                purchasedOrFree?0:shortfall(configuredPrice,coins),purchasedOrFree);
    }

    private TutorialGuide(){}
}
