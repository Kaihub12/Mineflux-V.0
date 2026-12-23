import br.com.mineflux.core.PowerField;
import java.util.HashSet;
import static br.com.mineflux.core.Infinity.*;

/** Replays the source data sent to the client renderer. Not a substitute for observing a real client. */
public final class PowerFieldTest {
    static final int[] STONES={POWER,SPACE,REALITY,SOUL,TIME,MIND,ALL};
    static final long SEED=0xcbf29ce484222325L;
    static final class Probe implements PowerField.Sink {
        int n, visible, kinds, beams, visibleBeams; final double[] strongest=new double[PowerField.MATERIALS]; long signature=SEED, positions=SEED; double highZ=-5, lowZ=5, weight, meanZ, alphaMax, energy;
        double headX,headY,headZ;
        static long add(long h,double d){return (h^Double.doubleToLongBits(d))*0x100000001b3L;}
        @Override public void sprite(double x,double y,double z,double r,int rgb,double a,int kind,double angle) {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Double.isFinite(r)
             ||!Double.isFinite(a)||!Double.isFinite(angle)||Math.abs(x)>2.50001||Math.abs(y)>2.50001
             ||z<-.30001||z>4.00001||r<=0||r>.60001||rgb<0||rgb>0xffffff||a<0||a>1||kind<0||kind>=PowerField.MATERIALS)
                throw new AssertionError("Non-finite, invalid or out-of-bounds sprite ("+x+","+y+","+z+") r="+r+" a="+a+" type="+kind);
            if(n++==0){headX=x;headY=y;headZ=z;}
            positions=add(add(add(positions,x),y),z);
            signature=add(add(add(add(add(add(add(add(signature,x),y),z),r),rgb),a),kind),angle);
            if(a>.01){
                visible++; strongest[kind]=Math.max(strongest[kind],a*r); kinds|=1<<kind; highZ=Math.max(highZ,z);lowZ=Math.min(lowZ,z);
                double w=r*r*a;meanZ+=w*z;weight+=w;
            }
            alphaMax=Math.max(alphaMax,a);
            energy+=a*r*r;
        }
        @Override public void beam(double ax,double ay,double az,double bx,double by,double bz,double w,int rgb,double a,int kind){
            point(ax,ay,az);point(bx,by,bz);beams++;
            double dx=bx-ax,dy=by-ay,dz=bz-az,length=Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(a>.05 && length>.03)visibleBeams++;
            // Preserve midpoint-based aggregate statistics, but compare both endpoints and the
            // primitive topology as well. Two opposing segments with identical midpoints differ.
            sprite((ax+bx)*.5,(ay+by)*.5,(az+bz)*.5,w,rgb,a,kind,0);
            signature=add(add(add(add(add(add(add(signature,-73),ax),ay),az),bx),by),bz);
            positions=add(add(add(add(add(add(add(positions,-73),ax),ay),az),bx),by),bz);
        }
        static void point(double x,double y,double z){
            need(Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Math.abs(x)<=2.50001
                    &&Math.abs(y)<=2.50001&&z>=-.30001&&z<=4.00001, "invalid segment endpoint "+x+","+y+","+z);
        }
        double centroidZ(){return meanZ/weight;}
    }
    static long frames,sprites;
    static void need(boolean b,String s){if(!b)throw new AssertionError(s);}
    static Probe draw(int bit,double phase,int budget){
        Probe p=new Probe();int actual=PowerField.draw(bit,phase,budget,p);
        need(actual==p.n&&actual>=0&&actual<=Math.clamp(budget,0,PowerField.MAX),"budget: "+bit+" @"+phase+" /"+budget);
        sprites+=actual;frames++;return p;
    }
    /** Named motifs must be visible over consecutive frames, not one hidden pixel/tick or just a color swap. */
    static void readable(int bit,int mat,double from,double to,int cap){
        int readable=0,total=0;
        for(double t=from;t<=to;t+=.5){
            Probe p=draw(bit,t,cap);total++;
            if(p.strongest[mat]>.008)readable++;
        }
        need(readable>=Math.ceil(total*.5),"no sustained legible material "+mat+" for "+bit+" in ticks "+from+".."+to
                +" at budget "+cap+" ("+readable+"/"+total+")");
    }
    public static void main(String[] args){
        need(PowerField.MATERIALS==12,"expected 12 authored atlas materials");
        for(int k=0;k<PowerField.MATERIALS;k++)
            need(PowerField.plane(k)==(k==PowerField.PORTAL||k==PowerField.RUNE||k==PowerField.FRACTURE),
                    "cast-space plane / billboard contract: "+k);
        int[] levels={0,1,2,3,4,5,8,12,16,20,23,24,25,32,48,64,95,96,97,255,Integer.MAX_VALUE};
        for(int bit:STONES){
            for(double outside:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1,0,32,33})
                need(draw(bit,outside,96).n==0,"lifetime");
            for(int b:levels)for(int quarter=1;quarter<128;quarter++){
                double t=quarter*.25;
                Probe a=draw(bit,t,b),copy=draw(bit,t,b);
                need(a.signature==copy.signature&&a.n==copy.n,"non-deterministic");
                if(b>0&&t>=8&&t<=20)need(a.visible>0,"no readable centre at low detail: "+bit+" @"+t+"/"+b);
                if(b>=96)need(a.signature==draw(bit,t,96).signature,"over-budget pattern changed");
            }
            for(int cap=1;cap<=96;cap++)draw(bit,15.5,cap);
            int release=bit==ALL?18:12;
            Probe before=draw(bit,.125,96),atHit=draw(bit,release,96),after=draw(bit,31.875,96);
            need(before.energy<atHit.energy*.1&&after.energy<atHit.energy*.1,"pops at first/last frame");
            Probe a=draw(bit,8,PowerField.LOW),b=draw(bit,21,PowerField.LOW);
            need(a.positions!=b.positions&&Integer.bitCount(a.kinds|b.kinds)>=2,"position/type static in low detail");
        }
        for(int bit:new int[]{0,-1,3,5,7,62,64,Integer.MAX_VALUE})need(draw(bit,16,96).n==0,"unrecognized gem");
        for(int b:new int[]{Integer.MIN_VALUE,-1,0})need(draw(POWER,16,b).n==0,"disabled budget");
        for(int b:new int[]{18,PowerField.LOW,PowerField.MAX}){
            // A scene should communicate an action: bolts travel to a hit and the face cracks;
            // space opens, matter becomes Aether, a spectral double separates, clockwork stalls,
            // a directed mental connection locks on; ash is aftermath, not the original gather.
            readable(POWER,PowerField.LIGHTNING,7,14,b); readable(POWER,PowerField.FRACTURE,12,20,b);
            readable(SPACE,PowerField.PORTAL,8,22,b); readable(REALITY,PowerField.AETHER,9,24,b);
            readable(SOUL,PowerField.SPECTER,8,20,b); readable(TIME,PowerField.RUNE,10,20,b);
            readable(MIND,PowerField.PSYCH,16,24,b); readable(ALL,PowerField.ASH,22,29,b);
            need(draw(MIND,15,b).visibleBeams>0,"Mind is a trail of independent dots, no directed line");
            HashSet<Long> layouts=new HashSet<>();
            for(int bit:STONES)need(layouts.add(draw(bit,18,b).positions),"color-only difference at impact");
            Probe p=draw(POWER,9,b),q=draw(POWER,22,b);
            need(q.centroidZ()>p.centroidZ()+1,"Power does not propagate away from hand");
            p=draw(SOUL,8,b);q=draw(SOUL,26,b);
            need(q.centroidZ()<p.centroidZ()-.9,"Soul flows away instead of returning");
            long held=draw(TIME,12,b).signature;
            for(double t=12;t<=16;t+=.25)need(draw(TIME,t,b).signature==held,"Time cannot stay still");
            for(double t:new double[]{3,6,9})
                need(draw(TIME,t,b).positions==draw(TIME,28-t,b).positions,
                        "Time does not retrace the same debris/rune geometry at "+t+" ticks/"+b);
            need(draw(TIME,21,b).centroidZ()<draw(TIME,16,b).centroidZ(),"Time does not reverse");
            // The server confirms a face and a travel time. Test against the rendered centre,
            // including the compressed gesture for two or three stones rather than a local nominal "12".
            for(int mask:new int[]{POWER,POWER|SPACE,POWER|SPACE|REALITY,ALL}){
                int stone=mask==ALL?ALL:POWER,parts=mask==ALL?1:Integer.bitCount(mask),hit=travelTicks(mask);
                Probe contact=draw(stone,hit*parts,b),before=draw(stone,(hit-.5)*parts,b);
                double depth=PowerField.contactDepth(stone);
                need(Math.abs(contact.headZ-depth)<1e-8&&Math.abs(contact.headX)+Math.abs(contact.headY)<1e-8,
                     "crest misses confirmed face: "+mask);
                need(before.headZ<depth-1e-3,"crest reaches it prematurely: "+mask);
            }
            p=draw(ALL,10,b);q=draw(ALL,18,b);Probe wave=draw(ALL,28,b);
            need(wave.highZ-wave.lowZ>(q.highZ-q.lowZ)+.8,"Snap wave remains a flat halo");
        }
        System.out.printf("PowerField: %d deterministic samples, %d bounded primitives; seven distinct fields; sustained material/beam, timed contact/freeze/retrace; low/normal/off controls.%n",frames,sprites);
    }
}
