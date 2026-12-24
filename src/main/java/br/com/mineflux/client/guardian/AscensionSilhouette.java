package br.com.mineflux.client.guardian;

/** Client-only articulation of the guardian's replicated 0.55 pose. Uses original pivots,
 * UVs, mesh and collision. No client action, timing, VFX, world lookup or route inference. */
public final class AscensionSilhouette {
    private AscensionSilhouette(){}
    public enum State { LEGACY, STOWED, BRACED, READ, WITHDRAWN, ACKNOWLEDGED }
    /** Neither stage number nor gem alone identifies a new encounter. PoseAscension on the
     * server emits BOTH sentinels and zero beat; legacy rewind can use free coordinates
     * but only on the Time rig, at beat 2 or 3. Never infer private state from player HP. */
    public static State state(double cx,double cz,int beat,int rig,int phase,int stage,int tell){
        if(cx!=6.0||cz!=6.0||beat!=0||rig<0||rig>5||rig==4||stage<1||stage>4
                ||(tell!=1&&tell!=2))return State.LEGACY;
        return switch(phase){
            case 0->stage==1&&rig==5&&tell==1?State.STOWED:State.LEGACY;
            case 1->stage<=3&&tell==1?State.BRACED:State.LEGACY;
            case 2->stage<=3?(tell==2?State.READ:State.BRACED):State.LEGACY;
            case 3->stage==4?State.WITHDRAWN:State.LEGACY;
            case 4->stage==4?State.ACKNOWLEDGED:State.LEGACY;
            case 5->State.STOWED;
            default->State.LEGACY;
        };
    }
    public static boolean moving(boolean allowMotion,boolean minimalParticles,double squaredDistance){
        return allowMotion&&!minimalParticles&&Double.isFinite(squaredDistance)
                &&squaredDistance>=0&&squaredDistance<=14*14;
    }
    /** Emphasize an already reported brace. Never change to READ based on time; the
     * floor/real flank opens only after the server confirms tell=2. Low/far: static key. */
    public static float settle(State s,int phase,float age,boolean motion){
        if(!motion||s!=State.BRACED||phase!=1||!Float.isFinite(age))return 1f;
        float t=Math.clamp(age/8f,0f,1f);
        return .82f+.18f*t*t*(3-2*t);
    }
    private static final GuardianPose.Angles ZERO=new GuardianPose.Angles(0,0,0);
    private static GuardianPose.Angles pose(float x,float y,float z,float scale){
        return new GuardianPose.Angles(x*scale,y*scale,z*scale);
    }
    public static GuardianPose.Angles angles(State state,int rig,String part,float scale){
        // Neutral end of a failed attempt, stationary soles. No arbitrary odd/even side.
        if(state==State.LEGACY||state==State.STOWED||!Float.isFinite(scale)||scale<=0)return ZERO;
        float k=Math.min(1f,scale);
        if(state==State.WITHDRAWN||state==State.ACKNOWLEDGED){
            // Escape: hands release, opposed to the brace; still no promise of a win.
            // COMPLETE: separate inclination only after the server awards completion.
            boolean won=state==State.ACKNOWLEDGED;
            if(part.equals("head")||part.equals("crown"))return pose(won?.18f:-.08f,0,0,k);
            if(part.equals("right"))return pose(0,-.16f,0,k);
            if(part.equals("left"))return pose(0,.16f,0,k);
            return ZERO;
        }
        boolean read=state==State.READ;
        return switch(rig){
            case 0->switch(part){ // Bulwark: twin hammers set ahead of chest, then splay to reveal breastplate.
                case "left"->pose(read?.055f:-.395f,read?.19f:-.10f,read?-.155f:.125f,k);
                case "right"->pose(read?.055f:-.395f,read?-.19f:.10f,read?.155f:-.125f,k);
                case "body"->pose(read?-.035f:.105f,0,0,k);
                case "crest"->pose(read?.16f:-.19f,0,0,k);
                default->ZERO;
            };
            case 1->switch(part){ // Lock: two solid shutters close on the heart, then unlock on vertical hinges.
                case "left"->pose(0,read?-.47f:.34f,read?.11f:-.095f,k);
                case "right"->pose(0,read?.47f:-.34f,read?-.11f:.095f,k);
                case "heart"->pose(0,read?.12f:.65f,0,k);
                case "crown"->pose(read?.085f:-.06f,0,0,k);
                default->ZERO;
            };
            case 2->switch(part){ // Mirror: counter-rotated plates shear in depth; central press drops on a true read.
                case "left"->pose(read?-.30f:.31f,read?-.46f:.38f,read?-.18f:.08f,k);
                case "right"->pose(read?.25f:-.31f,read?.46f:-.38f,read?.18f:-.08f,k);
                case "press"->pose(read?-.34f:.23f,0,0,k);
                default->ZERO;
            };
            case 3->switch(part){ // Hunt: raised forward lantern scouts; the second lantern is pulled behind.
                case "left"->pose(read?.085f:-.53f,read?-.20f:.18f,read?-.20f:.17f,k);
                case "right"->pose(read?.085f:.33f,read?.20f:-.14f,read?.20f:-.08f,k);
                case "head"->pose(read?.06f:-.12f,read?-.10f:.24f,0,k);
                case "heart"->pose(0,read?.24f:-.24f,0,k);
                default->ZERO;
            };
            case 5->switch(part){ // Track: static three-vane sight narrows. NOT a local camera/player tracker.
                case "visorLeft"->pose(read?-.20f:.14f,read?-.16f:.15f,read?.25f:-.21f,k);
                case "visorRight"->pose(read?-.20f:.14f,read?.16f:-.15f,read?-.25f:.21f,k);
                case "visor"->pose(read?-.43f:.24f,0,0,k);
                case "head"->pose(read?.12f:-.12f,0,0,k);
                default->ZERO;
            };
            default->ZERO;
        };
    }
}
