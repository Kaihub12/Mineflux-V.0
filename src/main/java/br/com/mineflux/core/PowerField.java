package br.com.mineflux.core;

/** Deterministic cosmetic VFX in world-block units, cast-relative (x lateral, y up, z forward).
 * No world state, damage, collision, rewards or entities. All positions must be finite.
 * A sprite is a soft volumetric-looking camera-facing particle; kind controls the texture profile.
 * The integrator applies world depth and capped emission, and may omit all fields in reduced-motion mode.
 */
public final class PowerField {
    public static final int MAX=96, LOW=24;
    public static final int GLOW=0, SPARK=1, MIST=2, SHARD=3;
    // R5: authored material silhouettes, never recolours of a generic particle.
    public static final int LIGHTNING=4, PORTAL=5, AETHER=6, RUNE=7, SPECTER=8, PSYCH=9, FRACTURE=10, ASH=11, MATERIALS=12;
    // Portal, rune and fracture are fixed to the plane perpendicular to cast-forward; others billboard.
    public static boolean plane(int kind){return kind==PORTAL||kind==RUNE||kind==FRACTURE;}
    @FunctionalInterface
    public interface Sink {
        void sprite(double x,double y,double z,double radius,int rgb,double alpha,int kind,double angle);
        /** One textured segment primitive, counted as one toward the draw budget. */
        default void beam(double ax,double ay,double az,double bx,double by,double bz,double halfWidth,int rgb,double alpha,int kind){
            sprite((ax+bx)*.5,(ay+by)*.5,(az+bz)*.5,halfWidth,rgb,alpha,kind,0);
        }
    }
    public static double clamp(double t){return Math.max(0,Math.min(1,t));}
    public static double smooth(double t){t=clamp(t);return t*t*(3-2*t);}
    public static double rand(int i,int salt){
        int n=i*0x9e3779b9+salt*0x85ebca6b;n^=n>>>16;n*=0x7feb352d;n^=n>>>15;n*=0x846ca68b;n^=n>>>16;
        return (n&0xffffffffL)/4294967296.0;
    }
    /** phase = local per-stone 0..32 tick, release at 12 or 18 for snap. */
    public static int draw(int bit,double phase,int budget,Sink sink){
        if(!Double.isFinite(phase)||phase<=0||phase>=32||budget<=0)return 0;
        int cap=Math.min(MAX,budget);
        return switch(bit){
            case Infinity.POWER,Infinity.SPACE,Infinity.REALITY -> PowerFieldA.draw(bit,phase,cap,sink);
            case Infinity.SOUL,Infinity.TIME,Infinity.MIND -> PowerFieldB.draw(bit,phase,cap,sink);
            case Infinity.ALL -> PowerFieldA.snap(phase,cap,sink);
            default -> 0;
        };
    }
    /** Depth of the primary luminous crest at the server-confirmed impact marker. */
    public static double contactDepth(int bit){return bit==Infinity.ALL?PowerFieldA.SNAP_CONTACT_Z:PowerFieldA.POWER_CONTACT_Z;}
    private PowerField(){}
}
