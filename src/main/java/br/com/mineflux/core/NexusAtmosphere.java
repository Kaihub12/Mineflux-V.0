package br.com.mineflux.core;
import java.util.*;
import static br.com.mineflux.core.NexusCandidate.*;
/** Cascatas canalizadas abaixo do piso, sem água sobre rotas ou risco de inundar a praça. */
public final class NexusAtmosphere {
    public static final int[][] WATERFALLS={{0,-32},{NexusPlan.MARKET_X,71},{-117,0},{119,0},{-61,NexusPlan.ARCHIVE_Z+17},{61,-107}};
    static void build(Sink s){
        for(var a:WATERFALLS){
            int x=a[0],z=a[1];
            for(int y=F-31;y<=F-3;y++){
                s.set(x,y,z,y==F-31||y==F-3?"blue_stained_glass":"water[level=0]");
                for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})s.set(x+d[0],y,z+d[1],"light_blue_stained_glass");
            }
            for(int d=-2;d<=2;d++){s.set(x+d,F-3,z,DARK);s.set(x,F-3,z+d,DARK);}
            int ix=x,iz=z;
            if(x>100)ix-=5;else if(x< -100)ix+=5;else if(z>=71)iz-=5;else if(x==-61&&z==NexusPlan.ARCHIVE_Z+17)iz-=5;else if(z< -100||z==-32)iz+=5;
            line(s,x,F-3,z,ix,F-3,iz,GOLD,0);
            // Jagged rock brackets and vines outside the sealed water column.
            for(int y=F-28;y<=F-5;y+=5){
                int dx=ix==x?1:Integer.signum(ix-x),dz=iz==z?0:Integer.signum(iz-z);
                s.set(x+2*dx,y,z+2*dz,"mossy_cobblestone");
                s.set(x+2*dx,y-1,z+2*dz,"moss_block");
                s.set(x+3*dx,y-1,z+3*dz,"hanging_roots");
            }
        }
        // Embedded lights along bridges and district promenades, never replace walking air.
        for(var seg:NexusConnections.SEGMENTS){
            for(int t=(int)Math.ceil(seg.start());t<=seg.end();t+=7){
                int x=(int)Math.round(seg.a().x()+seg.ux()*t),z=(int)Math.round(seg.a().z()+seg.uz()*t);
                if(NexusConnections.deck(x,z)&&!NexusConnections.onIsland(x,z,2))s.set(x,F,z,LIGHT);
            }
        }
        // Four small ornamental planters outside the evolution altar approaches.
        for(int[] a:new int[][]{{59,-96},{80,-84},{42,-78},{55,-57}}){
            if(!NexusConnections.onIsland(a[0],a[1],3)||NexusConnections.lane(a[0],a[1]))continue;
            disc(s,a[0],F,a[1],1,"moss_block");
            s.set(a[0],F+1,a[1],"flowering_azalea");
            s.set(a[0],F+2,a[1],"flowering_azalea_leaves[persistent=true]");
        }
    }
    static void validate(Map<P,String> w){
        for(var a:WATERFALLS)for(int y=F-30;y<=F-4;y++){
            if(!"water[level=0]".equals(w.get(new P(a[0],y,a[1]))))throw new IllegalStateException("Cascata ausente");
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})
                if(!w.containsKey(new P(a[0]+d[0],y,a[1]+d[1])))throw new IllegalStateException("Cascata sem contenção");
        }
    }
    private NexusAtmosphere(){}
}
