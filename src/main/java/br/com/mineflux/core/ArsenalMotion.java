package br.com.mineflux.core;

import static java.lang.Math.*;
import static br.com.mineflux.core.Infinity.*;

/** Rig em unidades de pixel do modelo. O tempo é medido em ticks, inclusive a fração do quadro. */
public final class ArsenalMotion {
    public interface Draw {
        void push();
        void pop();
        void move(double x,double y,double z);
        void turn(int axis,double degrees);
        void part(int id);
    }
    public static final int LENGTH=32;
    private static final double[] LENGTHS={6.25,7.7,7.26,5.7};
    private static double ease(double x){
        x=clamp(x,0,1);
        return x*x*(3-2*x);
    }
    private static double pulse(double t,double from,double peak,double end){
        return ease((t-from)/(peak-from))*ease((end-t)/(end-peak));
    }
    private static void pivot(Draw d,double x,double y,double z,int axis,double degrees){
        d.move(x,y,z);d.turn(axis,degrees);d.move(-x,-y,-z);
    }
    // Combinações encadeiam os gestos em ordem de desbloqueio.
    public static int gesture(int mask,double age){
        if(mask==ALL)return age>=0 && age<LENGTH?ALL:0;
        if(age<0 || age>=LENGTH || (mask&~ALL)!=0)return 0;
        int i=(int)(age*Integer.bitCount(mask)/LENGTH);
        while(i-->0)mask&=mask-1;
        return Integer.lowestOneBit(mask);
    }
    public static void glove(Draw d,int stage,int mask,double age,double tick,boolean commanding){
        int action=gesture(mask,age);
        double t=action==0?0:(age*(mask==ALL?1:Integer.bitCount(mask)))%LENGTH;
        if(action==0 && commanding){action=MIND;t=16;}
        double a=ease(t/8)*ease((32-t)/8);
        double strike=pulse(t,7,12,22),grip=ease(t/10)*ease((31-t)/9);
        double breath=sin(tick*.095);
        d.push();
        d.move(0,.3*breath,0);
        d.turn(2,2.5*breath);
        switch(action){
            case POWER -> {d.move(0,1.6*a,2*a-8*strike); d.turn(0,-42*strike);d.turn(2,17*a);}
            case SPACE -> {d.turn(1,65*a);d.turn(2,52*sin(2*PI*t/32)*a);}
            case REALITY -> {d.move(2.1*sin(t*.32)*a,0,0);d.turn(1,27*a*sin(t*.39));}
            case SOUL -> {d.turn(1,-54*a);d.move(0,a,3.1*grip);}
            case TIME -> {d.turn(2,-88*a+36*a*sin(t*.31));d.turn(1,27*a);}
            case MIND -> {d.move(0,1.7*a,0);d.turn(2,14*a);d.turn(1,18*a);}
            case ALL -> {d.turn(2,28*a-46*pulse(t,15,18,26));d.move(0,2*a,-2*strike);}
            default -> {}
        }
        d.part(8+clamp(stage,0,6));
        for(int j=0;j<4;j++){
            double bend=7+4*sin(tick*.10-j*.65),spread=0;
            switch(action){
                case POWER -> bend+=84*grip;
                case SPACE -> {spread=(1.5-j)*9*a;bend+=22*strike;}
                case REALITY -> bend+=a*(38+35*sin(t*.39+j*1.42));
                case SOUL -> {spread=(1.5-j)*8*strike;bend+=79*ease((t-11-j)/9)*ease((32-t)/7);}
                case TIME -> {bend+=(j==1||j==3?70:3)*a;spread=(1.5-j)*6*a;}
                case MIND -> {bend+=(j<2?82:-6)*a;spread=j==2?5*a:j==3?-6*a:0;}
                case ALL -> {bend+=(j<2?73:j==2?40+40*ease((t-15)/3):16)*a;spread=j==2?-18*a:0;}
                default -> {}
            }
            double x=(j-1.5)*2.71;
            d.push();
            pivot(d,x,3.6,0,2,spread);
            for(int k=0;k<3;k++){
                pivot(d,x,3.6+k*LENGTHS[j]/3,-.23*k,0,-bend*(k==0?.77:k==1?.95:.60));
                d.part(15+j*3+k);
            }
            d.pop();
        }
        d.push();
        double thumb=switch(action){
            case POWER,SOUL -> 60*grip;
            case SPACE -> -20*a;
            case ALL -> 76*a-62*pulse(t,14,18,29);
            default -> 16*a;
        };
        pivot(d,5.8,.2,0,2,thumb+3*breath);
        pivot(d,5.8,.2,0,0,-thumb*.64);
        d.part(27);
        d.pop();
        if(action!=0 && t>=3 && t<29){
            int stone=Integer.numberOfTrailingZeros(action);
            for(int i=0;i<10;i++){
                double u=(t/19+i*.1)%1;
                double angle=i*PI/5+t*.19;
                double r=switch(action){
                    case POWER,ALL -> 1+10*ease((t-10)/12);
                    case SOUL -> 10*(1-u);
                    case REALITY -> 4+2*sin(i+t*.21);
                    case TIME -> i%2==0?6:9;
                    case MIND -> 3.3;
                    default -> 7;
                };
                d.push();
                d.move(r*cos(angle),r*sin(angle)+(action==MIND?6:0),5+sin(angle*2));
                d.turn(2,t*8);
                d.part(34+(action==ALL?i%6:stone));
                d.pop();
            }
        }
        d.pop();
    }

    public static void machine(Draw d,boolean drill,double tick,double drive){
        d.push();
        if(drill){
            d.move(drive*(2+.23*sin(tick*3)),drive*.11*sin(tick*2.3),0);
            d.part(28);
            pivot(d,0,1,0,0,tick*30);
            d.part(29);
        }else{
            double phase=(tick%30)/30;
            double open=pulse(phase,0,.38,.72)*drive;
            double pull=pulse(phase,.38,.72,1)*drive;
            d.move(open-1.1*pull,0,0);
            d.part(30);
            for(int j=0;j<2;j++){
                d.push();
                pivot(d,-1,j==0?-2:4,0,2,(j==0?-1:1)*(-5+14*open-6*pull));
                d.part(31+j);
                d.pop();
            }
            d.push();
            d.move(1.55*open-1.3*pull,.34*sin(tick*.18),0);
            pivot(d,4,1,0,0,tick*5);
            d.part(33);
            d.pop();
            if(drive>0){
                for(int i=0;i<8;i++){
                    double u=(phase*2+i/8.0)%1, angle=i*PI/4+tick*.25;
                    d.push();
                    d.move(12-7*u,(1-u)*2.8*cos(angle)+1,(1-u)*2.8*sin(angle));
                    d.part(38);
                    d.pop();
                }
            }
        }
        d.pop();
    }
    private ArsenalMotion(){}
}
