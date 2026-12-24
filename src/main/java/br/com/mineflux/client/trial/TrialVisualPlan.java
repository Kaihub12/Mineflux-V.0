package br.com.mineflux.client.trial;

import java.util.List;
import java.util.Set;
import static br.com.mineflux.client.trial.TrialMesh.*;

/** Deterministic Meridiano Partido presentation. Input is the server's private snapshot;
 * nothing here simulates actions, guesses progression or enables a target.
 * Block coordinates mirror the TrialPlan action manifest; centers are +0.5.
 */
public final class TrialVisualPlan {
    private TrialVisualPlan(){}
    static final int[][] PLATES={{7,31},{23,31},{7,37},{23,37}};
    private static final int[] DX={0,1,0,-1},DZ={-1,0,1,0};
    private static final Set<String> PHASES=Set.of("CARTOGRAPHY","TEAR","EXODUS","COMPLETE","FAILED","CANCELLED");
    private static final Set<String> ROUTES=Set.of("NONE","A","B");
    public record State(String phase,String route,String shelter,String style,boolean styleUsed,
                        List<Integer> plates,int poweredMask,int destinations,boolean dissipator,String availableShelter,
                        boolean valid,boolean leftPowered,boolean rightPowered,
                        int echoX,int echoZ,int checkpointX,int checkpointZ,int progress,int pressureTicks,
                        boolean returning){
        public State { plates=plates==null?List.of():List.copyOf(plates); }
    }
    static boolean valid(State s){
        if(s==null||s.phase==null||s.route==null||s.shelter==null||s.availableShelter==null
                ||!PHASES.contains(s.phase)||!ROUTES.contains(s.route)||!ROUTES.contains(s.shelter)
                ||!ROUTES.contains(s.availableShelter)||s.style==null||s.plates.size()!=4||s.progress<0||s.progress>2
                ||s.destinations<0||s.destinations>2||s.poweredMask<0||s.poweredMask>15)return false;
        for(int orientation:s.plates)if(orientation<0||orientation>3)return false;
        if(s.phase.equals("TEAR")&&s.route.equals("NONE"))return false;
        if(s.phase.equals("EXODUS"))return !s.shelter.equals("NONE")&&inside(s.echoX,s.echoZ)&&inside(s.checkpointX,s.checkpointZ)
                &&s.pressureTicks>=0&&s.pressureTicks<=240;
        return true;
    }
    private static boolean inside(int x,int z){return x>=0&&x<=31&&z>=0&&z<=63;}
    private static boolean at(String s,String value){return value.equals(s);}
    private static double c(int n){return n+.5;}
    static boolean showMask(State s){return s.styleUsed&&at(s.style,"FOCO");}
    static boolean showIndividual(State s){return s.styleUsed&&(at(s.style,"PERCEPCAO")||at(s.style,"PERCEPÇÃO"));}
    static boolean open(State s,int i,int d){return s.plates.get(i)!=d;}
    static boolean connected(State s,int a,int dir,int b){return open(s,a,dir)&&open(s,b,(dir+2)%4);}
    static List<Quad> build(State s,boolean detail){
        if(!valid(s)||s.returning||s.phase.equals("FAILED")||s.phase.equals("CANCELLED"))return List.of();
        TrialMesh m=new TrialMesh();
        switch(s.phase){
            case "CARTOGRAPHY" -> cartography(m,s,detail);
            case "TEAR" -> circuit(m,s,detail);
            case "EXODUS" -> exodus(m,s,detail);
            case "COMPLETE" -> arch(m,15,60,MINT,true,detail);
            default -> {}
        }
        return m.mesh();
    }
    /** Distinctive two paths: forked chevrons and nested squares, not merely different colors. */
    private static void cartography(TrialMesh m,State s,boolean detail){
        boolean a=at(s.route,"A"),b=at(s.route,"B");
        if(!a&&!b){
            routeTo(m,7,false,detail);routeTo(m,23,true,detail);
            if(at(s.style,"TRAVESSIA")&&!s.styleUsed){
                // The optional physical approach helps this specific style without marking it
                // completed. Dashes are distinct from the ordinary continuous path.
                alternate(m,7,10,13,detail);alternate(m,23,20,13,detail);
            }
        }else{
            int x=a?7:23;
            routeSigil(m,x,16,b,MINT,detail);
            // Follow the aisle past the monolith instead of drawing through it.
            m.line(c(x),c(17),c(x),c(23),Y,.105,MINT,false);
            m.line(c(x),c(23),c(15),c(23),Y,.105,MINT,false);
            arch(m,15,23,BONE,false,detail);
        }
    }
    private static void routeTo(TrialMesh m,int x,boolean b,boolean detail){
        // start north of the monolith; horizontal section only at z9, then into each outer aisle.
        m.line(c(15),c(9),c(x),c(9),Y,.105,b?AZURE:AMBER,false);
        if(b){
            // East route follows the longer, protected contour around the screen x22..24/z14.
            m.line(c(x),c(9),c(x),c(12),Y,.105,AZURE,false);
            m.line(c(x),c(12),c(25),c(12),Y,.105,AZURE,false);
            m.line(c(25),c(12),c(25),c(15),Y,.105,AZURE,false);
            m.line(c(25),c(15),c(x),c(15),Y,.105,AZURE,false);
        }else m.line(c(x),c(9),c(x),c(15),Y,.105,AMBER,false);
        routeSigil(m,x,16,b,b?AZURE:AMBER,detail);
    }
    private static void alternate(TrialMesh m,int pathX,int altX,int z,boolean detail){
        double x=c(altX),zz=c(z),start=c(pathX),d=Math.signum(x-start);
        for(int k=0;k<4;k++){
            double a=start+(x-start)*(k/4.0),b=a+d*.40;
            m.line(a,zz,b,zz,Y+.01,.052,BONE,false);
        }
        if(detail)m.diamond(x,zz,Y+.13,.20,BONE);else m.flatDiamond(x,zz,Y+.02,.20,BONE);
    }
    private static void routeSigil(TrialMesh m,int ix,int iz,boolean b,int color,boolean detail){
        double x=c(ix),z=c(iz);
        m.corners(x,z,.44,.21,Y,color);
        if(b){
            if(detail)m.diamond(x,z,Y+.11,.26,color); else m.flatDiamond(x,z,Y+.018,.26,color);
            if(detail)m.diamond(x,z,Y+.22,.16,BONE);
        }else{
            m.line(x-.26,z-.18,x,z+.08,Y+.015,.085,color,false);
            m.line(x+.26,z-.18,x,z+.08,Y+.015,.085,color,false);
            m.line(x-.26,z+.03,x,z+.29,Y+.015,.085,color,false);
            m.line(x+.26,z+.03,x,z+.29,Y+.015,.085,color,false);
        }
    }
    /** Broken-metal threshold: opening when not yet accepted; crossbar added only for complete. */
    private static void arch(TrialMesh m,int ix,int iz,int color,boolean complete,boolean detail){
        double x=c(ix),z=c(iz),y=Y;
        m.corners(x,z,.48,.24,y,color);
        // slender upright blades outside the middle, no phantom solid doorway or collision.
        for(int k:new int[]{-1,1}){
            double dx=x+k*.37;
            m.beam(new Point(dx,y+.14,z),new Point(dx,y+.83,z),.031,color);
            m.beam(new Point(dx,y+.83,z),new Point(x+k*.18,y+1.02,z),.025,color);
            if(detail)m.beam(new Point(dx,y+.13,z),new Point(dx,y+.43,z),.047,COPPER);
        }
        if(complete)m.beam(new Point(x-.18,y+1.02,z),new Point(x+.18,y+1.02,z),.026,MINT);
    }
    private static int color(State s,int i,boolean energized){
        return showMask(s)&&energized&&(s.poweredMask&(1<<i))!=0?AZURE:COPPER;
    }
    private static void circuit(TrialMesh m,State s,boolean detail){
        for(int i=0;i<4;i++){
            double x=c(PLATES[i][0]),z=c(PLATES[i][1]);
            int tint=color(s,i,true);
            m.ring(x,z,.40,8,Y,tint,.065);
            // Three visible open sockets, one barred. Rotation is actual orientation, not animation.
            for(int d=0;d<4;d++){
                double vx=DX[d],vz=DZ[d],px=-vz,pz=vx;
                if(open(s,i,d)){
                    m.line(x+vx*.10,z+vz*.10,x+vx*.70,z+vz*.70,Y+.015,.10,tint,detail);
                    if(detail)m.line(x+vx*.55+px*.14,z+vz*.55+pz*.14,
                            x+vx*.55-px*.14,z+vz*.55-pz*.14,Y+.025,.035,BONE,false);
                }else{
                    m.line(x+vx*.42-px*.16,z+vz*.42-pz*.16,
                            x+vx*.42+px*.16,z+vz*.42+pz*.16,Y+.02,.11,ASH,false);
                }
            }
            // small central raised armature, no model entity, no pointer occlusion.
            // Central shape remains informative without color or detailed geometry.
            boolean energized=showMask(s)&&(s.poweredMask&(1<<i))!=0;
            if(detail)m.diamond(x,z,Y+.13,.17,tint); else m.flatDiamond(x,z,Y+.019,.17,tint);
            if(energized)m.ring(x,z,.29,4,Y+.033,AZURE,.06);
        }
        wire(m,s,0,1,1);wire(m,s,0,2,2);wire(m,s,1,2,3);wire(m,s,2,1,3);
        // The actual chosen north input. Never illuminate the inactive source.
        int source=at(s.route,"A")?0:1;
        external(m,s,source,0,2.2,open(s,source,0)?AZURE:ASH,true,detail);
        external(m,s,2,2,1.75,outputTint(s,true),s.valid||(showIndividual(s)&&s.leftPowered),detail);
        external(m,s,3,2,1.75,outputTint(s,false),s.valid||(showIndividual(s)&&s.rightPowered),detail);
        // Exterior branches reflect port direction only. Do not leak which live dissipator or
        // output when the player did not unlock the corresponding interpretive specialization.
        external(m,s,0,3,1.3,COPPER,false,detail);
        external(m,s,1,1,1.3,COPPER,false,detail);
        external(m,s,2,3,1.3,at(s.availableShelter,"A")?BONE:COPPER,at(s.availableShelter,"A"),detail);
        external(m,s,3,1,1.3,at(s.availableShelter,"B")?BONE:COPPER,at(s.availableShelter,"B"),detail);
        statusGlyph(m,s,detail);
    }
    private static int outputTint(State s,boolean left){
        if(s.valid)return MINT;
        if(!showIndividual(s))return COPPER;
        return (left?s.leftPowered:s.rightPowered)?MINT:ASH;
    }
    private static void wire(TrialMesh m,State s,int i,int dir,int j){
        if(!connected(s,i,dir,j))return;
        double ax=c(PLATES[i][0]),az=c(PLATES[i][1]),bx=c(PLATES[j][0]),bz=c(PLATES[j][1]);
        boolean showPowered=showMask(s)&&((s.poweredMask&(1<<i))!=0)&&((s.poweredMask&(1<<j))!=0);
        m.line(ax+DX[dir]*.70,az+DZ[dir]*.70,bx-DX[dir]*.70,bz-DZ[dir]*.70,Y,showPowered?.16:.105,
                showPowered?AZURE:COPPER,false);
    }
    private static void external(TrialMesh m,State s,int i,int d,double distance,int color,boolean accent,boolean detail){
        if(!open(s,i,d))return;
        double x=c(PLATES[i][0]),z=c(PLATES[i][1]),vx=DX[d],vz=DZ[d];
        m.line(x+vx*.70,z+vz*.70,x+vx*distance,z+vz*distance,Y,.07,color,false);
        // End of a physical port; bright endpoint only when authorized by the supplied state.
        m.corners(x+vx*distance,z+vz*distance,.19,.10,Y+.006,color);
        if(accent){
            if(detail)m.diamond(x+vx*distance,z+vz*distance,Y+.115,.15,color);
            else m.flatDiamond(x+vx*distance,z+vz*distance,Y+.02,.15,color);
        }
    }
    private static void statusGlyph(TrialMesh m,State s,boolean detail){
        double x=c(15),z=c(41);
        arch(m,15,41,s.valid?MINT:BONE,s.valid,detail);
        // Aggregate output count: two slots down the central aisle, not identifying individual outputs.
        for(int n=0;n<2;n++){
            double px=x+(n==0?-.20:.20);
            m.corners(px,z-.72,.13,.10,Y,n<s.destinations?MINT:ASH);
            if(n<s.destinations)m.line(px-.10,z-.72,px+.10,z-.72,Y+.013,.09,MINT,false);
        }
        // Dissipator glyph is a visibly broken X when leak is confirmed, not simply a red dot.
        if(s.dissipator){
            m.line(x-.22,z+.70,x+.22,z+1.10,Y,.075,DANGER,false);
            m.line(x+.22,z+.70,x-.22,z+1.10,Y,.075,DANGER,false);
        }
    }
    private static void exodus(TrialMesh m,State s,boolean detail){
        int x=at(s.shelter,"A")?7:23;
        shelter(m,x,49,s.progress>=1,detail);
        shelter(m,x,55,s.progress>=2,detail);
        // Echo is an open, distinctly inhuman prism, exactly at the verified block center.
        echo(m,s.echoX,s.echoZ,detail);
        int targetZ=s.progress==0?49:s.progress==1?55:60;
        int targetX=s.progress==2?15:x;
        if(s.pressureTicks<=60){
            // Global pressure: both shelters on the verified route protect, the exit does not.
            // Hide the exit marker during the warning so it never leads a player out too late.
            clock(m,c(x),c(49),s.pressureTicks);
            clock(m,c(x),c(55),s.pressureTicks);
        }else if(s.progress==2)arch(m,15,60,MINT,false,detail);
        else{
            // The next shelter only: immutable shape says 'wait with echo', no counterfeit forcefield.
            m.ring(c(targetX),c(targetZ),.54,8,Y+.023,BONE,.045);
        }
    }
    private static void shelter(TrialMesh m,int ix,int iz,boolean secured,boolean detail){
        double x=c(ix),z=c(iz);
        // Marks the center; corners do not misrepresent a safe radius or hitbox.
        m.corners(x,z,.48,.31,Y,secured?MINT:BONE);
        m.ring(x,z,.27,4,Y+.009,secured?MINT:COPPER,.09);
        if(secured){m.line(x-.13,z,x-.02,z+.12,Y+.02,.07,MINT,false);
            m.line(x-.02,z+.12,x+.19,z-.14,Y+.02,.07,MINT,false);}
        if(detail){
            for(int k:new int[]{-1,1}){
                double xx=x+k*.36;
                m.beam(new Point(xx,Y+.09,z),new Point(xx,Y+.36,z),.023,COPPER);
                m.beam(new Point(xx,Y+.36,z),new Point(x+k*.21,Y+.44,z),.022,BONE);
            }
        }
    }
    private static void echo(TrialMesh m,int ix,int iz,boolean detail){
        double x=c(ix),z=c(iz),y=Y;
        if(detail)m.diamond(x,z,y+.10,.30,AZURE); else m.flatDiamond(x,z,y+.012,.30,AZURE);
        Point peak=new Point(x,y+1.08,z),bottom=new Point(x,y+.17,z);
        Point[] middle={new Point(x-.27,y+.64,z),new Point(x,y+.64,z+.27),
                new Point(x+.27,y+.64,z),new Point(x,y+.64,z-.27)};
        for(int i=0;i<4;i++){
            m.beam(middle[i],peak,.024,AZURE);
            m.beam(middle[i],bottom,.020,AZURE);
            if(detail)m.beam(middle[i],middle[(i+1)%4],.017,BONE);
        }
    }
    private static void clock(TrialMesh m,double x,double z,int ticks){
        // Segments turn off only at authoritative tick thresholds. Cardinal bars and octagon
        // remain visible when reduced motion is selected; no color-only countdown.
        int left=Math.max(0,Math.min(8,(ticks+7)/8));
        for(int i=0;i<8;i++){
            double a=Math.PI*2*i/8+Math.PI*.035,b=Math.PI*2*(i+1)/8-Math.PI*.035;
            double r=.83;
            if(i<left)m.line(x+r*Math.cos(a),z+r*Math.sin(a),x+r*Math.cos(b),z+r*Math.sin(b),Y+.012,.085,DANGER,false);
            else {double mid=(a+b)*.5;m.line(x+(r-.045)*Math.cos(mid),z+(r-.045)*Math.sin(mid),
                    x+(r+.055)*Math.cos(mid),z+(r+.055)*Math.sin(mid),Y+.012,.04,ASH,false);}
        }
    }
}
