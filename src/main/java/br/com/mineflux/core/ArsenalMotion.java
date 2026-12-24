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
        /** Optional feedback on one confirmed socket. All preview/observer rigs keep this off. */
        default int energySocket(){return -1;}
        default void energyAtSocket(){}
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
    /** Retained for existing model previews and callers without private loadout information. */
    public static void glove(Draw d,int stage,int mask,double age,double tick,boolean commanding){
        glove(d,stage,0,mask,age,tick,commanding,true);
    }
    private static final double[] STONE_X={-1.355,4.065,1.355,-4.065,5.96,0},
            STONE_Y={3.86,3.86,3.86,3.86,-.55,-.14},
            STONE_Z={3.48,3.48,3.48,3.48,2.96,3.94};
    // Authored beats in model pixels/degrees: tick, strafe, lift, depth, pitch, yaw, roll.
    // The cast never moves the camera. Each channel uses limited tangents, so the hand follows
    // through a passing mark instead of coming to a stop at every keyframe.
    private static final double[][][] WRIST={
        { // Power: brace behind the knuckles, straight jab, overshoot, heavy return.
            {0,0,0,0,0,0,0},{5,-1.4,.6,2.7,15,-12,-9},{9,-1.8,1,3.4,21,-17,-11},
            {12,.3,-.7,-5.8,-31,8,11},{14,.7,-.8,-6.1,-35,11,13},
            {18,.15,-.3,-3.2,-16,4,7},{23,-.3,.2,.5,4,-3,-2},{32,0,0,0,0,0,0}},
        { // Space: blade of the hand cuts across, rolls palm out, holds the gap open.
            {0,0,0,0,0,0,0},{6,-2.7,-1.0,.8,7,-20,-28},{9,-3,-.5,.5,10,-26,-36},
            {12,.9,.45,-1,-6,9,3},{16,3.6,1.3,-1.5,-12,34,31},
            {21,3.7,1.45,-1.1,-9,33,34},{27,1,.9,.1,2,9,8},{32,0,0,0,0,0,0}},
        { // Reality: pluck a filament at one side, weave it into a diagonal.
            {0,0,0,0,0,0,0},{6,-1.25,-1,1.2,18,14,-14},{10,-1.65,-.7,.4,12,19,-22},
            {12,-.5,.25,-1.2,0,4,-6},{17,2.8,2.4,-.3,-14,-22,32},
            {21,2,2.65,.5,-8,-17,38},{26,.5,.65,.6,3,2,6},{32,0,0,0,0,0,0}},
        { // Soul: offer an empty palm, then catch and draw its contents to the chest.
            {0,0,0,0,0,0,0},{5,1.3,-1.7,-1.8,-20,15,-23},{10,1.6,-2.3,-3,-28,21,-36},
            {12,1.35,-1.7,-2.9,-22,17,-35},{17,-.7,1,1.5,8,-13,-26},
            {22,-2,2.3,3.5,25,-28,-8},{26,-1.5,1.4,2,18,-18,-5},{32,0,0,0,0,0,0}},
        { // Time: wind forward, arrest on the beat, visibly rewind the same wrist arc.
            {0,0,0,0,0,0,0},{5,-1,-.4,.1,4,-7,21},{9,-.2,1.3,-.3,1,9,-9},
            {12,.8,1.9,-.7,-7,20,-47},{16,.8,1.9,-.7,-7,20,-47},
            {20,-.2,1.3,-.3,1,9,-9},{24,-1,-.4,.1,4,-7,21},{32,0,0,0,0,0,0}},
        { // Mind: two fingers draw to temple, sight and hold; no shaking while commanding.
            {0,0,0,0,0,0,0},{5,1.5,2.2,1.3,15,-12,-15},{9,1.7,2.6,1.8,18,-15,-17},
            {12,-1,1.2,-3,-13,7,8},{15,-1.1,1.3,-3.6,-16,9,10},
            {21,-1.1,1.3,-3.6,-16,9,10},{26,-.6,.7,-1,-4,3,5},{32,0,0,0,0,0,0}},
        { // Snap: shelf of tension at fingertip contact; short downward beat, then settle.
            {0,0,0,0,0,0,0},{5,.25,1.2,1.3,7,-8,13},{10,.55,2,1.5,11,-13,26},
            {16,.55,2,1.5,11,-13,26},{17,.55,2,1.5,11,-13,26},
            {18,-.4,-.4,-1.6,-10,9,-16},{20,-.55,-.7,-2,-14,13,-22},
            {24,.1,.3,.15,4,3,5},{32,0,0,0,0,0,0}}
    };
    private static int span(double[][] keys,double t){
        int k=0;
        while(k<keys.length-2 && t>keys[k+1][0])k++;
        return k;
    }
    private static double slope(double[][] keys,int k,int c){
        if(k==0 || k==keys.length-1)return 0;
        double[] a=keys[k-1],b=keys[k],e=keys[k+1];
        double v0=(b[c]-a[c])/(b[0]-a[0]),v1=(e[c]-b[c])/(e[0]-b[0]);
        return v0*v1<=0?0:2*v0*v1/(v0+v1);
    }
    private static double channel(double[][] keys,int k,int c,double t){
        double[] a=keys[k],b=keys[k+1];
        double dt=b[0]-a[0],u=clamp((t-a[0])/dt,0,1),v=1-u;
        return v*v*(1+2*u)*a[c]+u*u*(3-2*u)*b[c]
                +dt*u*v*(v*slope(keys,k,c)-u*slope(keys,k+1,c));
    }
    private static double hold(double t,double start,double loaded,double loose,double end){
        return ease((t-start)/(loaded-start))*ease((end-t)/(end-loose));
    }
    // j goes from pinky to index, k from knuckle to tip. The last joint no longer copies
    // the middle joint. A grip rolls inward; after contact the distal pad drags on release.
    private static double joint(int action,int j,int k,double t){
        double delay=.75*k, muscle=k==0?.80:k==1?1.0:.60;
        return switch(action){
            case POWER -> 75*muscle*hold(t,.65*j+delay,5+.70*j+delay,13.5+j+delay,23+j+delay)
                    +10*muscle*hold(t,8.5,11.5,14,20);
            case SPACE -> 47*muscle*hold(t,delay,5+delay,8.2,12.8)
                    -(k==0?13:k==1?4:6)*hold(t,8+(3-j)*.6+delay,12+(3-j)*.6+delay,20,31)
                    +8*muscle*hold(t,23+delay,26+delay,27+delay,32);
            case REALITY -> (j==3?42:j==2?25:58)*muscle*hold(t,delay,6+delay,10,15)
                    +(j==3?(k==0?31:k==1?45:15):j==2?15*muscle:59*muscle)
                    *hold(t,8+j*.55+delay,13+j*.55+delay,20+j*.5,31);
            case SOUL -> -(k==0?13:5)*hold(t,delay,5+delay,8+j*.5,15)
                    +(25+5*j+(k==1?8:0))*muscle*hold(t,9+1.4*j+delay,14+1.4*j+delay,22+delay,32);
            case TIME -> 25*muscle*hold(t,delay,4+delay,6,10)
                    +(j==1||j==3?61:-6)*muscle*hold(t,6+delay,12,16,22-delay)
                    +25*muscle*hold(t,18+delay,23+delay,25,32);
            case MIND -> (j<2?62:46)*muscle*hold(t,delay,5+delay,8,13+delay)
                    +(j<2?74:-8)*muscle*hold(t,8+delay,12+delay,21+delay,31.7);
            case ALL -> j==2? // pad braced against the side of the thumb before it slips away
                    (k==0?56:k==1?78:28)*hold(t,delay,8+delay,17,19)
                    +(k==0?62:k==1?54:40)*hold(t,17,18.75+delay*.24,20+delay,31.8)
                    :(j<2?58:8)*muscle*hold(t,delay,7+delay,17+delay,29+delay)
                    +(j==3?-9:13)*muscle*hold(t,17,18.9+delay,21+delay,31.8);
            default -> 0;
        };
    }
    /** Stage owns the physical sockets. Preparation is local; the active gesture comes from the server. */
    public static void glove(Draw d,int stage,int preparedMask,int mask,double age,double tick,boolean commanding,boolean motion){
        glove(d,stage,preparedMask,mask,age,tick,commanding,motion,0);
    }
    /** Only the owner of a validated private Estalo session may show its actual applied-channel light. */
    public static void glove(Draw d,int stage,int preparedMask,int mask,double age,double tick,boolean commanding,boolean motion,int confirmedSnapEffects){
        if(mask==ALL && stage!=6)mask=0;
        int action=gesture(mask,motion?age:(age>=0&&age<LENGTH?0:-1));
        double t=action==0?0:motion?(age*(mask==ALL?1:Integer.bitCount(mask)))%LENGTH:16;
        if(!motion)tick=0;
        boolean sustained=action==0 && commanding;
        if(sustained){action=MIND;t=16;}
        SnapChoreography.Frame snap=action==ALL?SnapChoreography.sample(t):null;
        double prep=pulse(t,0,5,11),reach=ease((t-7)/5)*ease((32-t)/11);
        double breath=sin(tick*.095);
        double still=action==0?1:1-hold(t,0,5,24,32);
        d.push();
        d.move(0,.3*breath*still,0);
        d.turn(2,2.5*breath*still);
        if(action!=0){
            double[][] keys=WRIST[action==ALL?6:Integer.numberOfTrailingZeros(action)];
            int k=span(keys,t);
            d.move(channel(keys,k,1,t),channel(keys,k,2,t),channel(keys,k,3,t));
            d.turn(0,channel(keys,k,4,t));d.turn(1,channel(keys,k,5,t));d.turn(2,channel(keys,k,6,t));
        }
        d.part(8+clamp(stage,0,6));
        // Two raised prongs bracket a prepared stone; the socket stays readable without colour,
        // movement or full-brightening the whole gauntlet. At most six tiny cubes for one player.
        int selected=action==ALL?0:GauntletReadout.preparedMask(stage,preparedMask);
        for(int i=0;i<6;i++)if((selected&(1<<i))!=0){
            double spread=i==5?2.3:.72;
            for(int side=-1;side<=1;side+=2){
                d.push();
                d.move(STONE_X[i]+side*spread,STONE_Y[i]+(i==5?1.08:.59),STONE_Z[i]+(i==5?1.58:1.15));
                d.turn(2,45);
                d.part(34+i);
                d.pop();
            }
        }
        for(int j=0;j<4;j++){
            double spread=switch(action){
                case POWER -> (1.5-j)*2.8*prep;
                case SPACE -> (1.5-j)*(11*hold(t,7+(3-j)*.7,13+(3-j)*.7,20,31)-3*prep);
                case REALITY -> (j==3?14:j==2?-8:j==0?5:0)*hold(t,1,7,12,18)
                        +(j==3?7:j==2?-11:2)*reach;
                case SOUL -> (1.5-j)*(12*prep+6*reach);
                case TIME -> (1.5-j)*(9*reach-4*prep);
                case MIND -> (j==2?6:j==3?-6:0)*reach;
                case ALL -> j==2?-4.6*hold(t,0,8,17,19)+4*hold(t,17,19,22,32):0;
                default -> 0;
            };
            if(snap!=null)spread=snap.digit(j,0);
            double x=(j-1.5)*2.71;
            d.push();
            pivot(d,x,3.6,0,2,spread);
            if(snap!=null)pivot(d,x,3.6,0,1,snap.digit(j,1));
            double idleBend=(7+4*sin(tick*.10-j*.65))*(snap!=null?snap.idle():still);
            for(int k=0;k<3;k++){
                double bend=idleBend*(k==0?.77:k==1?.95:.60)+(snap==null?joint(action,j,k,t):snap.digit(j,k+2));
                pivot(d,x,3.6+k*LENGTHS[j]/3,snap==null?-.23*k:-.23*k+snap.flexZ(j,bend),0,-bend);
                d.part(15+j*3+k);
            }
            d.pop();
        }
        d.push();
        double thumb=switch(action){
            case POWER -> 64*hold(t,1.5,9,16,27);
            case SPACE -> 35*prep-26*reach;
            case REALITY -> 51*hold(t,0,7,11,19)+20*reach;
            case SOUL -> -27*prep+21*hold(t,12,19,22,31);
            case TIME -> 19*prep-11*reach+8*pulse(t,19,23,30);
            case MIND -> 25*prep+36*reach;
            case ALL -> 74*hold(t,1,8,17,19)-12*hold(t,17,18.65,20,31.5);
            default -> 0;
        };
        if(snap!=null){
            double[] p=snap.thumbPivot(t);
            pivot(d,p[0],p[1],p[2],2,snap.thumbZ()+3*breath*snap.idle());
            pivot(d,p[0],p[1],p[2],1,snap.thumbY());
            pivot(d,p[0],p[1],p[2],0,snap.thumbX());
        }else{
            pivot(d,5.8,.2,0,2,thumb+3*breath*still);
            pivot(d,5.8,.2,0,0,-thumb*.64);
        }
        d.part(27);
        d.pop();
        // Light travels through the socket before release. These are opaque baked facets
        // on this hand, not world particles. At most six, none in reduced motion.
        if(motion && action!=0 && action!=ALL && !sustained && t>=2 && t<27){
            int stone=Integer.numberOfTrailingZeros(action);
            double beat=action==ALL?18:12;
            for(int i=0;i<6;i++){
                int id=action==ALL?i:stone;
                double sx=STONE_X[id],sy=STONE_Y[id],sz=STONE_Z[id]+1.45;
                double f=i/5.,side=(i&1)==0?-1:1;
                double x,y,z;
                if(t<beat){
                    double u=clamp((t-2)/(beat-2)*1.40-f*.40,0,1);
                    double lane=(f-.5)*2.4;
                    // From the cuff, following a narrow engraved channel to the selected bezel.
                    x=(lane+sx*.38)*(1-u)+sx*u;
                    y=(-6.8+.65*f)*(1-u)+sy*u;
                    z=3.5*(1-u)+sz*u+.45*sin(PI*u);
                }else{
                    double u=clamp((t-beat)/(27-beat)*1.35-f*.34,0,1);
                    double k=ease(u),theta=f*(PI*1.6)-PI*.80;
                    x=sx;y=sy;z=sz;
                    switch(action){
                        case POWER -> {x+=side*(.3+.8*f)*k;y+=(f-.5)*2*k;z+=11*k;}
                        case SPACE -> {x+=side*6.5*k;y+=(f-.5)*7*k;z+=k;}
                        case REALITY -> {x+=side*(1+f)*2.6*k;y+=(f-.25)*7*k;z+=1.8*k*sin(PI*f);}
                        case SOUL -> {double bloom=pulse(u,0,.32,1);x+=cos(theta)*bloom*5;
                            y+=sin(theta)*bloom*4-4*k;z+=2.8*bloom;}
                        case TIME -> {double angle=theta+(u<.55?u*3.4:1.87-(u-.55)*2.9);
                            x+=4.3*k*cos(angle);y+=4.3*k*sin(angle);z+=k;}
                        case MIND -> {x-=.23*f*k;y+=4.6*k;z+=(3.5+8*f)*k;}
                        case ALL -> {double a6=i*PI/3;x+=cos(a6)*7*k;y+=sin(a6)*7*k;z+=4*k;}
                        default -> {}
                    }
                }
                d.push();d.move(x,y,z);d.turn(2,45+20*(t/32+f));d.part(34+id);d.pop();
            }
        }
        // No local wave/ash: actual accepted-cell effects belong exclusively to the private server ledger.
        if(motion&&snap!=null&&confirmedSnapEffects>0&&(confirmedSnapEffects&~ALL)==0&&t>=2&&t<21){
            for(int i=0;i<6;i++)if((confirmedSnapEffects&(1<<i))!=0){
                double start=2+i*1.2,k=ease((t-start)/(16-start))*(1-ease((t-18)/3));
                if(k<=.012)continue;
                d.push();
                d.move(STONE_X[i]+((i&1)==0?1:-1)*.65*(1-k),STONE_Y[i]-.36*(1-k),STONE_Z[i]+1.3+.30*k);
                d.turn(2,45);d.part(34+i);d.pop();
            }
        }
        int lit=motion&&action!=ALL?d.energySocket():-1;
        if(lit>=0 && lit<clamp(stage,0,6)){
            d.push();d.move(STONE_X[lit],STONE_Y[lit],STONE_Z[lit]+1.02);d.energyAtSocket();d.pop();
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
