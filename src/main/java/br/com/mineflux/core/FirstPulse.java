package br.com.mineflux.core;

/** Progresso efêmero da primeira descoberta. Só recebe coletas manuais aceitas. */
public final class FirstPulse {
    public static final int BASIC=5, PAIRS=41;
    private int collected;
    private boolean completed;
    public enum Action { NONE, DISCOVER, BASIC_PULSE, COMBINE }

    public Action collect(int level,boolean iron,boolean busy,boolean crouching){
        if(level>=BASIC)return crouching?(level>=PAIRS?Action.COMBINE:Action.BASIC_PULSE):Action.NONE;
        if(!iron || completed || busy)return Action.NONE;
        collected=Math.min(3,collected+1);
        return collected==3?Action.DISCOVER:Action.NONE;
    }
    public void marked(){collected=0;}
    public void completed(){completed=true;}
}
