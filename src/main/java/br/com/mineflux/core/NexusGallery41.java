package br.com.mineflux.core;

import java.util.List;

/** Layout 41. Only a virgin HUB may receive the structural gallery. Not a v40 migration.
 * Preserves progression IDs, portals, NPCs, rewards and the legacy fast route.
 */
public final class NexusGallery41 {
    public record Sign(int x,int y,int z, String translation){}
    private static final String WOOD="stripped_dark_oak_wood[axis=x]", POST="stripped_dark_oak_wood[axis=y]",
            TIE="stripped_dark_oak_wood[axis=z]",FRAME="mineflux:flux_reinforced_frame",
        GARDEN="mineflux:flux_garden_stone",STONE="tuff_bricks",BRASS="mineflux:flux_market_trim",
        DARK="polished_deepslate",GLOW="ochre_froglight",AIR="air";
    public static List<Sign> labels(){
        return java.util.stream.IntStream.range(0,8).mapToObj(i -> new Sign(33+2*i,66,sampleWall(i)+1,
                "mine.mineflux."+MineLayout.Mine.values()[i].name().toLowerCase(java.util.Locale.ROOT))).toList();
    }
    private static int sampleWall(int slot){return slot>=4&&slot<=6?-16:-11;}
    private static void put(HubLayout.Sink s,int x,int y,int z,String b){
        s.set(x,y,z,b.indexOf(':')<0?"minecraft:"+b:b);
    }
    private static void post(HubLayout.Sink s,int x,int z){
        put(s,x,65,z,DARK);put(s,x,66,z,STONE);put(s,x,67,z,BRASS);put(s,x,68,z,FRAME);
    }
    public static void build(HubLayout.Sink s){
        HubLayout.build(s);
        overlayVirgin(s);
    }
    private static void overlayVirgin(HubLayout.Sink s){
        // 01: two separate wayfinding silhouettes; no beam across reactor or centre.
        for(int sign:new int[]{-1,1}){
            for(int z=26;z<=27;z++)post(s,sign*5,z);
            put(s,sign*5,69,26,WOOD); put(s,sign*5,69,27,WOOD);
            put(s,sign*6,69,27,WOOD);put(s,sign*7,69,27,sign<0?"purple_terracotta":GARDEN);
            put(s,sign*8,69,27,BRASS);
            if(sign<0){ // suspended cut stone lozenge picking up the silhouette of the card pavilion
                put(s,-7,70,27,"amethyst_block");put(s,-8,70,27,STONE);put(s,-6,70,27,STONE);
                put(s,-7,71,27,"pearlescent_froglight");
            }else{   // forked tree branch; not the silhouette of the charcoal ore markers
                put(s,7,70,27,WOOD);put(s,8,70,27,WOOD);put(s,8,71,27,"moss_block");
                put(s,7,70,26,WOOD);put(s,7,71,26,GLOW);
            }
        }
        // 02: gallery takes over the unused air between the root court and east distributor.
        // Width seven (three for movement, two for shoulders, two for barriers).
        for(int x=28;x<=56;x++)for(int z=-11;z<=-5;z++){
            if(x<30 && (z<-9||z>-7))continue; // do not rebuild the tree court.
            put(s,x,63,z,(z==-5||z==-11)?FRAME:WOOD);
            put(s,x,64,z,(z==-5||z==-11)?BRASS:(z==-8?WOOD:(x%5==0?GARDEN:STONE)));
            if((z==-11&&x>=31)||(z==-5&&x<=51&&x>=32)||x==56)
                rail(s,x,z,z==-11&&x%5==0);
        }
        // New-world only: weave a three-abreast opening through the old manufactured rail,
        // never wipe a cuboid; the live version is intentionally not wired to this method.
        for(int dx=0;dx<=1;dx++)for(int z=-9;z<=-7;z++)for(int y=65;y<=67;y++)put(s,29+dx,y,z,AIR);
        for(int x=52;x<=56;x++)for(int z=-7;z<=-3;z++){
            put(s,x,63,z,FRAME);put(s,x,64,z,x==54?WOOD:STONE);
            if(x==52||x==56){if(z>=-4||z==-7||z==-5)continue;rail(s,x,z,false);}
            else for(int y=65;y<=68;y++)put(s,x,y,z,AIR);
        }
        // Load paths under the bridge: six deep timber/stone triangular consoles join its
        // outside edge to the existing east bridge beam at z=-3; they do not end in midair.
        for(int x:new int[]{31,35,39,43,47,52}){
            for(int z=-11;z<=-3;z++){
                int bottom=59+(int)Math.round((-z-3)*.5);
                for(int y=bottom;y<=63;y++){
                    if(y!=bottom&&y!=63&&z!=-3&&z!=-4)continue;
                    put(s,x,y,z,y==bottom||z==-3?FRAME:DARK);
                }
            }
        }
        // An outboard reading balcony: slower visitors step aside rather than stopping the corridor.
        for(int x=39;x<=47;x++)for(int z=-16;z<=-11;z++){
            if((x==39||x==47)&&z==-16)continue;
            put(s,x,63,z,(z==-16||x==39||x==47)?FRAME:WOOD);
            put(s,x,64,z,(x==39||x==47||z==-16)?BRASS:(x==43?TIE:GARDEN));
            if(z==-16||x==39||x==47){if(z!=-11)rail(s,x,z,false);}
            if(z==-11&&x>=40&&x<=46)put(s,x,65,z,AIR);
        }
        for(int x:new int[]{40,43,46})for(int z=-16;z<=-6;z++){
            int y=58+(int)Math.round((-z-6)*.5);
            put(s,x,y,z,FRAME);put(s,x,y+1,z,FRAME);
            if(z>=-7)for(int u=y;u<=63;u++)put(s,x,u,z,FRAME);
        }
        // Eight mineral sections, named on signs and readable from the walk. No chest or loot.
        for(var mine:MineLayout.Mine.values()){
            int x=33+2*mine.ordinal();
            String casing=mine==MineLayout.Mine.FLUX?"mineflux:flux_conduit":mine.wall;
            int z=sampleWall(mine.ordinal());
            put(s,x,65,z,casing);put(s,x,66,z,mine.accent);put(s,x,67,z,casing);
            put(s,x,66,z+1,"dark_oak_wall_sign[facing=south,waterlogged=false]");
        }
        // Three DIFFERENT vertical sequences: an entry lintel, a taller open reading bay and
        // a right-hand half-canopy at the exit, which leaves the portal sightline open.
        for(int z:new int[]{-11,-5}){
            for(int y=65;y<=68;y++)put(s,34,y,z,y==65?STONE:POST);
            put(s,34,68,z+(z==-11?1:-1),TIE);
        }
        for(int z=-10;z<=-6;z++)put(s,34,69,z,z==-8?GLOW:TIE);
        for(int x:new int[]{40,46}){
            for(int z:new int[]{-16,-5})for(int y=65;y<=71;y++)put(s,x,y,z,y<=66?STONE:POST);
            for(int z=-15;z<=-6;z++){
                int rise=Math.min(2,Math.min(z+15,-6-z));
                put(s,x,71+rise,z,TIE);
                if(rise>0)put(s,x,70+rise,z,TIE);
            }
        }
        // Only the rear part is roofed: daylight stays on the main lane.
        for(int x=40;x<=46;x++)for(int z=-15;z<=-13;z++){
            put(s,x,72+z+15,z,z==-13?BRASS:"dark_oak_slab[type=bottom,waterlogged=false]");
            if(x==40||x==46)put(s,x,71+z+15,z,TIE);
        }
        for(int x:new int[]{50,54}){
            for(int y=65;y<=69;y++)put(s,x,y,-11, y==65?STONE:FRAME);
            for(int z=-10;z<=-8;z++)put(s,x,69,z,TIE);
            put(s,x,68,-10,FRAME);
        }
        for(int x=50;x<=54;x++)put(s,x,69,-8,x==52?GLOW:WOOD);
        // 03: two saddle profiles at the entry to the selling dock, never in front of an NPC.
        for(int x:new int[]{39,52}){
            for(int z=31;z<=32;z++){put(s,x,65,z,DARK);put(s,x,66,z,BRASS);}
            put(s,x,67,31,WOOD);put(s,x,67,32,WOOD);
            put(s,x,68,31,GLOW);
        }
    }
    private static void rail(HubLayout.Sink s,int x,int z,boolean cap){
        put(s,x,65,z,"polished_deepslate_wall");if(cap)put(s,x,66,z,BRASS);
    }
    private NexusGallery41(){}
}
