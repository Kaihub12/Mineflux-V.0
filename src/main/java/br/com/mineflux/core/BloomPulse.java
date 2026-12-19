package br.com.mineflux.core;

/** Posições do brilho que responde à chegada. Sem estado do servidor. */
public final class BloomPulse {
    public interface Spark { void spawn(double x,double y,double z,boolean gold); }

    public static void draw(double phase,int intensity,Spark out) {
        if(intensity<=0 || phase<25 || phase>=85) return;
        int stride=intensity==1?4:intensity==2?2:1;
        if(((int)phase-25)%stride!=0) return;
        double u=(phase-25)/60;
        // Duas ondas baixas seguem as bordas do caminho. O centro fica legível.
        double z=12+20*u;
        double spread=3.2+1.15*Math.sin(2*Math.PI*u)+.35*Math.sin(6*Math.PI*u);
        double y=65.15+.38*Math.sin(Math.PI*u);
        for(int side:new int[]{-1,1}) {
            out.spawn(.5+spread*side,y,z+.5,u>.82);
            if(intensity>=3) out.spawn(.5+(spread+.4)*side,y+.15,z+.35,false);
        }
    }

    private BloomPulse(){}
}
