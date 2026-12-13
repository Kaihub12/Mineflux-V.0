package br.com.mineflux.core;
import static br.com.mineflux.core.NexusCandidate.*;
/** Open apertures: the world contains only the architectural frame, not a glass wall.
 * The independent smooth field is rendered by the server-mounted item display. */
public final class DimensionalGallery {
    static final String[] FRAME={"polished_andesite","purpur_block","polished_blackstone_bricks","packed_ice","polished_blackstone","crying_obsidian","purpur_pillar","oxidized_cut_copper"};
    static final String[] TRIM={"cut_copper","amethyst_block","magma_block","blue_ice","lime_concrete","prismarine","gold_block","amethyst_block"};
    static final String[] LAMP={"sea_lantern","amethyst_block","shroomlight","sea_lantern","ochre_froglight","sea_lantern","pearlescent_froglight","sea_lantern"};
    static void build(Sink s){
        for(int i=0;i<8;i++){
            var m=MineLayout.Mine.byId(i);int x=MineLayout.portalCenter(m)[0],z=MineLayout.portalPlaneZ(m),side=i<4?-1:1;
            // 11-wide arch, four courses of depth; no blocks in the walkable threshold.
            for(int a=-5;a<=5;a++)for(int y=1;y<=15;y++){
                double r=Math.hypot(a/5.0,(y-7.0)/7.0);
                if(r>1.13||r<.79)continue;
                for(int depth=0;depth<=2;depth++)s.set(x+a,F+y,z+side*depth,depth==0?TRIM[i]:FRAME[i]);
            }
            for(int a:new int[]{-5,5}){
                box(s,x+a,F+1,z,x+a,F+7,z+side*2,FRAME[i]);
                s.set(x+a,F+4,z,TRIM[i]);s.set(x+a,F+8,z,LAMP[i]);
            }
            for(int a=-3;a<=3;a++)s.set(x+a,F,z-side*2,TRIM[i]);
            s.set(x,F+15,z,LAMP[i]);s.set(x,F+16,z,TRIM[i]);
            switch(i){
                case 0 -> {for(int a=-3;a<=3;a++)if(a!=0)s.set(x+a,F+16,z,TRIM[i]);}
                case 1 -> {for(int a:new int[]{-4,4})box(s,x+a,F+11,z+side,x+a,F+15,z+side,PURPLE);}
                case 2 -> {for(int a:new int[]{-4,4}){line(s,x+a,F+11,z,x+a+Integer.signum(a),F+17,z,FRAME[i],0);s.set(x+a+Integer.signum(a),F+18,z,TRIM[i]);}}
                case 3 -> {for(int a=-4;a<=4;a+=2)box(s,x+a,F+12,z+side,x+a,F+15+(4-Math.abs(a))/2,z+side,TRIM[i]);}
                case 4 -> {for(int a:new int[]{-4,4})box(s,x+a,F+11,z+side,x+a,F+15,z+side,"lime_stained_glass");}
                case 5 -> {for(int a:new int[]{-4,4})line(s,x+a,F+11,z,x+a+Integer.signum(a),F+17,z+side,FRAME[i],0);}
                case 6 -> {for(int a=-4;a<=4;a++)for(int y=-3;y<=3;y++)if(Math.abs(Math.hypot(a,y)-3.5)<.65)s.set(x+a,F+18+y,z,TRIM[i]);}
                case 7 -> {for(int y=16;y<=21;y++)for(int a=-2;a<=2;a++)if(Math.abs(a)+Math.abs(y-18)<=3)s.set(x+a,F+y,z,(a==0)?LIGHT:PURPLE);}
            }
            // Layered buttresses and luminous lintel attached to the existing frame.
            for(int a:new int[]{-5,5}){
                int px=x+a;
                for(int y=2;y<=10;y++){
                    s.set(px,F+y,z+side*3,y%4==0?LAMP[i]:FRAME[i]);
                    if(y==2||y==6||y==10)s.set(px,F+y,z+side*4,TRIM[i]);
                }
            }
            for(int a=-3;a<=3;a++)s.set(x+a,F+14,z+side,Math.abs(a)==2?LAMP[i]:FRAME[i]);
            // Unobstructed opening and all five trigger positions.
            box(s,x-2,F+1,z,x+2,F+5,z,"air");
            for(int a=-2;a<=2;a++)box(s,x+a,F+1,z-side*2,x+a,F+3,z-side*2,"air");
        }
        for(int x=66;x<=110;x++)for(int z=-2;z<=2;z++)if(NexusConnections.onIsland(x,z,2))s.set(x,F,z,z==0?(x%4==0?LIGHT:GOLD):TILE);
    }
    private DimensionalGallery(){}
}
