package br.com.mineflux.core;

/** Cenografia leve em coordenadas locais. Sem colisão, sem alterar o save ou mineração. */
public final class Foundry {
    public interface Boxes {
        void box(double x,double y,double z,double w,double h,double d,double angle,int color);
    }
    // Paleta dos pequenos resíduos da picareta: metal escuro, minério e calor, não néon.
    public static final int STEEL=0x7b8183, LIGHT=0xe3c994, SUN=0xcc8748;
    public static void iron(Boxes b,double t,double fill){IronFoundry.draw(b,t,fill);}
    public static void hub(Boxes b,double t){NexusTransport.draw(b,t);}
    private Foundry(){}
}
