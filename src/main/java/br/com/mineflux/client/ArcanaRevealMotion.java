package br.com.mineflux.client;

/** Geometria temporal da revelação, sem decidir carta, duração ou recompensa. */
final class ArcanaRevealMotion {
    record Frame(boolean faceUp,float scale,double spin){}
    private ArcanaRevealMotion(){}

    static Frame at(double seconds,boolean animate){
        if(!animate)return new Frame(true,1,0);
        double flip=Math.min(1,seconds/.65);
        return new Frame(flip>=.5,(float)Math.max(.035,Math.abs(Math.cos(Math.PI*flip))),seconds);
    }
}
