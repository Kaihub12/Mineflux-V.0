package br.com.mineflux.client.guardian;

/** Art direction only; never determines the response window, target, damage or reward. */
public final class GuardianPose {
    private GuardianPose() {}
    public record Angles(float x,float y,float z) {}
    private static final Angles ZERO=new Angles(0,0,0);
    private static float smooth(float v){v=Math.clamp(v,0f,1f);return v*v*(3f-2f*v);}
    private static Angles a(float x,float y,float z){return new Angles(x,y,z);}
    /** Includes the player's actual feet for Time (not only integer sockets). */
    public static boolean validCue(int phase,double x,double z){
        return (phase==1||phase==2)&&Double.isFinite(x)&&Double.isFinite(z)
                &&Math.abs(x)<=5.0&&Math.abs(z)<=5.0;
    }
    public static float extent(int phase,float age,int duration,boolean motion){
        if(!motion)return switch(phase){case 1,2,4,5 -> 1f;default -> 0f;};
        float p=smooth(age/Math.max(1,duration));
        return switch(phase){case 1 -> p; case 2 -> 1f; case 3 -> 1f-p;case 4,5 -> p; default -> 0f;};
    }
    /** Each rig is authored with separate poses, not a common humanoid arm swing. */
    public static Angles angles(int gem,String part,int phase,int tell,int stage,float age,int duration,boolean motion){
        if(phase<0||phase>5)return ZERO;
        float q=extent(phase,age,duration,motion);
        if(q==0)return ZERO;
        float side=(stage&1)==0?1f:-1f;
        if(phase==4||phase==5){
            // A final acknowledgement is a still, subdued silhouette; no fake death/disintegration.
            if(part.equals("head")||part.equals("crown"))
                return a((phase==4?-.06f:.12f)*q,0,0);
            return ZERO;
        }
        boolean open=tell==2||tell==3||tell==5;
        return switch(gem){
            case 0 -> switch(part){ // Colossus: braced legs, shoulder and hammer wedges
                case "body" -> a(.11f*q,0,0);
                case "head" -> a(-.12f*q,0,0);
                case "left" -> a((open?-.135f:-.095f)*q*(side>0?1f:.55f),.025f*q,0);
                case "right" -> a((open?-.135f:-.095f)*q*(side<0?1f:.55f),-.025f*q,0);
                case "crest" -> a(-.16f*q,0,0);
                default -> ZERO;
            };
            case 1 -> switch(part){ // Gatekeeper: aperture rotates around the vertical pivots
                case "left" -> a(0,(open?.35f:.22f)*q,0);
                case "right" -> a(0,(open?-.35f:-.22f)*q,0);
                case "crown" -> a(0,side*.07f*q,0);
                case "heart" -> a(0,side*.45f*q,0);
                default -> ZERO;
            };
            case 2 -> switch(part){ // Two pressure plates opening to a central seam
                case "left" -> a(.04f*q,(open?-.42f:.24f)*q,0);
                case "right" -> a(.04f*q,(open?.42f:-.24f)*q,0);
                case "press" -> a((open?-.36f:.18f)*q,0,0);
                case "head" -> a(.08f*q,0,0);
                default -> ZERO;
            };
            case 3 -> switch(part){ // Forked frame: alternate both lantern arms through one hinge
                case "left" -> a((side>0?-.265f:.13f)*q,0,0);
                case "right" -> a((side<0?-.265f:.13f)*q,0,0);
                case "heart" -> a(-.08f*q,side*.28f*q,0);
                case "head" -> a(-.06f*q,side*.14f*q,0);
                default -> ZERO;
            };
            case 4 -> switch(part){ // Time: outbound, held pause, same trajectory back.
                case "pendulum" -> a(0,0,side*(open?.24f:.18f)*q);
                case "seal" -> a(0,side*.22f*q,0);
                default -> ZERO;
            };
            case 5 -> switch(part){ // Oracle: three vanes converge or diverge.
                case "visorLeft" -> a((open?-.26f:.17f)*q,(open?.22f:.12f)*q,0);
                case "visorRight" -> a((open?-.26f:.17f)*q,(open?-.22f:-.12f)*q,0);
                case "visor" -> a((stage%3==1?-.38f:.10f)*q,0,0);
                case "head" -> a(.06f*q,side*.10f*q,0);
                case "left","right" -> a(-.09f*q,0,0);
                default -> ZERO;
            };
            default -> ZERO;
        };
    }
}
