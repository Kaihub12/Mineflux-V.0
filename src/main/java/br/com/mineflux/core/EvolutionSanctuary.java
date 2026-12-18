package br.com.mineflux.core;
import java.util.*;
import static br.com.mineflux.core.NexusCandidate.*;

/** Cinco altares representam os cinco caminhos existentes; nenhum saldo paralelo. */
public final class EvolutionSanctuary {
    public static final int X=61,Z=-77;
    public record Altar(ProgressionCatalog.Path path,int x,int z,String color,String material,int approachX,int approachZ){}
    public static final List<Altar> ALTARS=List.of(
        new Altar(ProgressionCatalog.Path.SPEED,77,-77,"cyan_stained_glass","prismarine",74,-77),
        new Altar(ProgressionCatalog.Path.FORTUNE,66,-92,"lime_stained_glass","emerald_block",65,-89),
        new Altar(ProgressionCatalog.Path.DESTRUCTION,48,-86,"red_stained_glass","redstone_block",51,-84),
        new Altar(ProgressionCatalog.Path.ECONOMY,48,-68,"yellow_stained_glass","gold_block",51,-70),
        new Altar(ProgressionCatalog.Path.TECHNOLOGY,68,-63,"purple_stained_glass","amethyst_block",66,-66)
    );
    public static Altar at(int x,int y,int z){
        if(y<F+1||y>F+3)return null;
        for(var a:ALTARS)if(x==a.x&&z==a.z)return a;return null;
    }
    static void build(Sink s){NexusDistricts.garden(s);}
    // Geometria histórica: usada somente pelo cálculo da migração.
    static void buildV29(Sink s){
        // Open concentric plaza and inlaid radial routes at the existing walking elevation.
        disc(s,X,F,Z,21,TILE);ring(s,X,F,Z,19,GOLD);ring(s,X,F,Z,13,LIGHT);
        for(var a:ALTARS){
            line(s,X,F,Z,a.x,F,a.z,a.color,0);
            disc(s,a.x,F,a.z,2,a.material);
            s.set(a.x,F+1,a.z,"polished_blackstone_bricks");
            s.set(a.x,F+2,a.z,a.material);
            s.set(a.x,F+3,a.z,a.color);
            s.set(a.approachX,F,a.approachZ,LIGHT);
        }
        disc(s,X,F+1,Z,6,DARK);ring(s,X,F+1,Z,6,GOLD);
        for(int y=2;y<=23;y++){
            double r=Math.max(1.2,4.2-y*.15);int shift=(int)Math.round(Math.sin(y*.2));
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++)if(Math.hypot(dx-shift,dz)<=r)
                s.set(X+dx,F+y,Z+dz,(Math.floorMod(dx+dz+y,5)==0)?LIGHT:"amethyst_block");
        }
        for(int i=0;i<10;i++){
            double t=i*Math.PI/5;int x=X+(int)Math.round(12*Math.cos(t)),z=Z+(int)Math.round(12*Math.sin(t)),y=F+21+i%3*4;
            line(s,X,F+13+i%3*2,Z,x,y,z,"purpur_pillar",1);
            for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++)for(int dy=-4;dy<=4;dy++){
                double d=dx*dx+dz*dz+dy*dy*2.5;
                if(d>36||hash(x+dx,y+dy,z+dz)<17)continue;
                s.set(x+dx,y+dy,z+dz,hash(dx,dy,dz)<12?LIGHT:hash(dx,dy,dz)<52?"purple_stained_glass":hash(dx,dy,dz)<77?"amethyst_block":"magenta_stained_glass");
            }
        }
        // Low roots confined to pedestal, ornamental crowns high above walkways.
        for(int i=0;i<8;i++){double a=i*Math.PI/4;line(s,X,F+3,Z,X+(int)Math.round(5*Math.cos(a)),F+1,Z+(int)Math.round(5*Math.sin(a)),PURPLE,0);}
        // Pavilion behind the tree, clear center and entrances.
        for(int i=0;i<8;i++){
            double a=i*Math.PI/4+Math.PI/8;int x=X+(int)Math.round(20*Math.cos(a)),z=Z+(int)Math.round(20*Math.sin(a));
            if(NexusConnections.lane(x,z))continue;
            if(Math.hypot(x-61,z+63)<7||ALTARS.stream().anyMatch(v->Math.hypot(x-v.x,z-v.z)<5))continue;
            box(s,x,F+1,z,x,F+7,z,DARK);s.set(x,F+7,z,GOLD);s.set(x,F+8,z,LIGHT);
        }
        // Inlaid botanical beds, outside altar approaches and bridge lanes.
        for(int dx=-18;dx<=18;dx++)for(int dz=-18;dz<=18;dz++){
            double r=Math.hypot(dx,dz);int x=X+dx,z=Z+dz;
            if(r<17||r>19||NexusConnections.lane(x,z)||Math.abs(x-X)<4||Math.abs(z-Z)<4)continue;
            if(ALTARS.stream().anyMatch(a->Math.hypot(x-a.x,z-a.z)<5||Math.hypot(x-a.approachX,z-a.approachZ)<4))continue;
            if(Math.hypot(x-61,z+63)<7)continue;
            if(Math.floorMod(x+z,3)==0)s.set(x,F,z,"moss_block");
            else if(Math.floorMod(x-z,5)==0)s.set(x,F,z,"sea_lantern");
        }
        for(int y=F+1;y<=F+2;y++)s.set(61,y,-63,"air");
    }
    static List<P> goals(){return ALTARS.stream().map(a->new P(a.approachX,F+1,a.approachZ)).toList();}
    private EvolutionSanctuary(){}
}
