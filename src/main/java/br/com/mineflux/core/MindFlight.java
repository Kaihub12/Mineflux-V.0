package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.List;

/** Ecos visuais do arsenal. O servidor sempre usa a ferramenta emprestada para aplicar o golpe. */
public final class MindFlight {
    public static final int LIMIT=5, PERIOD=20, IMPACT=12, CYCLES=10, RANGE=5;
    public static List<String> roster(GearLoadout loadout,int rank){
        if(rank<1 || rank>LIMIT)return List.of();
        var owned=new ArrayList<String>();
        if(loadout.active()!=null && loadout.level(loadout.active())>0)owned.add(loadout.active().id);
        for(var gear:Gear.values())if(loadout.level(gear)>0 && !owned.contains(gear.id))owned.add(gear.id);
        if(owned.isEmpty())owned.add("service_pickaxe");
        var result=new ArrayList<String>();
        for(int i=0;i<rank;i++)result.add(owned.get(i%owned.size()));
        return List.copyOf(result);
    }
    public static boolean inReach(int x,int y,int z){
        return (x!=0 || z!=0) && x*x+y*y+z*z<=RANGE*RANGE;
    }
    public static double dive(double age){
        double t=Math.clamp(age<=IMPACT?age/IMPACT:(PERIOD-age)/(PERIOD-IMPACT),0,1);
        return t*t*(3-2*t);
    }
    private MindFlight(){}
}
