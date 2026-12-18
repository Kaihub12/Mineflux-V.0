package br.com.mineflux.core;

/** Malha da fenda, compartilhada pelo cliente e pela prévia. Tempo em ticks. */
public final class LivingCore {
    public static final int PERIOD=RiftPulse.PERIOD;
    private static final int SIDES=6;
    private static final double TAU=2*Math.PI;
    private static final int SHADE=0x281d41, VIOLET=0x7f49ba, LILAC=0xb675ff, WHITE=0xf3dcff, EMBER=0xffdaaf;
    // Cada seção é uma faceta irregular: a espinha zigzagueia, sem mover a estrutura do Nexus.
    private static final double[][] PROFILE={
        {-2.9,-10.0,-.1,0}, {-1.3,-7.3,.1,1.55}, {-2.0,-4.6,-.3,2.9},
        {-.1,-1.4,.45,3.9}, {-.7,1.5,.35,3.35}, {1.25,4.1,.5,2.58},
        {1.0,6.4,-.2,1.17},{3.0,9.0,.3,0}
    };
    public interface Vertex { void put(float x,float y,float z,int rgb); }
    private record Point(double x,double y,double z) {
        Point along(Point other,double t) {
            return new Point(x+(other.x-x)*t,y+(other.y-y)*t,z+(other.z-z)*t);
        }
        Point offset(double ox,double oy,double oz) {
            return new Point(x+ox,y+oy,z+oz);
        }
        void send(Vertex out,int color) {
            out.put((float)(x+.5),(float)(HubLayout.FLOOR+y),(float)(z+.5),color);
        }
    }

    private static Point facet(Point center,double r,double angle) {
        return center.offset(r*Math.cos(angle),0,r*Math.sin(angle));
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

    public static void draw(double tick,Vertex out) {
        draw(tick,tick,1,out);
    }

    /** Oscilação ambiente e relógio do pulso são independentes ao entrar na praça. */
    public static void draw(double tick,double pulseTick,double strength,Vertex out) {
        strength=Math.max(0,Math.min(1,strength));
        double phase=TAU*(tick%PERIOD)/PERIOD;
        double bob=18.3+.44*Math.sin(phase)+.065*Math.sin(2*phase-.45);
        double sway=.34*Math.sin(phase-.45), angle=Math.PI/6+.13*Math.sin(phase);
        double charge=.5+.5*Math.sin(phase+.6);
        double[] wave=new double[PROFILE.length];
        Point[][] outer=new Point[PROFILE.length][SIDES];
        for(int i=0;i<PROFILE.length;i++){
            double[] row=PROFILE[i];
            Point center=new Point(row[0]+sway*row[1]/8,bob+row[1],row[2]);
            wave[i]=strength>0 ? strength*RiftPulse.sample(pulseTick,(row[1]+10)/19) : 0;
            double aperture=1+.105*wave[i];
            for(int j=0;j<SIDES;j++){
                double spread=(j==1 || j==4) ? .78 : 1;
                outer[i][j]=facet(center,row[3]*spread*aperture,angle+j*TAU/SIDES);
            }
        }
        for(int i=0;i+1<PROFILE.length;i++){
            for(int j=0;j<SIDES;j++){
                int next=(j+1)%SIDES;
                var a=outer[i][j]; var b=outer[i][next];
                var c=outer[i+1][next]; var d=outer[i+1][j];
                int face=mix(SHADE,VIOLET,.58+.25*Math.sin(angle+(j+.5)*TAU/SIDES)+.12*charge);
                double band=(wave[i]+wave[i+1])*.5;
                int edge=mix(mix(face,LILAC,i==2||i==4 ? .60 : .18),LILAC,.64*band);
                // Divisão no centro em vez de textura planar: a matéria parece quebrada, não polida.
                Point mid=a.along(c,.5).offset(0,(i%2==0?.08:-.08),0);
                quad(out,a,b,mid,mid,face,edge);
                quad(out,b,c,mid,mid,edge,face);
                quad(out,c,d,mid,mid,edge,face);
                quad(out,d,a,mid,mid,face,edge);
                if(j==1||j==4){
                    double bottom=(i%2==0?.54:.30), top=(i%2==0?.30:.54);
                    Point e=a.along(b,bottom).offset(0,0,j==1?.037:-.037);
                    Point f=d.along(c,top).offset(0,0,j==1?.037:-.037);
                    Point e2=a.along(b,bottom+.11+.06*charge+.19*wave[i]).offset(0,0,j==1?.040:-.040);
                    Point f2=d.along(c,top+.11+.06*charge+.19*wave[i+1]).offset(0,0,j==1?.040:-.040);
                    int glintLo=mix(mix(VIOLET,WHITE,.56+.30*charge),EMBER,wave[i]);
                    int glintHi=mix(mix(LILAC,WHITE,.54+.23*charge),EMBER,wave[i+1]);
                    quad(out,e,e2,f2,f,glintLo,glintHi);
                }
            }
        }
    }
    private LivingCore(){}
}
