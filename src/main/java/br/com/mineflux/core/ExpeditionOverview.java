package br.com.mineflux.core;

/** Resumo de leitura do Guia: recomenda um próximo passo, sem transportar, vender, gastar ou marcar. */
public final class ExpeditionOverview {
    public enum Stage { SYNC, ACTIVE, PENDING, SOLD, IRON, OUTSIDE }
    public enum Cue {
        SYNC, OUTSIDE, FIRST_IRON, MINE_CONTINUE, MINE_BAG, MINE_TIME, MINE_VEIN, MINE_VEIN_TIME,
        MINE_ENDING, SALE, PREPARE, MARKED
    }
    public record Plan(Stage stage,Cue next,ExpeditionGuide.Destination marked) {}

    public static Stage stage(ExpeditionGuide.Guidance guidance){
        return switch(guidance.route()){
            case SYNC -> Stage.SYNC;
            case MINE -> Stage.ACTIVE;
            case SELL_FROM_TERMINAL,SELL_AT_JUNCTION,SELL_TOWARD_DOCK,SELL_AT_DOCK,SELL_FROM_HUB -> Stage.PENDING;
            case AFTER_SALE,PREPARE_WORKSHOP,PREPARE_CURATOR,PREPARE_TERMINAL,EXPLORE -> Stage.SOLD;
            case IRON_FROM_PLAZA,IRON_FROM_DOCK,IRON_AT_TERMINAL -> Stage.IRON;
            case ENTER_HUB -> Stage.OUTSIDE;
        };
    }

    public static Plan resolve(ExpeditionGuide.Guidance guidance,MiningRound round,int secondsLeft,int veinStatus){
        var stage=stage(guidance);
        var target=marked(guidance);
        var cue=switch(stage){
            case SYNC -> Cue.SYNC;
            case OUTSIDE -> Cue.OUTSIDE;
            case IRON -> Cue.FIRST_IRON;
            case PENDING -> Cue.SALE;
            case SOLD -> target==ExpeditionGuide.Destination.NONE?Cue.PREPARE:Cue.MARKED;
            case ACTIVE -> mining(round,secondsLeft,veinStatus);
        };
        return new Plan(stage,cue,target);
    }

    private static ExpeditionGuide.Destination marked(ExpeditionGuide.Guidance guidance){
        return switch(guidance.route()){
            case PREPARE_WORKSHOP,PREPARE_CURATOR,PREPARE_TERMINAL -> guidance.destination();
            default -> ExpeditionGuide.Destination.NONE;
        };
    }

    private static Cue mining(MiningRound round,int secondsLeft,int veinStatus){
        if(round==null||!round.active()||secondsLeft<0)return Cue.SYNC;
        if(secondsLeft==0)return Cue.MINE_ENDING;
        boolean vein=round.mine()==MineLayout.Mine.IRON.ordinal()&&veinStatus==FerroUnstableVein.HUD_STABILIZED;
        return switch(ExtractionDecision.evaluate(round,secondsLeft,vein
                ?ExtractionDecision.Contract.CONFIRMED:ExtractionDecision.Contract.NONE)){
            case UNAVAILABLE -> Cue.SYNC;
            case CONTINUE -> Cue.MINE_CONTINUE;
            case EXTRACT_CAPACITY -> Cue.MINE_BAG;
            case EXTRACT_TIME -> vein?Cue.MINE_VEIN_TIME:Cue.MINE_TIME;
            case EXTRACT_CONTRACT -> Cue.MINE_VEIN;
        };
    }

    private ExpeditionOverview() {}
}
