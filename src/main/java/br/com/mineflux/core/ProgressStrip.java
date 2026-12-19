package br.com.mineflux.core;

/** Métricas em pixels lógicos da régua do Nexus; não altera a experiência do jogador. */
public final class ProgressStrip {
    public static final int HEIGHT=23, PAD=6, GAP=8;
    public record Labels(int levelLimit, boolean showPoints, boolean showXp) {}
    private ProgressStrip() {}

    /** Não informa 100% antes da promoção, mesmo com arredondamento de doubles perto de Long.MAX_VALUE. */
    public static int percent(long earned,long target){
        return fill(earned,target,100);
    }

    public static int fill(long earned,long target,int pixels){
        if(earned<=0 || target<1 || pixels<1)return 0;
        if(earned>=target)return pixels;
        return Math.min(pixels-1,(int)((earned/(double)target)*pixels));
    }

    public static int desired(int levelWidth,int pointsWidth,int xpWidth){
        return PAD*2+levelWidth+GAP+xpWidth+(pointsWidth>0?GAP+pointsWidth:0);
    }

    public static Labels labels(int width,int level,int points,int xp){
        int inner=Math.max(0,width-2*PAD);
        boolean showPoints=points>0&&level+GAP+points<=inner;
        int remaining=inner-(showPoints?GAP+points:0);
        boolean showXp=level+GAP+xp<=remaining;
        return new Labels(remaining-(showXp?GAP+xp:0),showPoints,showXp);
    }
}
