package br.com.mineflux.core;

import java.util.Map;
import java.util.function.DoubleSupplier;

/** Bênçãos ativas por câmara; um efeito temporário por vez, sem créditos retroativos. */
public final class ArcanaBoon {
    private ActivePower power=ActivePower.NONE;
    private long started,until;
    private int conversions;
    public static boolean supports(ActivePower p) {
        return switch(p) {
            case ABUNDANCE, REBIRTH, GUIDING_STAR, HARMONY, SOLAR_APOGEE, AWAKENING, CONVERGENCE, GREED_PACT -> true;
            default -> false;
        };
    }
    public boolean active(long now) {return power!=ActivePower.NONE && now>=started && now<until;}
    public boolean canStart(ActivePower p,long now) {return supports(p)&&(!active(now)||p==ActivePower.AWAKENING);}
    public boolean start(ActivePower p,long now) {
        if(!canStart(p,now))return false;
        if(p==ActivePower.AWAKENING)return true;
        power=p;started=now;until=now+(p==ActivePower.GREED_PACT?30_000:20_000);
        conversions=p==ActivePower.REBIRTH?12:0;
        return true;
    }
    public ActivePower power(long now){return active(now)?power:ActivePower.NONE;}
    public int remaining(long now){return active(now)?(int)((until-now+999)/1000):0;}
    public double yield(long now) {
        return switch(power(now)) {
            case ABUNDANCE -> 1.5;
            case SOLAR_APOGEE -> 1.2;
            case CONVERGENCE -> 1.3;
            case GREED_PACT -> now-started<15_000?2:.75;
            default -> 1;
        };
    }
    public double speed(long now) {
        return switch(power(now)){case SOLAR_APOGEE -> 1.35;case CONVERGENCE -> 1.3;default -> 1;};
    }
    public double xp(long now) {
        return switch(power(now)){case GUIDING_STAR -> 1.5;case CONVERGENCE -> 1.3;default -> 1;};
    }
    public int energyBonus(long now){return power(now)==ActivePower.GUIDING_STAR?3:0;}
    public int energyDiscount(long now){return power(now)==ActivePower.HARMONY?5:0;}
    public void applyDrops(Map<String,Integer> drops,long now,DoubleSupplier random) {
        if(power(now)!=ActivePower.REBIRTH || conversions<=0)return;
        String source=drops.keySet().stream().filter(id->Economy.PRICES.getOrDefault(id,0L)>0
                && Economy.PRICES.get(id)<12 && drops.get(id)>0).findFirst().orElse(null);
        if(source!=null) {
            int n=Math.min(conversions,drops.get(source));
            drops.compute(source,(id,count)->count==n?null:count-n);
            drops.merge("minecraft:raw_gold",n,(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
            conversions-=n;
        }
    }
}
