package br.com.mineflux.core;

import static br.com.mineflux.core.PowerField.*;
import static java.lang.Math.*;

/** Choreography in cast-relative world blocks, not screen overlays. No terrain is ever modified.
 * Material IDs are stable throughout a shot; every path and phase is deterministic, even when
 * several stones compress the sixteen frames of anticipation into a shorter gesture. */
final class PowerFieldA {
    private static final double TURN=2*PI,GOLD=PI*(3-sqrt(5));
    static final double POWER_CONTACT_Z=3.0,SNAP_CONTACT_Z=2.10;
    private static final int[] SIX={0xC06DFF,0x548AFF,0xFF404F,0xFFA14B,0x4DE59B,0xFFDF63};
    private PowerFieldA(){}
    static int draw(int bit,double t,int n,Sink s){
        return switch(bit){
            case Infinity.POWER->pressure(t,n,s);case Infinity.SPACE->fold(t,n,s);
            case Infinity.REALITY->veil(t,n,s);default->0;
        };
    }
    private static double env(double t){return smooth(t/2.5)*smooth((32-t)/5);}
    private static double at(int i,int n){return (i+.5)/max(1,n);}
    private static double bell(double x){return exp(-x*x);}
    private static int blend(int a,int b,double w){
        double k=clamp(w),h=1-k;
        return ((int)(((a>>16)&255)*h+((b>>16)&255)*k+.5)<<16)
            |((int)(((a>>8)&255)*h+((b>>8)&255)*k+.5)<<8)
            |(int)((a&255)*h+(b&255)*k+.5);
    }

    /** Power punches through space in a bright column; the vein network stays pinned to the hit
     * face, enlarging and darkening while the beam retracts. Never a hollow expanding purple hoop. */
    private static int pressure(double t,int n,Sink s){
        double a=env(t),release=smooth((t-6)/6),z=.1+(POWER_CONTACT_Z-.1)*release;
        double scar=smooth((t-9)/6),wane=smooth((t-19)/9),spread=smooth((t-12)/10);
        double burn=bell((t-12)/3.4);
        s.sprite(0,0,z,.11+.38*scar+.10*spread,blend(0xDEABFF,0xBF66FD,spread),
                a*(.79+.17*burn),t<9?LIGHTNING:FRACTURE,.17);
        int core=min(18,n/2);
        for(int i=0;i<core;i++){
            int lane=i%2,step=i/2,count=(core+1-lane)/2;
            double lo=(double)step/count,hi=(double)(step+1)/count;
            double za=.055+(z-.055)*(.86*wane+(1-.86*wane)*lo);
            double zb=.055+(z-.055)*(.86*wane+(1-.86*wane)*hi);
            // Shared endpoints in both strands: a coherent shaft even oblique to camera.
            s.beam(arc(lo,lane,t,false)*(1-wane),arc(lo,lane,t,true)*(1-wane),za,
                    arc(hi,lane,t,false)*(1-wane),arc(hi,lane,t,true)*(1-wane),zb,
                    lane==0?.08+.105*hi:.048+.045*hi,lane==0?0x9C48FA:0xF4B9FF,
                    a*(lane==0?.90:.83)*(1-.80*wane),LIGHTNING);
        }
        int rest=min(32,n-core-1);
        for(int i=0;i<rest;i++){
            int arm=i%5,idx=i/5,c=(rest+4-arm)/5;
            double u=at(idx,c),az=arm*TURN/5+.39*sin(arm*1.78)+.37*u;
            double l=(.10+.78*spread)*u,jitter=.10*sin(19*u+.7*arm)*u;
            double x=l*cos(az)-jitter*sin(az),y=l*sin(az)+jitter*cos(az);
            boolean chip=i%5==4;
            s.sprite(x,y-(chip?.24*spread*spread*u:0),max(.04,z-.028-(chip?.5:.08)*u*spread),
                    chip?.055+.06*u:.13+.12*(1-u),chip?0xA582B1:blend(0x8D3DFC,0xECD5FF,1-u),
                    a*(.17+.72*scar)*(1-.37*wane),chip?SHARD:FRACTURE,az+.27*i);
        }
        return 1+core+rest;
    }
    private static double arc(double u,int lane,double t,boolean vertical){
        double b=vertical?1.3:0,k=lane==0?.035:.105;
        return sin(PI*u)*k*(sin(11*u+lane+.27*t+b)+.44*sin(25*u-.31*t+2*b));
    }

    /** Space holds one opaque-centred throat at the destination. Unpaired, offset clouds spiral
     * into its uneven lip; small fragments accelerate inward then cease to be visible at the lip. */
    private static int fold(double t,int n,Sink s){
        double a=env(t),open=smooth(t/10)*(1-smooth((t-23)/8)),r=.09+.50*open;
        double z=1.64+.10*sin(t*.13),spin=.38+t*.085;
        s.sprite(0,.10,z,r,0x88CFFF,a*.98,PORTAL,spin);
        int rest=n-1,cloud=min(13,(rest*2+2)/3);
        for(int i=0;i<cloud;i++){
            double u=at(i,cloud),az=TURN*u+spin*.64+.19*sin(2*TURN*u+.7);
            double edge=r*(.84+.14*sin(3*az+1.1)),size=(.14+.11*(.5+.5*sin(2*az)))*open+.035;
            double x=edge*cos(az),y=.10+edge*sin(az);
            s.sprite(x,y,z-.025-.08*(.5+.5*cos(az)),size,
                    blend(0x213F8C,0x83CEFF,.45+.43*sin(az+.6)),a*(.57+.23*open),
                    i%3==1?MIST:AETHER,az+PI*.55);
        }
        // A few torn pieces of matter stage the approach. More graphics detail refines the
        // billowing swept tails, not the brightness or number of stacked portal faces.
        int tracers=min(18,rest-cloud);
        for(int i=0;i<tracers;i++){
            int lane=i%3;double tau=(t-1.3*lane)*.061+at(i/3,(tracers-lane+2)/3);
            double u=tau-floor(tau),arrival=smooth(u);
            double az=lane*TURN/3+.35+2.9*arrival,rr=(1-arrival)*(.70+.10*lane)+r*.86;
            double fade=smooth(u/.17)*smooth((1-u)/.17);
            s.sprite(rr*cos(az),.10+rr*sin(az),z-(1-arrival)*(1.18+.13*lane)-.045,
                    (.045+.07*(1-arrival))*(.7+.3*open),
                    i%3==1?0xC2E5FF:0x5074AE,a*fade*(.41+.41*open),
                    i%4==0?SHARD:MIST,az+u*3.2);
        }
        return 1+cloud+tracers;
    }

    /** Reality is a change of material, not an explosion. A brick face is assembled as a compact
     * rectangle, unpicked diagonally like cloth, then carried away in thick Aether folds. The
     * red tide reads even on a single-quad budget. All "bricks" are local optical impressions. */
    private static int veil(double t,int n,Sink s){
        double a=env(t),tide=smooth((t-3)/13),flow=smooth((t-11)/15);
        double leading=.16+1.78*tide;
        s.sprite(-.10*sin(PI*tide),.03+.10*tide,leading,.19+.24*tide,
                0xB92E42,a*(.90-.49*flow),AETHER,-.40+.24*t);
        int rest=n-1,pairs=min(5,rest/3);
        // Keep distinct chunks large at phone scale. One irregular shelf changes material
        // from left to right, not an entire curtain of red wire obscuring the target.
        for(int i=0;i<pairs;i++){
            int col=i%3,row=i/3;
            double bx=(col-1)*.28+.09*row,by=.11-row*.25;
            double start=9+(bx+.40)*7+row*1.7,peel=smooth((t-start)/9);
            double morph=smooth((t-start+1)/5.3),liquid=smooth((t-start-.8)/5.2);
            double x=bx+.70*peel+.08*sin(.23*t+.8*row)*peel;
            double y=by+.43*peel+.18*sin(peel*PI+col*.58)*peel;
            double z=1.90-.045*row+peel*(.23+.12*row)-.13*sin(PI*peel);
            double half=.22+.045*(i%2),rot=peel*(.67+row*.32);
            s.sprite(x,y,z,half,blend(0xCABEC2,0xEB647B,morph),a*.94*(1-liquid),FRACTURE,rot);
            s.sprite(x,y,z-.012,half*(1+.52*liquid),blend(0xCF687A,0xFFE1DB,morph),
                    a*.86*liquid,AETHER,.25*rot+.17*sin(t*.2));
        }
        int folds=min(4,rest-2*pairs);
        // Four linked pieces of a single broad stream. The endpoints follow the same curve;
        // the silk-like cross-section is resolved by the Aether tile, not dozens of sprites.
        for(int i=0;i<folds;i++){
            double u=(double)i/folds,v=(double)(i+1)/folds;
            s.beam(.23*sin(5.5*u+.11*t)*u,.14*u+.16*sin(5*u-.12*t)*u,.05+(leading-.05)*u,
                    .23*sin(5.5*v+.11*t)*v,.14*v+.16*sin(5*v-.12*t)*v,.05+(leading-.05)*v,
                    .19+.08*sin(PI*(u+v)/2),0xFFC9CB,a*(.62+.29*tide)*(1-.73*flow),AETHER);
        }
        return 1+2*pairs+folds;
    }

    /** Six distinctly coloured incoming streams; one ivory impulse; an ash front erases a local
     * implied surface in strips. The late drifting flakes have no rainbow colour or reward entity. */
    static int snap(double t,int n,Sink s){
        double a=env(t),g=smooth(t/18),out=smooth((t-18)/10);
        double z=.12+(SNAP_CONTACT_Z-.12)*smooth((t-12)/6),flash=bell((t-18)/1.7);
        s.sprite(0,0,z,.13+.45*flash,blend(0xFFD797,0xFFF7E6,flash),a*(.70+.27*flash)*(1-.88*out),GLOW,0);
        int lanes=min(18,(n-1)/3);
        for(int i=0;i<lanes;i++){
            int lane=i%6,c=(lanes+5-lane)/6;
            double u=(double)(i/6)/c,v=(double)(i/6+1)/c;
            double az=TURN*lane/6+.98*u+.027*t,bz=TURN*lane/6+.98*v+.027*t;
            double pull=1-smooth((t-5)/13),ra=pull*(.12+.97*u),rb=pull*(.12+.97*v);
            // Neutral ivory only at contact; retain the six distinct pigments while they travel.
            s.beam(ra*cos(az),ra*sin(az),z+pull*(.04+.42*u),
                    rb*cos(bz),rb*sin(bz),z+pull*(.04+.42*v),.13+.055*(1-u),
                    blend(SIX[lane],0xFFEDD1,.42*flash),a*.98*(1-smooth((t-15)/3)),LIGHTNING);
        }
        int flakes=min(42,n-1-lanes);
        for(int i=0;i<flakes;i++){
            // A strip of the impact face turns to flakes first; the front travels across the
            // face. The ash lifts out towards the hand and drifts sideways, never behind the wall.
            double col=rand(i,571),row=rand(i,684),wind=rand(i,912);
            double delay=18+2.8*col+.55*row,age=t-delay;
            double f=smooth(age/7),born=smooth(age/.80);
            double x=(col-.5)*.79+f*(.64+.67*wind)+.16*sin(4.4*f+i)*f;
            double y=(row-.5)*.78+f*(.08+.79*row)+.12*sin(4.1*f+2*i)*f;
            double zz=z-.055-f*(.16+1.25*rand(i,43));
            boolean solid=i%4==0;
            double tail=1-.44*smooth((age-6)/6),hot=bell((age-.8)/1.3);
            double size=solid?.064+.068*wind:.20+.20*wind+.045*hot;
            int rgb=solid?blend(0x453D38,0xFFE5C3,.28+.68*hot)
                    :blend(0xDDD3C8,0xFFF2DA,hot);
            s.sprite(x,y,zz,size,rgb,a*born*tail*(solid?.91:.96),solid?SHARD:ASH,
                    (col-.5)*1.1+f*(wind*2-1));
        }
        return 1+lanes+flakes;
    }
}
