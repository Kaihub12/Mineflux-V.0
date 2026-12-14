package br.com.mineflux.core;

/** Malha do núcleo, compartilhada pelo cliente e pela prévia. Tempo em ticks. */
public final class LivingCore {
    public static final int PERIOD=120;
    private static final double TAU=2*Math.PI;
    private static final int ICE=0xe1ffff, CYAN=0x48f8ff, INDIGO=0x734ede;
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
        double t=(tick%PERIOD)/PERIOD, cycle=TAU*t;
        double charge=peak(t,.36,.19), beat=peak(t,.48,.08)+.4*peak(t,.64,.055);
        double y=15.5-.76*Math.cos(cycle)+.22*beat;
        // Uma volta de simetria por ciclo. Os dois polos se abrem no pulso.
        double angle=cycle/4+.09*Math.sin(cycle);
        for(int i=0;i<8;i++){
            double a=angle+i*TAU/8;
            double light=.5+.5*Math.cos(2*a+cycle);
            double size=4.18+.33*charge+.5*beat;
            for(int sign:new int[]{-1,1}){
                double h=y+sign*(.35+.82*beat);
                double tip=y+sign*(8.25+.35*beat);
                double ridge=y+sign*(3.6+.4*charge);
                int base=mix(0x043263,0x0099bc,light);
                int mid=mix(base,CYAN,.22+.45*charge);
                double s=TAU/8;
                Point p=polar(size,h,a+.04), q=polar(size,h,a+s-.04);
                Point l=polar(size*.69,ridge,a+.06), r=polar(size*.69,ridge,a+s-.06);
                Point end=polar(.14,tip,a+s*.5);
                quad(out,p,q,r,l,base,mid);
                quad(out,l,r,end,end,mid,mix(INDIGO,ICE,charge*.7));
                quad(out,p,polar(size,h,a+.07),polar(size*.69,ridge,a+.09),l,CYAN,ICE);
                quad(out,l,polar(size*.69,ridge,a+.1),end,end,ICE,INDIGO);
                // Lâmina interna em contrarrotação, visível nas fendas.
                double inner= i*s-angle;
                quad(out,polar(2.7+beat,y,inner),polar(2.7+beat,y,inner+s),
                        new Point(0,y+sign*7,0),new Point(0,y+sign*7,0),ICE,CYAN);
            }
        }
        // Filamentos contínuos ligam o polo inferior à gema.
        for(int i=0;i<3;i++){
            double a=cycle+i*TAU/3;
            Point prev=polar(.15,5.11,a);
            for(int j=1;j<=12;j++){
                double f=j/12.;
                Point p=polar(.15+Math.sin(f*Math.PI)*(.6+charge),5.11+(y-13.25-.35*beat)*f,a+f*3);
                beam(out,prev,p,.055+.05*charge,i==0?INDIGO:CYAN);
                prev=p;
            }
        }
        // Descarga axial e quatro ramais sob o único anel de contenção.
        double discharge=peak(t,.59,.12);
        if(discharge>.015){
            Point pole=new Point(0,24.75,0);
            beam(out,new Point(0,y+8,0),pole,.22*discharge,ICE);
            for(int arm=0;arm<4;arm++){
                double a=arm*TAU/4;
                Point prev=pole;
                for(int j=1;j<=16;j++){
                    double f=j/16.;
                    Point next=polar(13*f,24.75-.72*Math.sin(f*Math.PI),a);
                    double wave=peak(t,.49+.19*f,.066);
                    beam(out,prev,next,.025+.19*wave,mix(0x2576ac,ICE,wave));
                    prev=next;
                }
            }
        }
        for(int i=0;i<96;i++){
            double a=i*TAU/96;
            double wave=peak(t,.68+(i%24)/96.,.07);
            if(wave<.04)continue;
            double b=a+TAU/96;
            quad(out,polar(15.12,26.5-wave*.4,a),polar(15.12,26.5-wave*.4,b),
                    polar(15.12,26.5+wave*.4,b),polar(15.12,26.5+wave*.4,a),CYAN,ICE);
        }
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
