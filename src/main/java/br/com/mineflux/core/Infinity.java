package br.com.mineflux.core;

/** A ordem dos bits também define a ordem das pedras no modelo do punho. */
public final class Infinity {
    public static final int POWER=1, SPACE=2, REALITY=4, SOUL=8, TIME=16, MIND=32, ALL=63;
    // Pico da pose de Poder, comprimido quando há vários gestos.
    public static int travelTicks(int mask){
        return mask==ALL?18:12/Math.max(1,Integer.bitCount(mask));
    }
    private static final String[] KEYS={"deepslate_gold_ore","deepslate_lapis_ore","deepslate_redstone_ore",
            "deepslate_emerald_ore","nether_quartz_ore","ancient_debris"};
    public static String seal(int gem){return KEYS[gem];}
    public static boolean accepts(int gem,int progress,String block){
        return progress!=39 || ("minecraft:"+seal(gem)).equals(block);
    }
    public static boolean pair(int mask,int a,int b){return (mask&(a|b))==(a|b);}
    private static final int[] GOALS={40,120,260,480,800};
    public static int goal(int rank){return GOALS[Math.clamp(rank,0,4)];}
    public static int rank(int count){
        int n=0;
        for(int goal:GOALS)if(count>=goal)n++;
        return n;
    }
    public static int stage(int[] counts){
        int n=0;
        while(n<6 && rank(counts[n])>0)n++;
        return n;
    }
    public static int available(int[] counts){return (1<<stage(counts))-1;}
    public static boolean valid(int mask,int[] counts){
        return mask>0 && (mask&available(counts))==mask && Integer.bitCount(mask)<=3;
    }
    public static int cooldown(int mask){
        return mask==ALL?180:12+6*Integer.bitCount(mask);
    }
    public static int radius(int rank){return rank>=5?3:rank>=2?2:1;}
    public static int seconds(int rank){return 5+2*rank;}
    public static int storage(int rank){return 10+5*rank;}
    public static int next(int[] counts,int mine){
        int index=mine-2;
        return index>=0 && index<6 && index<=stage(counts) && counts[index]<goal(4)?index:-1;
    }
    private Infinity(){}
}
