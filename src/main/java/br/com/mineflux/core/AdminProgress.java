package br.com.mineflux.core;

/** Metas de teste aditivas. As recompensas seguem a curva normal de XP. */
public final class AdminProgress {
    public static long missing(ProgressionData p,int target){
        if(target<=p.level() || target>100)return 0;
        long amount=Math.max(1,p.experienceForNextLevel()-p.experience());
        for(int i=p.level()+1;i<target;i++)amount+=ProgressionCatalog.experienceForNextLevel(i);
        return amount;
    }
    public static GearLoadout raise(GearLoadout loadout,Gear gear,int target){
        for(int n=loadout.level(gear)+1;n<=Math.min(target,Gear.MAX_LEVEL);n++)
            loadout=loadout.withLevel(gear,n);
        return loadout;
    }
    public static boolean gems(int[] counts,int target){
        boolean changed=false;
        for(int i=0;i<Math.min(6,target);i++)if(counts[i]<Infinity.goal(0)){
            counts[i]=Infinity.goal(0);
            changed=true;
        }
        return changed;
    }
    private AdminProgress(){}
}
