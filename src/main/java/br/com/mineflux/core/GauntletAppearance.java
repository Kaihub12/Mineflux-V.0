package br.com.mineflux.core;

/** Somente aparência pública: não contém seleção, contadores, recarga nem poder de alterar a rodada. */
public record GauntletAppearance(int stage, boolean armed, int gesture, long started) {
    public GauntletAppearance {
        stage=Math.clamp(stage,0,6);
        armed=stage>0 && armed;
        int available=(1<<stage)-1;
        boolean selectable=gesture>0 && (gesture & ~available)==0 && Integer.bitCount(gesture)<=3;
        if(!selectable && !(gesture==Infinity.ALL && stage==6))gesture=0;
        if(gesture==0)started=0;
    }

    /** Gesto confirmado que ainda está em andamento, sem reiniciar ao mudar de observador. */
    public int activeGesture(long tick){
        if(gesture==0 || tick<started)return 0;
        long elapsed=tick-started;
        return elapsed>=0 && elapsed<ArsenalMotion.LENGTH?gesture:0;
    }
    /** Sempre entre 0 e LENGTH-1, inclusive para um instantâneo em repouso. */
    public int elapsed(long tick){return activeGesture(tick)!=0?(int)(tick-started):0;}

    /** Só se veste uma Manopla conquistada; dimensão e nível do personagem não a concedem. */
    public static boolean shouldWear(int stage, boolean prepared, boolean performing, boolean twoHands){
        return stage>0 && (performing || (prepared && !twoHands));
    }

    /** A inserção é privada do dono; um observador tem apenas o gesto público confirmado. */
    public boolean wornAt(long tick, boolean seating, boolean twoHands){
        return shouldWear(stage,armed,seating || activeGesture(tick)!=0,twoHands);
    }
}
