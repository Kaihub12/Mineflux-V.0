package br.com.mineflux.core;

import java.util.Map;
import static br.com.mineflux.core.NexusCandidate.*;

/** Monumental skyline over the existing six districts. All additions stay above
 * circulation and outside the central reactor's 42-block height envelope. */
public final class NexusSkyline {
    static final int[][] SATELLITES={{-34,54},{34,54},{-42,-37},{42,-37},{0,-91}};
    static final String GOLDEN="waxed_cut_copper",BLACK="polished_blackstone_bricks";
    static void legacyV19(Sink s){
        // Elevated, decorative crystal islands (not destinations or shortcuts).
        for(int i=0;i<SATELLITES.length;i++){
            int x=SATELLITES[i][0],z=SATELLITES[i][1],y=112+i%2*6;
            for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
                double r=Math.hypot(dx,dz);if(r>6)continue;
                int depth=(int)(3+9*(1-r/6));
                for(int h=0;h<depth;h++)
                    s.set(x+dx,y-h,z+dz,h==0?"polished_deepslate":(h+dx+dz)%7==0?"amethyst_block":"deepslate");
                if(r>4&&r<5.5)s.set(x+dx,y,z+dz,GOLDEN);
            }
            for(int h=1;h<=10;h++){
                int r=h<5?2:Math.max(0,(10-h)/2);
                for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(Math.abs(dx)+Math.abs(dz)<=r)
                    s.set(x+dx,y+h,z+dz,dx==0&&dz==0?"sea_lantern":i%2==0?"purple_stained_glass":"cyan_stained_glass");
            }
        }
        // Eight crowns above the original portal architecture; keep apertures intact.
        for(var mine:MineLayout.Mine.values()){
            int x=MineLayout.portalCenter(mine)[0],z=MineLayout.portalPlaneZ(mine),side=mine.ordinal()<4?-1:1;
            var t=MineTheme.of(mine);
            String trim=t.trim.substring(10),light=t.light.substring(10),glass=t.glass.substring(10),column=t.column.substring(10);
            for(int a:new int[]{-4,4}){
                for(int h=19;h<=26;h++){
                    s.set(x+a,F+h,z+side,column);
                    s.set(x+a,F+h,z+2*side,h%3==0?light:trim);
                }
                s.set(x+a,F+27,z+side,light);
            }
            for(int a=-4;a<=4;a++){
                int h=27+(4-Math.abs(a))/2;
                s.set(x+a,F+h,z+side,GOLDEN);
                s.set(x+a,F+h-1,z+side,trim);
            }
            for(int h=24;h<=30;h++){
                int r=3-Math.abs(h-27);
                for(int a=-r;a<=r;a++)s.set(x+a,F+h,z+side,a==0?light:glass);
            }
        }
        // Hanging ornamental ribs over the bridges, no posts in the lane.
        for(var e:NexusConnections.SEGMENTS){
            for(int t=(int)Math.ceil(e.start()+8);t<e.end()-8;t+=17){
                int cx=(int)Math.round(e.a().x()+e.ux()*t),cz=(int)Math.round(e.a().z()+e.uz()*t);
                if(Math.hypot(cx,cz)<32||NexusConnections.onIsland(cx,cz,0))continue;
                for(int w=-4;w<=4;w++){
                    int x=(int)Math.round(cx-e.uz()*w),z=(int)Math.round(cz+e.ux()*w);
                    if(!NexusConnections.deck(x,z))continue;
                    int h=8+(4-Math.abs(w))/2;
                    s.set(x,F+h,z,Math.abs(w)==4?BLACK:GOLDEN);
                    s.set(x,F+h-1,z,w%2==0?"sea_lantern":BLACK);
                    if(Math.abs(w)==4&&!NexusConnections.lane(x,z)){
                        for(int y=F+5;y<F+h-1;y++)s.set(x,y,z,BLACK);
                    }
                }
            }
        }
    }
    // Remove precisely the old generated decorations before rebuilding the base.
    static void clearV19(Sink s){legacyV19((x,y,z,b)->s.set(x,y,z,"air"));}
    static void build(Sink s){
        // Original gallery arches already have thematic frames. No floating crowns.
        // Bridge lights remain integrated into the deck and railing.
    }
    static void validate(Map<P,String> world){
        for(int i=0;i<SATELLITES.length;i++){
            var p=SATELLITES[i];int y=112+i%2*6;
            if(world.containsKey(new P(p[0],y+10,p[1])))throw new IllegalStateException("Ilha decorativa antiga");
        }
        for(var m:MineLayout.Mine.values()){
            int x=MineLayout.portalCenter(m)[0],z=MineLayout.portalPlaneZ(m)+(m.ordinal()<4?-1:1);
            if(world.containsKey(new P(x,F+30,z)))throw new IllegalStateException("Coroa suspensa");
        }
    }
    private NexusSkyline(){}
}
