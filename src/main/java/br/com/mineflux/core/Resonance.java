package br.com.mineflux.core;

import java.util.*;
import static br.com.mineflux.core.Gear.*;
import static br.com.mineflux.core.MiningPattern.Point;

/** Coordenadas locais da face marcada. Z positivo entra no maciço. */
public enum Resonance {
    PULSE(0xffdc59,0x69faff), THERMAL(0xff7044,0x74faff),
    GRAVITY(0xa87cff,0x28ffb7), PRISM(0x61edff,0xff64ac), PRESSURE(0xffdf48,0xff6347);
    public final int light, dark;
    public static final int WINDOW=120, REST=160;
    Resonance(int light,int dark){this.light=light;this.dark=dark;}
    public String key(){return "resonance.mineflux."+name().toLowerCase(Locale.ROOT);}
    public static Resonance choose(Gear gear,GearLoadout owned,boolean ore){
        if(gear==null)return PULSE;
        return switch(gear){
            case INDUSTRIAL -> owned.level(VOLCANIC)>0?PRESSURE:PULSE;
            case VOLCANIC -> ore && owned.level(INDUSTRIAL)>0?PRESSURE:
                    owned.level(CRYSTAL)>0?THERMAL:owned.level(INDUSTRIAL)>0?PRESSURE:PULSE;
            case CRYSTAL -> ore && owned.level(QUANTUM)>0?PRISM:
                    owned.level(VOLCANIC)>0?THERMAL:owned.level(QUANTUM)>0?PRISM:PULSE;
            case PLASMA -> owned.level(ABYSSAL)>0?GRAVITY:PULSE;
            case ABYSSAL -> owned.level(PLASMA)>0?GRAVITY:PULSE;
            case QUANTUM -> owned.level(CRYSTAL)>0?PRISM:PULSE;
        };
    }
    public Gear partner(Gear active){
        return switch(this){
            case PULSE -> null;
            case THERMAL -> active==CRYSTAL?VOLCANIC:CRYSTAL;
            case PRESSURE -> active==INDUSTRIAL?VOLCANIC:INDUSTRIAL;
            case GRAVITY -> active==PLASMA?ABYSSAL:PLASMA;
            case PRISM -> active==QUANTUM?CRYSTAL:QUANTUM;
        };
    }
    public List<Point> pattern(){
        var out=new LinkedHashSet<Point>();
        for(int r=1;r<=3;r++){
            for(int s:new int[]{1,-1}){
                switch(this){
                    case PULSE -> {if(r==1){out.add(new Point(s,0,0));out.add(new Point(0,s,0));}}
                    case THERMAL -> {
                        if(r<=2)for(int a=-r;a<=r;a++){
                            out.add(new Point(s*r,a,0));out.add(new Point(a,s*r,0));
                        }
                    }
                    case GRAVITY -> {
                        int z=4-r;
                        out.add(new Point(s,0,z));out.add(new Point(0,s,z));out.add(new Point(0,0,z));
                    }
                    case PRISM -> {
                        out.add(new Point(s*r,r,r));out.add(new Point(s*r,-r,r));
                        out.add(new Point(s*r,0,r));out.add(new Point(0,0,r));
                    }
                    case PRESSURE -> {
                        for(int a=0;a<r;a++)out.add(new Point(s*a,r-1,r));
                        out.add(new Point(0,0,r));out.add(new Point(s,r,0));
                    }
                }
            }
        }
        return List.copyOf(out);
    }
}
