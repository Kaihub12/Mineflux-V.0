package br.com.mineflux.core;

import static br.com.mineflux.core.PowerField.*;
import static java.lang.Math.*;

/** Client-facing effects only: the client neither creates entities nor changes the world. */
final class PowerFieldB {
    private static final double TAU=2*PI, PHI=.6180339887498949;
    private static double fract(double x){return x-floor(x);}
    private static double ease(double t,double a,double b){return smooth((t-a)/(b-a));}
    private static double fade(double t){return ease(t,0,3)*(1-ease(t,27,32));}

    static int draw(int bit,double t,int cap,Sink out){
        if(cap<=0 || t<=0 || t>=32 || !Double.isFinite(t))return 0;
        switch(bit){
            case Infinity.SOUL -> soul(t,cap,out);
            case Infinity.TIME -> time(t,cap,out);
            case Infinity.MIND -> mind(t,cap,out);
            default -> {return 0;}
        }
        return cap;
    }

    /*
     * A Joia da Alma quase não tem gestos individuais estabelecidos no MCU.
     * O lugar âmbar, silencioso, inspira esta interpretação do recolhimento do MineFlux.
     * Duas presenças verticais se separam dos respectivos reflexos e retornam à mão.
     * A face não é a de um personagem, não se promete ressurreição e não se gera entidade.
     */
    private static void soul(double t,int cap,Sink out){
        double env=fade(t);
        for(int i=0;i<cap;i++){
            int figure=i&1, rank=i/2;
            double sign=figure==0?-1:1;
            boolean body=rank==0,reflection=rank==1, wake=rank==2;
            double trail=rank<=2?0:.13+.82*fract((rank-3)*PHI+figure*.19);
            double pull=ease(t-5.0*trail,8+figure*1.35,26+figure*.6), left=1-pull;
            double bend=sin(PI*pull),rise=ease(t,2,8);
            double x=sign*(.91-.23*figure)*left+sign*.25*bend;
            double y=(-.27+.25*rise+.14*figure)*left+(.53+.16*figure)*bend;
            double z=.055+(2.78-.47*figure)*left;
            double size=(figure==0?.56:.455)*(.26+.74*left)*(.66+.34*rise);
            if(body){
                out.sprite(x,y,z,size,figure==0?0xffb866:0xffd397,.96*env,SPECTER,
                        sign*(.035+.12*bend));
            }else if(reflection){
                // Soft inverted companion below its source. It stays behind as the figure departs.
                double water=1-ease(t,9,19);
                out.sprite(x,y-size*1.25-.04,z+.095*left,size*.68,0xde612a,.31*env*water,
                        SPECTER,PI-sign*.045);
            }else if(wake){
                out.sprite(x,y-.16*left,z+.03,.20+.26*left,0xf27639,.25*env,MIST,sign*.34);
            }else{
                // Threads leave the trailing hem, not a halo pasted around each head.
                double twist=trail*TAU*1.4+figure*.57+pull*.95;
                double skirt=size*trail;
                x+=skirt*(.68*sin(twist)+.13*(rand(i,7)-.5));
                y-=skirt*(.38+1.15*trail); z+=.28*trail*left;
                boolean broad=rank%5==3;
                double radius=broad?.10+.17*left:.034+.06*(1-trail);
                out.sprite(x,y,z,radius,broad?0xbc5228:0xffb567,
                        env*(broad?.22:.61)*(1-.52*trail),broad?MIST:GLOW,twist);
            }
        }
    }

    /*
     * Dois anéis se cruzam no punho, e uma janela enquadra o material à frente. Um núcleo
     * compacto se fragmenta e volta à forma inicial; trajetória, rotação e dispersão
     * dependem da mesma variável reversível. T12..16: param até o brilho e a rotação.
     */
    private static void time(double t,int cap,Sink out){
        double u=t<=12?ease(t,0,12):t<=16?1:1-ease(t,16,28);
        double env=fade(t);
        for(int i=0;i<cap;i++){
            if(i<3){
                // Concentric glyphs on two planes: fixed against cast direction, never billboards.
                double radius=(i==0?.565:i==1?.332:.455)*(.65+.35*u);
                double depth=i==2?.81+1.15*u:.28+.10*u+i*.056;
                double angle=i==0?u*1.83:i==1?.39-u*2.75:.20+u*1.24;
                out.sprite(0,i==2?.085*u:0,depth,radius,i==0?0x3ce980:i==1?0xc2ffaa:0x74ed97,
                        env*(i==0?.96:i==1?.86:.56),RUNE,angle);
            }else{
                int n=i-3,bit=n%12,group=n/12;
                // Twelve seeded chunks belong to a single broken volume (3 × 2 × 2).
                double bx=(bit%3-1)*.091,by=((bit/3)%2-.5)*.108,bz=(bit/6-.5)*.115;
                double hist=group==0?0:.14+.60*fract(group*PHI+bit*.13);
                double v=u*(1-hist);
                double phi=TAU*(bit*PHI+.08)+v*.81;
                double a=(.44+.51*rand(bit,91))*v;
                double x=bx+a*cos(phi),y=by+a*.78*sin(phi)+.31*sin(PI*v);
                double z=.81+bz+v*(1.19+.77*rand(bit,3));
                double angle=(bit%3-1)*.037+v*(1.7+2*rand(bit,9))*(bit%2==0?1:-1);
                int kind=group==0?SHARD:group==1&&bit%3==0?FRACTURE:group%3==1?SHARD:SPARK;
                double size=group==0?.096+.052*rand(bit,13):kind==FRACTURE?.14:.04+.026*(1-hist);
                int color=group==0?(bit%3==0?0xe2efb6:0x7ad490):0x38ed8e;
                out.sprite(x,y,z,size,color,env*(group==0?.92:.32)*(1-.5*hist),kind,angle);
            }
        }
    }

    /*
     * Mente: a linha marfim é o comando; a resposta vem de DOIS focos laterais.
     * Segmentos ligam coordenadas de verdade no mundo, sem depender da câmera.
     * A Joia de Visão inspira o raio; os ecos visuais são do sistema do MineFlux.
     */
    private static void mind(double t,int cap,Sink out){
        double env=fade(t),reach=ease(t,4,12),recall=ease(t,24,31);
        double front=.12+2.35*reach,back=.055+(front-.095)*recall;
        double resonate=ease(t,12.5,21),pulse=sin(PI*ease(t,12,27));
        for(int i=0;i<cap;i++){
            if(i<3){
                // PSYCH has a narrow bright spine. A separate soft sheath reads at phone size
                // without widening the actual centre. The charge remains attached at both ends.
                out.beam(0,0,back,0,0,front,i==0?.21:i==1?.135:.065,
                        i==0?0xffcf55:i==1?0xffa020:0xffffe6,
                        env*(i==1?.53:.98),i==1?GLOW:PSYCH);
            }else if(i<5){
                double f=i==3?1:0;
                out.sprite(0,0,back+(front-back)*f,i==3?.13+.14*pulse:.16,
                        i==3?0xfff1b0:0xffc638,env*.88,GLOW,0);
            }else{
                int n=i-5,b=n&1, rank=n/2;
                double prog=ease(t-b*.72,12,23);
                if(rank==0){
                    out.sprite(mx(b,prog),my(b,prog),front+mz(prog),.16+.28*prog,0xffed98,
                            env*.83*ease(t,16.2,22),SPARK,b==0?-.35:.45);
                }else if(rank<=4){
                    // Four joining segments per response: the influence gently bends;
                    // the main beam itself never kinks like the purple lightning.
                    double k0=prog*(rank-1)*.25,k1=prog*rank*.25;
                    out.beam(mx(b,k0),my(b,k0),front+mz(k0),mx(b,k1),my(b,k1),front+mz(k1),
                            .10-rank*.007,0xffd456,env*.83*resonate,PSYCH);
                }else{
                    // Delayed ripples in the terminal rather than 96 blown-out copies of the ray.
                    int j=rank-5;
                    double k=prog*fract(.14+.16*t+.19*b+.618*j);
                    double bias=j<3?0:(.13+.16*rand(j,2))*sin(PI*k);
                    double theta=TAU*rand(j,14)+.16*t;
                    double x=mx(b,k)+bias*cos(theta),y=my(b,k)+bias*sin(theta);
                    int kind=j<3?GLOW:j%4==0?PSYCH:SPARK;
                    out.sprite(x,y,front+mz(k),j<3?.051:.024+.017*rand(j,3),
                            j<3?0xfff2af:0xffc05e,env*resonate*(j<3?.66:.39),kind,theta);
                }
            }
        }
    }
    private static double mx(int b,double k){return (b==0?-1:1)*((b==0?.97:.73)*k+.12*sin(PI*k));}
    private static double my(int b,double k){return (b==0?.31:.75)*k-.09*sin(PI*k);}
    private static double mz(double k){return .53*k+.13*sin(PI*k);}
    private PowerFieldB(){}
}
