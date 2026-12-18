package br.com.mineflux.core;

/** Malha do núcleo, compartilhada pelo cliente e pela prévia. Tempo em ticks. */
public final class LivingCore {
    public static final int PERIOD=120;
    private static final double TAU=2*Math.PI;
    private static final int SILVER=0xd1d5e9, QUARTZ=0xa798cc, INDIGO=0x5f4d8b;
    public interface Vertex { void put(float x,float y,float z,int rgb); }
    private record Point(double x,double y,double z) {
        void send(Vertex out,int color) {
            out.put((float)(x+.5),(float)(HubLayout.FLOOR+y),(float)(z+.5),color);
        }
    }
    private static Point polar(double r,double y,double angle) {
        return new Point(r*Math.cos(angle),y,r*Math.sin(angle));
    }
    private static void quad(Vertex out,Point a,Point b,Point c,Point d,int lo,int hi) {
        a.send(out,lo); b.send(out,lo); c.send(out,hi); d.send(out,hi);
    }
    private static int mix(int a,int b,double t) {
        int result=0;
        for(int shift=0;shift<=16;shift+=8){
            int x=(a>>shift)&255, y=(b>>shift)&255;
            result|=(int)Math.round(x+(y-x)*t)<<shift;
        }
        return result;
    }
    private static double peak(double phase,double center,double width) {
        double delta=(phase-center-Math.rint(phase-center))/width;
        return Math.exp(-delta*delta);
    }

    public static void draw(double tick,Vertex out) {
        double t=(tick%PERIOD)/PERIOD,cycle=TAU*t;
        double charge=peak(t,.47,.16);
        double y=15.6-.40*Math.cos(cycle)+.08*Math.sin(2*cycle), angle=cycle/8+.05*Math.sin(cycle);
        double radius=2.6+.14*charge, side=TAU/8;
        // Um único mineral bipiramidal. A cintura escura deixa as duas metades legíveis
        // contra o céu, com pequenos chanfros luminosos em vez de órbitas decorativas.
        for (int i=0;i<8;i++) {
            double a=angle+i*side,b=a+side;
            double light=.52+.44*Math.cos(a-.7);
            int shadow=mix(0x302c40,INDIGO,light);
            int facet=mix(0x574b73,QUARTZ,light);
            int edge=mix(facet,SILVER,.30+.23*charge);
            for (int sign:new int[]{-1,1}) {
                double ht=y+sign*4.8;
                Point heelA=polar(radius*.91,y,a),heelB=polar(radius*.91,y,b);
                Point p=polar(radius,y+sign*.32,a),q=polar(radius,y+sign*.32,b);
                Point l=polar(radius*.76,y+sign*1.9,a),r=polar(radius*.76,y+sign*1.9,b);
                Point n=polar(radius*.30,y+sign*3.85,a),m=polar(radius*.30,y+sign*3.85,b);
                Point tip=new Point(0,ht,0);
                quad(out,heelA,heelB,q,p,shadow,facet);
                quad(out,p,q,r,l,facet,edge);
                quad(out,l,r,m,n,edge,facet);
                quad(out,n,m,tip,tip,facet,SILVER);
                // Filete desta face. Não recobre toda a cintura nem gira fora do mineral.
                quad(out,polar(radius*1.008,y+sign*.32,a+.06),polar(radius*1.008,y+sign*.32,a+.10),
                    polar(radius*.767,y+sign*1.9,a+.10),polar(radius*.767,y+sign*1.9,a+.06),shadow,edge);
            }
        }
        // Acoplamento axial único; o vão entre o polo e a pedra continua aberto.
        double pulse=peak(t,.55,.13);
        if (pulse>.04) beam(out,new Point(0,5.10,0),new Point(0,y-4.88,0),
                .035+.055*pulse,mix(INDIGO,QUARTZ,pulse));
    }
    private static void beam(Vertex out,Point a,Point b,double w,int color){
        for(int i=0;i<3;i++){
            double x=i==0?w:0,y=i==1?w:0,z=i==2?w:0;
            quad(out,new Point(a.x-x,a.y-y,a.z-z),new Point(a.x+x,a.y+y,a.z+z),
                    new Point(b.x+x,b.y+y,b.z+z),new Point(b.x-x,b.y-y,b.z-z),color,color);
        }
    }
    private LivingCore(){}
}
