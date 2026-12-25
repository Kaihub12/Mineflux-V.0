package br.com.mineflux.core;

/** Cosmetic local Estalo charge and a bounded directional distortion envelope. Does NOT draw
 * ashes or sample world state. The only target is the server-selected starting voxel; accepted
 * block effects use SnapMotion.acceptedAsh through the verified receipt ledger separately. */
public final class SnapField {
    private SnapField(){}
    public static final int MAX=22, LOW=7;
    private static final int[] COLORS={0xC06DFF,0x548AFF,0xFF404F,0xFFA14B,0x4DE59B,0xFFDF63};
    public record V(double x,double y,double z) {
        boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
        V add(V a){return new V(x+a.x,y+a.y,z+a.z);}
        V mul(double k){return new V(x*k,y*k,z*k);}
        V sub(V a){return add(a.mul(-1));}
        double len2(){return x*x+y*y+z*z;}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        V unit(){return mul(1/Math.sqrt(len2()));}
    }
    // Approximate dorsal fan in the camera-relative wrist basis. Actual six physical
    // sockets and mirrored finger animation are drawn by ArsenalMotion, not this field.
    private static final double[] SOCKET_SIDE={-.075,.225,.075,-.225,.318,0},
            SOCKET_UP={.19,.19,.19,.19,-.04,-.01};
    private static final V UP=new V(0,1,0), EAST=new V(1,0,0);
    /** Aim may be a completely uncollectable block: only a narrow energy crest is allowed.
     * Do not replace a missing/broken aim by a client look ray, camera flash, or target guess.
     * The adapter owns freeze-at-contact and culling; these positions are world coordinates. */
    public static int draw(V hand,V target,double age,int effectiveMask,int quota,boolean reduced,boolean low,PowerField.Sink sink) {
        if(reduced || quota<=0 || sink==null || hand==null || target==null || !hand.finite() || !target.finite())return 0;
        var frame=SnapMotion.sample(age,effectiveMask,false,true);
        if(frame.beat()==SnapMotion.Beat.IDLE || age<=0)return 0;
        V delta=target.sub(hand);
        double dist2=delta.len2();
        if(dist2<.0025 || dist2>144)return 0;
        int allowed=Math.min(low?LOW:MAX,quota);
        V f=delta.unit(), lateral=f.cross(UP);
        if(lateral.len2()<.000001)lateral=f.cross(EAST);
        V side=lateral.unit(), up=side.cross(f).unit();
        double distance=Math.sqrt(dist2);
        int count=0;
        // The charge forms a deliberate pinch. At very low detail one ivory mote is enough.
        if(age<18) {
            double charge=frame.gather(), centerZ=Math.min(.28,distance*.35);
            V focal=hand.add(f.mul(centerZ));
            double opacity=.64*ramp(age,0,4);
            if(opacity>0) {
                double advance=ramp(age,12,18);
                V leading=low && allowed==1 && age>=15?hand.add(delta.mul(advance)):focal;
                mark(sink,leading,.045+.067*charge,0xF4E3CA,opacity,PowerField.GLOW,0); count++;
                if(!low && count<allowed && advance>0){
                    // A thin directional indication approaches the selected face by tick 18.
                    // It is only energy in air, not a fracture or proof of mining.
                    V head=hand.add(delta.mul(advance));
                    V prior=hand.add(delta.mul(Math.max(0,advance-.13)));
                    beam(sink,prior,head,.024,0xE4C39A,.46);count++;
                }
            }
            if(count>=allowed)return count;
            for(int i=0;i<6 && count<allowed;i++){
                int bit=1<<i;double signal=frame.channel(bit);
                if(signal<=.002)continue;
                // Six fitted channels, compact and pulled along short folded lines into the pinch.
                double spread=1.08+.28*(1-charge), sx=SOCKET_SIDE[i]*spread, sy=SOCKET_UP[i]*spread;
                V p=hand.add(side.mul(sx)).add(up.mul(sy)).add(f.mul(Math.min(.12,distance*.20)));
                V elbow=hand.add(side.mul(sx*.44)).add(up.mul(sy*.50+.023)).add(f.mul(centerZ*.72));
                beam(sink,p,elbow,.024+.012*signal,COLORS[i],.68*signal);count++;
                if(!low && count<allowed){beam(sink,elbow,focal,.027,COLORS[i],.76*signal);count++;}
            }
            return count;
        }
        // A restrained wave of space bends away from the wrist at contact.
        // The six accepted blocks per server tick are NOT inferred from this cone.
        double decay=1-ramp(age,21,31);
        if(decay<=0)return 0;
        double u=ramp(age,18,23);
        // Contact at tick 18, aligned with the first real server batch, then
        // dissipate locally; never send a lagging second hit toward the already mined cells.
        V crest=target.sub(f.mul(.04+.10*u));
        double radius=.15+.31*u;
        mark(sink,crest,.12+.13*frame.crest(),0xE8D6BC,.72*decay,PowerField.GLOW,0);count++;
        // Chevron-like curved wavelets, not an opaque sphere or world-sized shockwave.
        for(int i=0;i<6 && count<allowed;i++){
            if((effectiveMask&(1<<i))==0)continue;
            double a=i*Math.PI/3, a1=a+.31, a2=a+.71;
            double r=radius*(.69+.12*(i%3));
            V p=crest.add(side.mul(Math.cos(a)*r)).add(up.mul(Math.sin(a)*r)).sub(f.mul(.23));
            V q=crest.add(side.mul(Math.cos(a1)*radius*.66)).add(up.mul(Math.sin(a1)*radius*.66)).sub(f.mul(.07));
            V z=crest.add(side.mul(Math.cos(a2)*radius)).add(up.mul(Math.sin(a2)*radius)).sub(f.mul(.21));
            beam(sink,p,q,.037,COLORS[i],decay*.69);count++;
            if(!low && count<allowed){beam(sink,q,z,.028,0xF0DECB,decay*.45);count++;}
        }
        if(!low && count<allowed){
            // A second dim saddle shape trails the front by fractions of a block.
            V tail=crest.sub(f.mul(Math.min(.38,distance*.2)));
            for(int i=0;i<4 && count<allowed;i++){
                double a=i*Math.PI/2;
                V p=tail.add(side.mul(Math.cos(a)*radius*.66)).add(up.mul(Math.sin(a)*radius*.66));
                V q=tail.add(side.mul(Math.cos(a+.52)*radius*.82)).add(up.mul(Math.sin(a+.52)*radius*.82)).sub(f.mul(.13));
                beam(sink,p,q,.028,0xA999B9,.23*decay);count++;
            }
        }
        return count;
    }
    private static double ramp(double t,double a,double b){return PowerField.smooth((t-a)/(b-a));}
    private static void beam(PowerField.Sink s,V a,V b,double w,int rgb,double alpha){s.beam(a.x,a.y,a.z,b.x,b.y,b.z,w,rgb,alpha,PowerField.LIGHTNING);}
    private static void mark(PowerField.Sink s,V a,double w,int rgb,double alpha,int kind,double angle){s.sprite(a.x,a.y,a.z,w,rgb,alpha,kind,angle);}
}

