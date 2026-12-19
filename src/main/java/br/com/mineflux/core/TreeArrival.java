package br.com.mineflux.core;

/** Resposta cosmética por visitante. Sem relógio global, entidades novas ou alteração no mundo. */
public final class TreeArrival {
    public static final int DURATION=96;
    public static final int[][] ROOT_PATH={
        {31,-15},{30,-15},{29,-15},{28,-15},{27,-15},{27,-14},{26,-14},{25,-14},
        {24,-14},{24,-13},{23,-13},{22,-13},{22,-12},{21,-12}
    };
    private boolean near;
    private long started=-DURATION, previous=-DURATION;
    public void reset(){near=false;started=previous=-DURATION;}
    public void update(long tick,double distanceSquared){
        if(distanceSquared>=19*19){near=false; started=-DURATION; return;}
        if(near || distanceSquared>13*13) return;
        near=true;
        if(tick-previous>=DURATION+18){started=previous=tick;}
    }
    public int age(long tick){
        long age=tick-started;
        return age>=0 && age<DURATION?(int)age:-1;
    }
    public static NexusMotion.Pose seed(double tick,int age){
        var p=NexusMotion.pose(NexusMotion.AMBER_SEED,0,tick);
        if(age<0)return p;
        double ramp=Math.min(1,Math.min(age/18.,(DURATION-age)/24.));
        double dive=ramp*ramp*(3-2*ramp);
        return new NexusMotion.Pose(p.x(),p.y()-4.2*dive,p.z());
    }
    public static int pulseIndex(int age,int intensity){
        if(age<16 || age>=16+ROOT_PATH.length*4 || intensity<=0)return -1;
        int dt=age-16;
        if(dt%(intensity==1?8:4)!=0)return -1;
        return dt/4;
    }
}
