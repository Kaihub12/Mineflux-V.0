package br.com.mineflux.core;

import static br.com.mineflux.core.Infinity.*;
import static java.lang.Math.*;

/**
 * Coreografia da energia em blocos, relativa ao dorso do punho (x=lateral, y=cima, z=frente).
 * Cada segmento é uma fita com largura própria, não uma partícula. Serve ao jogo e à prévia.
 * Sem relógio global, RNG ou efeitos colaterais. Nenhum destes gestos altera o mundo.
 */
public final class GemSignature {
    public static final int LENGTH=32, MAX_STROKES=24;
    private static final double TAU=2*PI;
    private static final int[] TONES={0xba63ff,0x549eff,0xff476d,0xffa14d,0x4de4a2,0xffe989};
    private static final int[] LIGHT={0xf4d9ff,0xcceaff,0xffd3d5,0xffe4bc,0xd2ffdc,0xfff9d1};
    @FunctionalInterface
    public interface Stroke {
        void line(double ax,double ay,double az,double bx,double by,double bz,double halfWidth,int rgb);
    }
    private record P(double x,double y,double z){}
    private static final P PALM=new P(0,0,0);
    private static void line(Stroke out,P a,P b,double width,int color){
        out.line(a.x,a.y,a.z,b.x,b.y,b.z,width,color);
    }
    /** Zero = no event; positive = acknowledged cast; negative = one newly seated stone. */
    public static int confirmed(boolean hadView,int oldStage,int newStage,boolean pulse,int gesture){
        if(!hadView || !pulse || newStage<0 || newStage>6 || oldStage<0 || oldStage>6)return 0;
        if(gesture!=0){
            int available=(1<<newStage)-1;
            return gesture>0 && (gesture&~available)==0 && (gesture==ALL || Integer.bitCount(gesture)<=3)?gesture:0;
        }
        return newStage>oldStage?-(1<<(newStage-1)):0;
    }
    private static double smooth(double t){t=clamp(t,0,1);return t*t*(3-2*t);}
    private static P circle(double r,double a,double z){return new P(r*cos(a),r*sin(a),z);}
    private static P mix(P a,P b,double t){
        return new P(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t);
    }
    private static P plus(P a,double x,double y,double z){return new P(a.x+x,a.y+y,a.z+z);}
    private static int tone(int gem){return TONES[Integer.numberOfTrailingZeros(gem)];}
    private static int light(int gem){return LIGHT[Integer.numberOfTrailingZeros(gem)];}

    /** Emits 0..min(detail,24) segments; non-finite ages, unsupported masks and zero detail are inert. */
    public static int draw(int mask,double age,boolean unlock,int detail,Stroke out){
        if(detail<4 || mask<=0 || (mask&~ALL)!=0 || !Double.isFinite(age) || age<0 || age>=LENGTH)return 0;
        int n=Integer.bitCount(mask);
        if((unlock && n!=1) || (!unlock && mask!=ALL && n>3))return 0;
        int cap=min(detail,MAX_STROKES);
        if(unlock)return seat(mask,age,cap,out);
        int gem=ArsenalMotion.gesture(mask,age);
        // Same segment of the 32-tick sequence as the finger rig, even for a two-/three-gem cast.
        double t=(age*(mask==ALL?1:n))%LENGTH;
        // Fade by thickness: the game's solid vertex format has no alpha. Never flash the screen.
        // The pose breaks on 12 (18 for the snap). All animations use the *confirmed* gesture clock.
        if(t<=0 || t>=31.5)return 0;
        double gain=smooth(t/3.0)*smooth((31.5-t)/8.0);
        return switch(gem){
            case POWER -> shock(t,cap,out,gain);
            case SPACE -> gates(t,cap,out,gain);
            case REALITY -> fracture(t,cap,out,gain);
            case SOUL -> recall(t,cap,out,gain);
            case TIME -> rewind(t,cap,out,gain);
            case MIND -> command(t,cap,out,gain);
            case ALL -> iris(t,cap,out,gain);
            default -> 0;
        };
    }
    private static double sat(double x){return clamp(x,0,1);}
    private static double release(double t){return smooth((t-11)/5);}
    private static double wave(double x){return sin(PI*sat(x));}
    private static int blend(int a,int b,double k){
        int r=(int)round(((a>>16)&255)*(1-k)+((b>>16)&255)*k);
        int g=(int)round(((a>>8)&255)*(1-k)+((b>>8)&255)*k);
        int v=(int)round((a&255)*(1-k)+(b&255)*k);
        return r<<16|g<<8|v;
    }

    // POWER. Expansion is driven from a visible throat at the knuckles. Three joined petals
    // hang from a single shaft, with a pressure ridge running round their tips, not floating spikes.
    private static int shock(double t,int cap,Stroke out,double gain){
        int budget=cap-2,n=min(3,budget/2),per=min(6,budget/n);
        double charge=smooth(t/11),go=smooth((t-11)/12),burst=release(t);
        double rad=.066-.047*charge+.132*burst+.026*go,z=.047-.024*charge+.46*go;
        P throat=new P(0,0,.014+z*.40),nose=new P(0,.012*burst,z+.025);
        int rim=blend(tone(POWER),light(POWER),.27+.42*wave((t-10)/13));
        line(out,PALM,throat,.017*gain,tone(POWER));
        line(out,throat,nose,(.008+.009*burst)*gain,rim);
        for(int j=0;j<n;j++){
            double a=TAU*(j+.12)/n+(.48-.40*charge)+.30*go;
            P shoulder=circle(rad*.70,a-.27,z*.73),crest=circle(rad,a,z+.01);
            P right=circle(.95*rad,a+PI/n,z-.018);
            line(out,throat,shoulder,.009*gain,tone(POWER));
            line(out,shoulder,crest,.012*gain,rim);
            if(per>=3)line(out,crest,right,.010*gain,rim);
            if(per>=4)line(out,right,circle(rad,a+TAU/n,z+.01),.006*gain,tone(POWER));
            if(per>=5)line(out,nose,crest,.008*gain,tone(POWER));
            if(per>=6)line(out,mix(shoulder,crest,.45),mix(nose,crest,.72),.012*gain,rim);
        }
        return 2+n*per;
    }

    // SPACE. One continuous bent path threads both oblique mouths, anchored at the actual stone.
    // The rims share points with that path. No crossing cut or gap as the shuttle crosses the void.
    private static P mouth(double a,double r,double z,double tilt,double dx,double dy){
        return new P(dx+r*cos(a)*cos(tilt),dy+r*.86*sin(a),z+r*cos(a)*sin(tilt));
    }
    private static P passage(P a,P b,double u){
        P v=mix(a,b,u);double h=sin(PI*u);
        return plus(v,.034*h,.036*h,.011*h);
    }
    private static int gates(double t,int cap,Stroke out,double gain){
        int path=cap>=14?4:cap>=8?3:2,sides=(cap-path)/2;
        double lift=smooth(t/10),go=release(t),fold=smooth((t-22)/8);
        double r=.025+.079*lift-.060*fold,depth=.05+.225*go+.06*fold;
        double farX=-.020-.092*go,farY=.012+.050*go,tiltA=.13+.52*go,tiltB=-.66+.25*go;
        P entry=mouth(0,r,.043,tiltA,0,0),exit=mouth(0,r*.85,.043+depth,tiltB,farX,farY);
        line(out,PALM,entry,.009*gain,tone(SPACE));
        for(int i=1;i<path;i++){
            double u0=(i-1.)/(path-1),u1=i/(double)(path-1);
            double lit=1-sat(2.5*abs((u0+u1)*.5-smooth((t-9)/13)));
            line(out,passage(entry,exit,u0),passage(entry,exit,u1),(.003+.009*lit)*gain,
                    blend(tone(SPACE),light(SPACE),lit*.88));
        }
        for(int k=0;k<2;k++){
            double rad=r*(k==0?1:.85), tilt=k==0?tiltA:tiltB,z=.043+k*depth,dx=k*farX,dy=k*farY;
            for(int j=0;j<sides;j++){
                // At the narrowest LOD keep an honest crescent per mouth instead of a zero-length ring.
                double extent=sides<3?PI*1.20:TAU;
                double a=extent*j/sides,b=extent*(j+1)/sides;
                double q=.5+.5*cos(a-TAU*smooth(t/22)*(k==0?1:-1));
                line(out,mouth(a,rad,z,tilt,dx,dy),mouth(b,rad,z,tilt,dx,dy),
                        (.004+.008*q)*gain,blend(tone(SPACE),light(SPACE),.08+.50*q*q));
            }
        }
        return path+2*sides;
    }

    // REALITY. One continuous pleated strip starts at the gem rather than throwing loose triangles.
    // Each hinge changes height and alternating facets shear across a single zigzag spine.
    private static P pleat(double u,double turn,double t){
        double fold=smooth((t-5-3*u)/10),fade=.32+.68*fold;
        return new P(u*(.075+.083*fold)+.026*sin(PI*u),u*.072+.016*turn*fade,
                .016+u*(.032+.235*fold)+.009*turn);
    }
    private static int fracture(double t,int cap,Stroke out,double gain){
        int sections=min(5,(cap-1)/3),per=min(4,(cap-1)/sections);
        P prev=PALM;
        for(int j=0;j<sections;j++){
            double u=(j+1.)/sections,sg=(j&1)==0?1:-1;
            double pressure=smooth((t-6-3*u)/10),curl=smooth((t-17)/12);
            P node=pleat(u,sg,t);
            double span=(.021+.057*pressure+.014*curl)*sin(.16*PI+.68*PI*u);
            P ridge=plus(mix(prev,node,.52),-sg*span,sg*span*(1.00-.84*curl),.010+.035*pressure);
            int hot=blend(tone(REALITY),light(REALITY),.14+.54*wave((t-4-j)/15));
            line(out,prev,node,(.008+.005*pressure)*gain,tone(REALITY));
            line(out,prev,ridge,.008*gain,hot);line(out,ridge,node,.005*gain,tone(REALITY));
            if(per==4)line(out,mix(prev,ridge,.46),mix(ridge,node,.54),.012*gain,hot);
            prev=node;
        }
        // A thinning continuation of the last crease, visibly pulling the folded sheet out.
        line(out,prev,plus(prev,.026,.011,.016+.024*release(t)),.005*gain,light(REALITY));
        return sections*per+1;
    }

    // SOUL. Two smooth comet filaments always terminate in the stone. The bright leading knot
    // is carried inward along their curves. Both tails remain attached as the last ember arrives.
    private static P filament(double u,int side,double t){
        double s=sin(PI*u),coil=TAU*(u*.77+.032*smooth(t/12));
        return new P(side*(.026*u+.082*s*cos(coil)),(.066+.040*side)*u+.071*s*sin(coil),.42*u);
    }
    private static int recall(double t,int cap,Stroke out,double gain){
        int per=cap/2,distal=per>=5?2:1,steps=per-distal;
        double u=smooth((t-4)/21),front=.90*(1-u)+.012;
        double tail=.075+.28*u-.234*smooth((t-20)/10);
        for(int j=0;j<2;j++){
            int side=j==0?-1:1;P head=filament(front,side,t),prev=head;
            for(int k=1;k<=steps;k++){
                double f=k/(double)steps;P next=filament(front*(1-f),side,t);
                double hot=1-f;
                line(out,prev,next,(.003+.008*hot*hot)*gain,blend(tone(SOUL),light(SOUL),.60*hot*hot));prev=next;
            }
            prev=head;
            for(int k=1;k<=distal;k++){
                P next=filament(front+tail*k/distal,side,t);
                line(out,prev,next,(k==1?.012:.006)*gain,k==1?light(SOUL):tone(SOUL));prev=next;
            }
        }
        return 2*per;
    }

    // TIME. The underside of the dial grows from the bezel, with a connected metallic rim.
    // Stop *with the wrist* on ticks 12–16, then retrace the same arc. Shorter ghost ticks lag
    // behind the real sweep, anchored to a band instead of disconnected numerals.
    private static P dialAt(double r,double a,double z,double tilt){
        double y=r*sin(a);
        return new P(r*cos(a),y*cos(tilt),z+y*sin(tilt));
    }
    private static double clockAngle(double t){
        return .38+1.86*smooth(t/12)-3.45*smooth((t-16)/10);
    }
    private static int rewind(double t,int cap,Stroke out,double gain){
        int echoes=cap>=18?2:0, teeth=cap<8?0:min(6,(cap-3-echoes)/3);
        int rim=cap-3-echoes-teeth;
        double r=.042+.086*smooth(t/10)-.044*smooth((t-23)/8);
        double tilt=.62-.49*smooth(t/11)+.35*smooth((t-18)/10),z=.107;
        P hub=new P(0,0,z),base=dialAt(r,-PI/2,z,tilt);
        line(out,PALM,base,.0075*gain,tone(TIME));
        for(int j=0;j<rim;j++){
            double extent=rim<3?1.42*PI:TAU;
            double a=-PI/2+extent*j/rim,b=-PI/2+extent*(j+1)/rim;
            P left=dialAt(r,a,z,tilt);
            line(out,left,dialAt(r,b,z,tilt),(.004+.003*(1+sin(a)))*gain,tone(TIME));
            if(j<teeth)line(out,left,dialAt(r*(j%2==0?.68:.82),a,z,tilt),.004*gain,tone(TIME));
        }
        double a=clockAngle(t);
        line(out,hub,dialAt(.99*r,a,z+.003,tilt),.008*gain,light(TIME));
        line(out,hub,dialAt(.49*r,PI/2-a*.47,z+.004,tilt),.006*gain,tone(TIME));
        for(int i=1;i<=echoes;i++){
            // Reabsorb the echo at the instant the dial locks; no trailing drift during the hold.
            double old=clockAngle(t>=12&&t<=16?12:max(0,t-i*1.5));
            line(out,dialAt(r*.51,old,z+i*.005,tilt),dialAt(r*.85,old,z+i*.005,tilt),
                    (.0045-i*.0007)*gain,tone(TIME));
        }
        return rim+teeth+3+echoes;
    }

    // MIND. An amber nerve grows out of the socket, through a thick stern and into finer
    // branches. Pulses run out along *connected curves*, returning to the root in the last beat.
    private static int command(double t,int cap,Stroke out,double gain){
        int shaft=cap>=8?2:1,arms=min(3,cap-shaft),per=min(7,(cap-shaft)/arms);
        double charge=smooth(t/10),go=release(t);
        P stem=new P(.018*charge,.016+.021*charge,.042+.029*charge);
        P hub=new P(-.004,.016+.041*charge,.055+.11*go);
        if(shaft==2){
            line(out,PALM,stem,.015*gain,tone(MIND));line(out,stem,hub,.011*gain,light(MIND));
        }else line(out,PALM,hub,.012*gain,light(MIND));
        for(int j=0;j<arms;j++){
            double a=PI/2+TAU*j/arms,dx=cos(a),dy=sin(a),reach=.018+.084*smooth((t-9)/8);
            P elbow=plus(hub,.72*dx*reach,dy*reach*.39,.032+.024*go);
            P node=plus(hub,dx*reach,dy*reach*.76,.067+.063*go);
            double spread=.012+.055*smooth((t-12-j*.5)/8);
            P tipL=plus(node,dx*.024-dy*spread,dy*.024+dx*spread,.036+.034*go);
            P tipR=plus(node,dx*.024+dy*spread,dy*.024-dx*spread,.020+.024*go);
            double pulse=wave((t-7-j*.55)/13);
            line(out,hub,per==1?node:elbow,(.006+.004*pulse)*gain,tone(MIND));
            if(per>=2)line(out,elbow,node,.007*gain,blend(tone(MIND),light(MIND),.70*pulse));
            if(per>=3)line(out,node,tipL,.0058*gain,tone(MIND));
            if(per>=4)line(out,node,tipR,.0042*gain,tone(MIND));
            if(per>=5){double head=(.16+.82*smooth((t-9-j*.5)/9))*(1-.78*smooth((t-21)/8));
                line(out,mix(node,tipL,max(0,head-.26)),mix(node,tipL,head),.011*gain,light(MIND));}
            if(per>=6)line(out,tipL,plus(tipL,-dy*.012,dx*.012,.026),.0035*gain,tone(MIND));
            if(per>=7)line(out,tipR,plus(tipR,dy*.021,-dx*.021,-.013),.0035*gain,tone(MIND));
        }
        return shaft+arms*per;
    }

    // Snap. A bright thread rises from the gem to the moving membrane, joining all six colours.
    // The centre folds shut on 18 and the peripheral front keeps moving after the hand relaxes.
    private static int iris(double t,int cap,Stroke out,double gain){
        int blades=min(6,cap-1),per=(cap-1)/blades;
        double squeeze=smooth(t/17.5),go=smooth((t-18)/9);
        double rs=.022+.076*(1-squeeze)+.068*go,z=.022+.335*go;
        P center=new P(0,0,z+.012);line(out,PALM,center,(.004+.009*wave((t-15)/10))*gain,0xf6dcad);
        for(int j=0;j<blades;j++){
            int gem=1<<j;double a=(j+.1)*TAU/blades,twist=.88*(1-squeeze)+.57*go;
            P tip=circle(rs*.48,a+.52,z*.87),rim=circle(rs+.100*go,a+twist,z);
            line(out,center,per==1?rim:tip,.006*gain,tone(gem));
            if(per>=2)line(out,tip,rim,.009*gain,light(gem));
            if(per>=3)line(out,rim,circle(rs+.100*go,a+twist+TAU/blades,z),.005*gain,tone(gem));
        }
        return 1+blades*per;
    }
    // Acquisition, not casting: faceted stone descends in 3D then docks and leaves a closing collar.
    private static int seat(int gem,double age,int cap,Stroke out){
        double travel=smooth((age-3)/15), close=smooth((age-17)/8), hold=smooth((31-age)/5);
        if(hold<=0)return 0;
        double u=1-travel,r=.026+.025*u;
        P c=new P(-.114*u,.22*u+.012,.20*u+.012);
        P top=plus(c,0,r*1.65,0),bottom=plus(c,0,-r*1.28,0);
        int sides=cap>=12?4:2;
        double phase=.65*PI+.9*PI*travel;
        int used=0;
        for(int j=0;j<sides;j++){
            double a=phase+TAU*j/sides;
            P eq=plus(c,r*cos(a),0,r*sin(a));
            line(out,top,eq,.007*hold,light(gem));line(out,eq,bottom,.006*hold,tone(gem)); used+=2;
            if(sides==4){P right=plus(c,r*cos(a+PI/2),0,r*sin(a+PI/2));
                line(out,eq,right,.006*hold,tone(gem));used++;}
        }
        int n=min(6,cap-used);
        if(age>=15 && n>=3){
            double ring=.030+.074*(1-close);
            for(int i=0;i<n;i++){
                double a=i*TAU/n,b=(i+.78)*TAU/n;
                line(out,new P(ring*cos(a),-.019,.012+ring*sin(a)),new P(ring*cos(b),-.019,.012+ring*sin(b)),.006*hold,light(gem));
            }
            used+=n;
        }
        return used;
    }
    private GemSignature(){}
}
