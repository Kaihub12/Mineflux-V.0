package br.com.mineflux.core;
import static br.com.mineflux.core.NexusCandidate.*;
/** Forge hall with intact display anchors and clear service aisle. */
public final class ArcaneWorkshop {
    private static final String IRON="polished_blackstone_bricks", BRASS="yellow_terracotta";

    static void build(Sink s){NexusDistricts.workshop(s);}
    // Geometria histórica: usada somente pelo cálculo da migração.
    static void buildV29(Sink s){
        // Nave longitudinal com a entrada no eixo leste-oeste da ponte.
        box(s,-105,F+1,-16,-72,F+1,13,TILE);
        for(int x=-104;x<=-64;x++){
            for(int z=-4;z<=4;z++){
                String paving=Math.abs(z)==4 ? BRASS : Math.abs(z)==3 ? IRON : STONE;
                s.set(x,F+1,z,paving);
            }
        }
        box(s,-105,F+2,-16,-105,F+14,13,DARK);
        box(s,-105,F+2,-16,-72,F+16,-16,DARK);
        for(int x=-105;x<=-72;x++){
            boolean rib=(x+105)%8==0 || x==-72;
            for(int z=-16;z<=13;z++){
                int h=15+(15-Math.abs(z+1))/2;
                String roof=Math.abs(z+1)<=2 ? "orange_stained_glass" : TILE;
                s.set(x,F+h,z,rib ? IRON : roof);
                if(rib)s.set(x,F+h-1,z,GOLD);
                if(x==-72 && h>=15)box(s,x,F+14,z,x,F+h-1,z,DARK);
            }
            if(rib)box(s,x,F+2,13,x,F+15,13,IRON);
            else s.set(x,F+14,13,GOLD);
        }
        // Três bocas de fundição fechadas com vidro, sem fluidos ou fogo.
        for(int x : new int[]{-99,-88,-77}){
            for(int dx=-4;dx<=4;dx++){
                int top=13-Math.abs(dx);
                for(int h=2;h<=top;h++){
                    boolean rim=Math.abs(dx)==4 || h==top || h<=3;
                    s.set(x+dx,F+h,-15,h%4==0 ? "shroomlight" : "magma_block");
                    s.set(x+dx,F+h,-14,rim ? IRON : dx%3==0 ? BRASS : "orange_stained_glass");
                }
            }
            box(s,x-4,F+2,-13,x+4,F+3,-12,IRON);
            int top=x==-88 ? 37 : 32;
            for(int h=13;h<=top;h++){
                for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                    if(Math.max(Math.abs(dx),Math.abs(dz))!=2)continue;
                    s.set(x+dx,F+h,-13+dz,h==top || h%8==0 ? BRASS : DARK);
                }
            }
            box(s,x-1,F+15,-14,x+1,F+15,-12,"shroomlight");
        }
        // Pórtico escalonado. O losango identifica a entrada a partir do Nexus.
        for(int sign:new int[]{-1,1}){
            for(int z=6;z<=13;z++){
                int h=16-(z-6)/2;
                box(s,-73,F+2,z*sign,-71,F+h,z*sign,IRON);
                box(s,-70,F+3,z*sign,-70,F+h-1,z*sign,z%3==0 ? BRASS : "orange_stained_glass");
            }
            for(int z=5;z<=7;z++)box(s,-72,F+17-z,z*sign,-70,F+16,z*sign,DARK);
        }
        box(s,-73,F+13,-6,-70,F+16,6,IRON);
        for(int z=-5;z<=5;z++)for(int h=13;h<=21;h++){
            int d=Math.abs(z)+Math.abs(h-17);
            if(d<=4)s.set(-69,F+h,z,d==4 ? BRASS : d==0 ? LIGHT : d==2 ? "amethyst_block" : DARK);
        }
        // Eixos das engrenagens, prensa e ponte rolante acima do corredor sul.
        for(int x:new int[]{-88,-78})box(s,x-1,F+14,-17,x+1,F+18,-16,IRON);
        box(s,-84,F+14,5,-82,F+20,6,IRON);
        box(s,-84,F+2,6,-82,F+5,6,IRON);
        box(s,-84,F+6,4,-82,F+7,6,BRASS);
        box(s,-102,F+15,8,-74,F+16,9,BRASS);
        for(int x:new int[]{-102,-74})box(s,x,F+2,8,x,F+15,9,IRON);
        box(s,-93,F+8,8,-93,F+14,8,"chain");
        box(s,-94,F+6,7,-92,F+7,9,"raw_iron_block");
        for(var d:HubLayout.gearDisplays()){
            s.set(d.x()-1,F+3,d.z(),GOLD);
            s.set(d.x(),F+1,d.z(),LIGHT);
        }
        for(int x:new int[]{-96,-80}){
            box(s,x-1,F+2,2,x+1,F+2,3,GOLD);
            s.set(x,F+3,2,"smithing_table");
        }
    }
    static void clearOldRotors(Sink s){gear(s,-88,F+17,-17,6);gear(s,-78,F+15,-17,3);}
    private static void gear(Sink s,int x,int y,int z,int r){
        for(int a=-r-1;a<=r+1;a++)for(int b=-r-1;b<=r+1;b++){
            double d=Math.hypot(a,b),angle=Math.atan2(b,a);
            if(d>=r-1&&d<=r+(Math.cos(angle*8)>.1?1:0)||d<=1.5||d<r&& (Math.abs(a)<=.6||Math.abs(b)<=.6))
                s.set(x+a,y+b,z,GOLD);
        }
    }
    private ArcaneWorkshop(){}
}
