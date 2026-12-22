package br.com.mineflux.core;

import static java.lang.Math.*;

/** Volumes cenográficos em coordenadas locais. O eixo Z aponta para a entrada. */
public final class Foundry {
    public interface Boxes {
        void box(double x,double y,double z,double w,double h,double d,double angle,int color);
    }
    public static final int ICE=0xf0fcff, BLUE=0x356597, STEEL=0x81acc4, SEA=0x00b8c5,
        LIGHT=0x7ffff4, SUN=0xffc431, CORAL=0xff7041, GLASS=0x246498;
    private static void beam(Boxes b,double x,double y,double z,double w,double h,double d,int color){
        b.box(x,y,z,w,h,d,0,color);
    }
    private static void radial(Boxes b,double x,double y,double z,double r,double angle,double w,double h,double depth,int color){
        b.box(x+r*cos(angle),y+r*sin(angle),z,w,h,depth,angle,color);
    }
    public static void iron(Boxes b,double t,double fill){
        double a=t*PI/60;
        beam(b,0,11.3,-12.65,20.8,.82,1.3,BLUE);
        beam(b,0,11.4,-11.93,20.3,.36,.2,ICE);
        beam(b,0,3.65,-12.45,20.8,.76,1.3,STEEL);
        for(int s:new int[]{-1,1}){
            for(int i=0;i<2;i++){
                double x=s*(5.35+i*4.2);
                beam(b,x,7.4,-12.55,.86,8.2,1.26,BLUE);
                beam(b,x,7.5,-11.84,.41,7.6,.2,ICE);
                for(double h:new double[]{4,10.7})beam(b,x,h,-12,1.25,.45,1.24,SUN);
            }
            double x=s*7.44;
            double stroke=(1+s*sin(a*2))*.87;
            beam(b,x,9.96,-12.46,2.9,2.1,1.95,SEA);
            beam(b,x,9.98,-11.39,2.48,1.38,.25,ICE);
            for(int i=-2;i<=2;i++)beam(b,x+i*.39,10,-11.21,.19,.8,.18,BLUE);
            beam(b,x,8-stroke*.5,-12.36,1.28,2.33+stroke,1.25,STEEL);
            beam(b,x,8-stroke*.5,-11.65,.48,2.33+stroke,.23,LIGHT);
            beam(b,x,7-stroke,-12.16,2.8,.95,1.93,CORAL);
            beam(b,x,6.49-stroke,-12.16,3.15,.36,2.23,SUN);
            beam(b,x,4.3,-12.15,3.24,.48,2.3,GLASS);
            beam(b,x,4.59,-12.15,2.77,.13,2.1,stroke>1.5?ICE:CORAL);
            for(int i=-2;i<=2;i++)b.box(x+i*.47,7-stroke,-11.12,.2,.81,.16,-.33,ICE);
        }
        for(int i=0;i<24;i++){
            double q=i*PI/12;
            radial(b,0,7.6,-12.3,4.1,q,.61,1.13,1.02,BLUE);
            radial(b,0,7.6,-11.69,4.09,q,.22,.95,.25,i%3==0?SUN:LIGHT);
            radial(b,0,7.6,-11.45,3.01,q+a,.51,.84,.59,SEA);
            if(i%2==0)radial(b,0,7.6,-11.43,3.47,q+a,.56,.54,.56,ICE);
            if(i%4==0){
                radial(b,0,7.6,-11.35,1.75,q+a,2.29,.57,.45,CORAL);
                radial(b,0,7.6,-11.08,1.87,q+a,1.52,.17,.13,SUN);
            }
            radial(b,0,7.6,-11,1.29,q,.39,.36,.39,ICE);
        }
        b.box(0,7.6,-11.04,1.78,1.78,.84,-a,GLASS);
        b.box(0,7.6,-10.56,1.22,1.22,.24,-a,LIGHT);
        b.box(0,7.6,-10.36,.66,.66,.22,a,ICE);
        // Leitura da mochila de cada observador.
        beam(b,0,2.84,-11.9,9.5,.79,.84,BLUE);
        for(int i=0;i<12;i++)beam(b,(i-5.5)*.75,2.84,-11.39,.6,.46,.24,
                i<ceil(12*clamp(fill,0,1))?fill>=1?CORAL:SUN:STEEL);
    }
    public static void hub(Boxes b,double t){
        double p=t*PI/240;
        for(int s:new int[]{-1,1}){
            double x=s*16;
            beam(b,x,6.55,19,1.18,5.5,1.22,BLUE);
            beam(b,x,6.55,19.66,.51,5.3,.18,SEA);
            beam(b,x,9.41,19,1.85,.64,1.88,SUN);
            b.box(s*14.7,8.06,19,3.69,.46,.76,-s*PI/4,STEEL);
            beam(b,x,4.36,19,2.25,1.1,2,ICE);
            beam(b,x,4.67,19,2.35,.21,2.12,LIGHT);
        }
        beam(b,0,9.35,19,32,.33,.75,STEEL);
        beam(b,0,9.1,19,32,.22,.89,BLUE);
        for(int i=-7;i<=7;i++)beam(b,i*2,9.37,19.45,1.46,.125,.16,(i+floor(t/5))%5==0?SUN:LIGHT);
        for(int i=-1;i<=1;i++){
            double x=11*sin(p)+i*3.42,y=7+.07*sin(p*8+i);
            int body=i==0?CORAL:SEA;
            beam(b,x,8.69,19,1.34,.58,.87,BLUE);
            beam(b,x,8.14,19,.59,.93,.48,STEEL);
            beam(b,x,y,19,3.18,1.83,1.93,body);
            beam(b,x,y+.85,19,2.84,.51,2.05,ICE);
            beam(b,x,y-.83,19,2.94,.33,2.02,BLUE);
            beam(b,x,y-.55,19,3.21,.16,2.08,SUN);
            for(int s:new int[]{-1,1}){
                for(int j=-1;j<=1;j++){
                    beam(b,x+j*.93,y+.16,19+s*.99,.8,.81,.16,GLASS);
                    beam(b,x+j*.93,y+.39,19+s*1.09,.78,.21,.08,LIGHT);
                }
                beam(b,x+s*1.59,y+.1,19,.15,.73,1.51,GLASS);
                beam(b,x+s*1.28,y-.65,19+s*1.06,.34,.22,.17,ICE);
            }
        }
        // Balizas no sentido da Galeria, a leste.
        for(int i=0;i<4;i++)for(int s:new int[]{-1,1})
            b.box(3.2+i*1.04,5.05+s*.22,19,.82,.24,.28,-s*.66,i==(int)(t/6)%4?SUN:SEA);
    }
    private Foundry(){}
}
