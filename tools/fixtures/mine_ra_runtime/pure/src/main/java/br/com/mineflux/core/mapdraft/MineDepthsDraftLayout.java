package br.com.mineflux.core.mapdraft;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import static br.com.mineflux.core.mapdraft.MinePilotLayout.*;

/**
 * Pure, unactivated Radioativa/Abissal draft. Separate from the two verified pilots:
 * no server IO, dimension, rewards, network, admission or legacy writes.
 * The historical ordered ore mask and RNG remain owned by MineLayout.
 */
public final class MineDepthsDraftLayout {
    private static final String AIR="minecraft:air", BEDROCK="minecraft:bedrock";
    private static final String TUFF="minecraft:tuff", STONE="minecraft:smooth_stone", TILE="minecraft:deepslate_tiles",
            BRICK="minecraft:tuff_bricks", ANDESITE="minecraft:polished_andesite", CALCITE="minecraft:calcite",
            OCHRE="minecraft:ochre_froglight", SEA="minecraft:sea_lantern",
            GREEN="minecraft:green_stained_glass", OBS="minecraft:crying_obsidian";
    // Pinned to independent enumeration of the untouched MineLayout v11 against seven seeds.
    private static final String RADIO_FILL="2adb6c612c0dcc980a8ce9021ab3dc21cf88ee5b631b4e35f05d7eb926e99602", ABYSS_FILL="d0467fc3518fd5540ce8f9120c3c48725809f818c0dad8c8ef21646ee8bacaa8";
    private MineDepthsDraftLayout(){}

    private static MineLayout.Mine mine(int id) {
        if(id!=4 && id!=5)throw new IllegalArgumentException("Radioativa/Abissal draft only");
        return MineLayout.Mine.byId(id);
    }
    public static List<Cell> oreMask(int mineId) {
        var m=mine(mineId);var out=new ArrayList<Cell>();
        MineLayout.fillPit(m,0,(x,y,z,s)->out.add(new Cell(x-m.originX(),y,z)));
        return List.copyOf(out);
    }
    public static void fill(int mineId,int chamberX,long seed,HubLayout.Sink sink) {
        var m=mine(mineId);
        MineLayout.fillPit(m,seed,(x,y,z,s)->sink.set(chamberX+x-m.originX(),y,z,s));
    }
    private static final class Brush {
        final MineLayout.Mine mine;
        final NavigableMap<Cell,String> cells=new TreeMap<>();
        Brush(MineLayout.Mine m){mine=m;}
        void set(int x,int y,int z,String state) {
            if(Math.abs(x)>SCENIC||Math.abs(z)>SCENIC||y<STATIC_MIN_Y||y>STATIC_MAX_Y||!state.startsWith("minecraft:"))
                throw new IllegalArgumentException("draft outside vanilla envelope");
            if(MineLayout.isMineable(mine,mine.originX()+x,y,z))
                throw new IllegalStateException("static crosses ore mask "+x+","+y+","+z);
            cells.put(new Cell(x,y,z),state);
        }
        void column(int x,int y,int z,int top,String state) {for(int h=y;h<=top;h++)set(x,h,z,state);}
        void box(int x0,int y0,int z0,int x1,int y1,int z1,String state) {
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)column(x,y0,z,y1,state);
        }
        void guard(int x,int z,String rock,String glass) {
            if(Math.max(Math.abs(x),Math.abs(z))<=MineLayout.PIT)
                throw new IllegalArgumentException("guard covers ore column");
            set(x,65,z,rock);set(x,66,z,glass);
        }
    }
    private static void common(Brush b,String rock,String tread,String guard,String glass) {
        for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));
            b.set(x,52,z,BEDROCK);
            if(ring>8){
                b.column(x,53,z,63,rock);b.set(x,64,z,ring==9?"minecraft:polished_deepslate":tread);
            }
            if(ring==14)b.guard(x,z,guard,glass);
        }
        // Exactly the two historical ladders and their static backing at z±9.
        for(int y=53;y<=64;y++){
            b.set(0,y,-8,"minecraft:ladder[facing=south]");
            b.set(0,y,8,"minecraft:ladder[facing=north]");
        }
        for(int x=-20;x<=20;x++)for(int z=-20;z<=20;z++)
            if(Math.max(Math.abs(x),Math.abs(z))>14)b.column(x,58,z,64,rock);
    }
    private static void rampCell(Brush b,int x,int feet2,int z,String full,String slab){
        int y=feet2/2;
        if((feet2&1)==0){b.set(x,y-1,z,full);b.column(x,y,z,68,AIR);}
        else {b.set(x,y,z,slab);b.column(x,y+1,z,68,AIR);}
    }
    private static void galleryCell(Brush b,int x,int floor,int z,String tread,String roof){
        b.set(x,floor,z,tread);b.column(x,floor+1,z,floor+3,AIR);
        b.set(x,floor+4,z,roof);
    }
    private static Hatch hatch(Brush b,int x,int z,int floor,String facing,String support) {
        int sx=x,sz=z;
        switch(facing){case "east"->sx--;case "west"->sx++;case "north"->sz++;case "south"->sz--;default->throw new IllegalArgumentException("facing");}
        if(Math.max(Math.abs(sx),Math.abs(sz))<=8)throw new IllegalArgumentException("ore as support");
        for(int y=floor+1;y<=64;y++){
            b.set(sx,y,sz,support);b.set(x,y,z,"minecraft:ladder[facing="+facing+"]");
        }
        b.column(x,65,z,67,AIR);
        return new Hatch(new Foot(x,2*(floor+1),z),new Foot(x,130,z),facing);
    }
    public static Plan build(int mineId) {
        var m=mine(mineId);var b=new Brush(m);
        boolean radio=mineId==4;
        int lower=radio?116:110,floor=lower/2-1;
        String rock=radio?TUFF:BRICK,tread=radio?STONE:ANDESITE,slab=radio?"minecraft:smooth_stone_slab[type=bottom,waterlogged=false]":"minecraft:polished_andesite_slab[type=bottom,waterlogged=false]",
                guard=radio?ANDESITE:BRICK,glass=radio?"minecraft:gray_stained_glass":"minecraft:light_gray_stained_glass",light=radio?OCHRE:SEA;
        common(b,rock,tread,guard,glass);
        // Structural load path beneath the bunker and both ruin piers, not suspended slabs.
        if(radio){b.box(-11,52,-19,9,57,-15,rock);}
        else{for(int x:new int[]{-11,5})b.box(x-2,52,-18,x+2,57,-15,rock);}
        // Two separately legible arrival cues; the central exit threshold is untouched.
        for(int i=2;i<= (radio?12:6);i++) b.set((radio?1:-1)*i,64,10,radio?ANDESITE:CALCITE);
        var quick=new Foot(radio?7:-6,130,9); b.set(quick.x(),64,9,light);
        for(int x=-1;x<=1;x++)b.set(x,64,12,"minecraft:polished_deepslate");
        for(int x:new int[]{-2,2})b.set(x,64,12,light);
        var descent=new ArrayList<Foot>();var faces=new ArrayList<Foot>();var hatches=new ArrayList<Hatch>();
        Foot lowerEntry;
        if(radio){
            for(int i=0;i<=14;i++){
                for(int x:new int[]{12,13})rampCell(b,x,130-i,10-i,tread,slab);
                descent.add(new Foot(12,130-i,10-i));
            }
            lowerEntry=new Foot(11,lower,-4);
            for(int x=9;x<=11;x++)for(int z=-8;z<=8;z++){
                boolean bay=Math.abs(z+6)<=1||Math.abs(z)<=1||Math.abs(z-6)<=1;
                if(x==9&&!bay)continue;
                galleryCell(b,x,floor,z,x==11&&(z==-6||z==0||z==6)?light:tread,bay?STONE:rock);
                if(x==9)faces.add(new Foot(9,lower,z));
            }
            // Three masonry chambers are identified by actual recessed light wells and
            // continuous jambs. All changes are at the ceiling, the existing solid
            // dividers or the floor finish; the two body-clear traffic lanes do not narrow.
            for(int center:new int[]{-6,0,6}){
                for(int z=center-1;z<=center+1;z++){
                    b.set(9,floor+4,z,AIR); // one extra block of daylight-like overhead volume
                    b.set(9,floor+5,z,STONE);
                    b.set(10,floor+4,z,z==center?AIR:STONE);
                    if(z==center){
                        b.set(10,floor+5,z,OCHRE);
                        // Replace the old floor beacon by the recessed ceiling beacon.
                        b.set(10,floor,z,ANDESITE);b.set(11,floor,z,ANDESITE);
                    }
                    b.set(9,floor,z,z==center?ANDESITE:STONE);
                }
                for(int z:new int[]{center-2,center+2}){
                    b.column(9,floor,z,floor+4,TILE);
                    b.set(10,floor+4,z,TILE);
                }
            }
            for(int z:new int[]{-3,3}){
                b.column(9,floor,z,floor+4,TILE);for(int x=10;x<=11;x++)b.set(x,floor+4,z,TILE);
            }
            hatches.add(hatch(b,10,-7,floor,"west",rock));
            hatches.add(hatch(b,10,7,floor,"west",rock));
            for(int z=-4;z<=8;z++)b.guard(11,z,guard,glass);
            for(int x:new int[]{12,13})b.guard(x,-5,guard,glass);
            radioScenery(b);
        }else{
            // A broad switch in direction, not a spiral: two continuous parallel passages and
            // a level 2x3 landing. The outside lane goes around rather than through the other player.
            for(int i=0;i<=9;i++){
                for(int z:new int[]{12,13})rampCell(b,-3-i,130-i,z,tread,slab);
                descent.add(new Foot(-3-i,130-i,12));
            }
            for(int x:new int[]{-12,-13})for(int z=11;z<=13;z++)rampCell(b,x,121,z,tread,slab);
            descent.add(new Foot(-12,121,11));
            for(int i=10;i<=20;i++){
                int z=20-i;
                for(int x:new int[]{-12,-13})rampCell(b,x,130-i,z,tread,slab);
                descent.add(new Foot(-12,130-i,z));
            }
            lowerEntry=new Foot(-11,lower,0);
            for(int x=-11;x<=-9;x++)for(int z=-5;z<=11;z++){
                galleryCell(b,x,floor,z,x==-11&&(z==-4||z==3||z==8)?light:tread,BRICK);
                if(x==-9&&z>=-5&&z<=8)faces.add(new Foot(x,lower,z));
            }
            for(int x=-8;x<=-3;x++)for(int z=9;z<=11;z++){
                galleryCell(b,x,floor,z,z==11&&(x==-7||x==-3)?light:tread,BRICK);
                if(z==9&&x!=-5)faces.add(new Foot(x,lower,z));
            }
            // The sunken ruin turns into the south branch; small high lintels frame the
            // turn without invading the two-person passage or covering the ore face.
            for(int z:new int[]{-3,3,7})for(int x=-11;x<=-9;x++)b.set(x,floor+4,z,TILE);
            for(int z=9;z<=11;z++)b.set(-6,floor+4,z,TILE);
            hatches.add(hatch(b,-10,-1,floor,"south",rock));
            hatches.add(hatch(b,-5,10,floor,"south",rock));
            for(int z=0;z<=11;z++)b.guard(-11,z,guard,glass);
            // Keep the shallow shoulder walkable beside the south hatch; an east-facing
            // mouth plus a full-length rail initially isolated the quick work face.
            for(int x=-10;x<=-9;x++)b.guard(x,11,guard,glass);
            for(int x:new int[]{-12,-13})b.guard(x,-1,guard,glass);
            abyssScenery(b);
        }
        for(var h:hatches)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int x=h.top().x()+d[0],z=h.top().z()+d[1];
            if(x==h.approach().x()&&z==h.approach().z())b.set(x,64,z,light);
            else {b.guard(x,z,guard,glass);
                if(x==2*h.top().x()-h.approach().x()&&z==2*h.top().z()-h.approach().z())b.set(x,67,z,guard);}
        }
        var exits=new ArrayList<Foot>();var rims=new ArrayList<Foot>();
        for(int x=-1;x<=1;x++){
            exits.add(new Foot(x,130,12));for(int z:new int[]{-9,9})rims.add(new Foot(x,130,z));
        }
        var mask=oreMask(mineId);if(mask.size()!=3444||!mask.equals(MinePilotLayout.oreMask(0)))
            throw new IllegalStateException("historical ordered mask changed");
        var spawn=new Foot(0,130,10);var peer=new Foot(2,130,10);
        String sampling=radio?RADIO_FILL:ABYSS_FILL;
        var meta=new StringBuilder("bounds=-20,20,52,101,-20,20;authorized=-15,15,45,89,-15,15\n");
        for(var f:List.of(spawn,peer,quick,lowerEntry))append(meta,f);
        for(var group:List.of(exits,descent,faces,rims)){meta.append("group\n");for(var f:group)append(meta,f);}
        for(var h:hatches){append(meta,h.base());append(meta,h.top());append(meta,h.approach());meta.append(h.facing()).append('\n');}
        for(var c:mask)meta.append(c.x()).append(',').append(c.y()).append(',').append(c.z()).append('\n');
        String digest=hash(mineId,b.cells,meta.append(LEGACY_MASK_SHA).append(sampling).toString());
        return new Plan(new Manifest(mineId,new Limits(-20,20,52,101,-20,20),new Limits(-15,15,45,89,-15,15),
                spawn,peer,exits,quick,descent,lowerEntry,faces,hatches,rims,mask.size(),LEGACY_MASK_SHA,sampling,digest),b.cells);
    }
    private static void append(StringBuilder out,Foot f){out.append(f.x()).append(',').append(f.feet2()).append(',').append(f.z()).append('\n');}
    private static String hash(int id,NavigableMap<Cell,String> map,String meta){
        try{var m=MessageDigest.getInstance("SHA-256");m.update(("mineflux-mines-v2-draft-"+id+"\n"+meta).getBytes(StandardCharsets.UTF_8));
            for(var e:map.entrySet()){var c=e.getKey();m.update((c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));}
            return HexFormat.of().formatHex(m.digest());
        }catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }

    /** A sunk service bunker: bright stone wall, deep seams, heavy shoulders resting on the ledge.
        Green marks only the enclosed observation glass. No fake interactive machine or added damage. */
    private static void radioScenery(Brush b){
        for(int x=-19;x<=19;x++)for(int z=-19;z<=8;z++){
            int r=Math.max(Math.abs(x),Math.abs(z));if(r<=14)continue;
            int yMax=65+(r-15)+(z<-12?2:0)+(x>13?1:0);
            b.column(x,65,z,yMax,TUFF);
        }
        // West-facing geological cut: a single asymmetric crest, a setback notch and
        // a continuous dark bedding seam. Sculpt only the exterior bank, never the
        // two walking lanes or pit. The rear bank stays attached to the intact base.
        for(int x=-20;x<=-15;x++)for(int z=-12;z<=11;z++){
            int depth=-15-x;
            int rise=Math.max(0,7-Math.abs(z+4)/2);
            int notch=(z>=-5&&z<=2)?Math.max(0,4-Math.abs(z+1)):0;
            int crest=64+Math.min(10,depth+rise)+(z<-6?1:0)-Math.max(0,notch-depth);
            if(z>=6)crest=Math.min(crest,64+Math.max(0,depth-(z-6)/2));
            int seam=67+Math.floorDiv(z+12,9);
            for(int y=58;y<=Math.max(crest,76);y++){
                if(y<=crest)b.set(x,y,z,y==seam?TILE:y==seam+1?ANDESITE:TUFF);
                else if(b.cells.containsKey(new Cell(x,y,z)))b.set(x,y,z,AIR);
            }
        }
        // Low stepped mass follows the rock course; slotted facade stops before the east ramp sightline.
        for(int x=-11;x<=9;x++)for(int z=-19;z<=-15;z++){
            int t=Math.min(x+11,9-x),rear=-15-z;
            int h=70+Math.min(t/2,3)+rear/2;
            for(int y=65;y<=h;y++){
                boolean window=y>=69&&y<=70&&x>=-7&&x<=5&&(x+7)%5<3&&t>=3;
                String s=y<=66||y==h?ANDESITE:STONE;
                if(window&&z==-15)s=GREEN;
                if(window&&z==-16)s=((x+7)%5==1&&y==69)?OCHRE:TILE;
                if(y==68&&z==-15&&t>=3)s=TILE;
                b.set(x,y,z,s);
            }
        }
        // Four narrow buttresses integrated with the front, not free-floating decorative blocks.
        for(int x:new int[]{-9,-4,1,7}){
            b.column(x,65,-14,68,ANDESITE);b.column(x,65,-15,71,ANDESITE);
            b.set(x,69,-14,TILE);
        }
        // Projecting eaves create a real shadow lip above the three observation slots.
        b.box(-8,72,-15,6,72,-14,ANDESITE);
        b.column(14,67,11,68,ANDESITE);b.set(14,69,11,OCHRE);
    }
    /** A single broken corbel arch reaches across an unlit recess. Each arm overlaps the
        previous course. Pale tuff and calcite reveal the silhouette without blacking out the mine. */
    private static void abyssScenery(Brush b){
        for(int x=-19;x<=19;x++)for(int z=-19;z<=8;z++){
            int r=Math.max(Math.abs(x),Math.abs(z));if(r<=14)continue;
            int high=66+(r-15)+(z<-11?2:0)+(x<-12?1:0);
            for(int y=65;y<=high;y++)b.set(x,y,z,y==high?TUFF:y<=66?TILE:BRICK);
        }
        for(int z=-18;z<=-15;z++)for(int s:new int[]{-1,1}){
            int cx=-3+s*8;
            for(int x=cx-2;x<=cx+2;x++)b.column(x,65,z,68,TILE);
            for(int x=cx-1;x<=cx+1;x++){
                b.column(x,69,z,75,BRICK);
                if(x==cx&&z==-15){b.column(x,69,z,72,OBS);b.set(x,73,z,SEA);}
            }
            for(int x=cx-2;x<=cx+2;x++)b.set(x,75,z,TILE);
            int courses=s<0?7:4;
            for(int k=0;k<courses;k++){
                int c=cx-s*k;
                for(int x=c-1;x<=c+1;x++){
                    b.set(x,76+k,z,(z==-15&&x==c-s)?CALCITE:BRICK);
                }
            }
        }
        // Broken keystone is on the ground below the gap, never suspended.
        b.box(-4,65,-17,-2,67,-15,BRICK);b.box(-4,68,-17,-3,68,-15,CALCITE);
        b.set(-3,67,-15,CALCITE);
        // A fractured cleft beyond the intact north guard: the fissure starts
        // beside (not beneath) the fallen keystone and bends toward the rear.
        // It has a stone floor. The west/east wall toes, both pier foundations,
        // and the entire guard at z=-14 remain solid, including its original lights.
        for(int z=-19;z<=-15;z++){
            int left=z<=-17?1:0;
            int right=left+1;
            int floor=58+(z==-19?1:0);
            for(int x=left;x<=right;x++){
                b.set(x,floor,z,TILE);
                // Remove only previously declared exterior terrain: no unbounded cuts.
                for(int y=floor+1;y<=78;y++)if(b.cells.containsKey(new Cell(x,y,z)))b.set(x,y,z,AIR);
            }
            int l=left-1,r=right+1;
            // These are existing solid bank faces, capped by pale rock ribs; keep
            // the nearest pier (x>=3) unchanged and no extra walkable branch.
            for(int y=floor+1;y<=66;y++){
                if(l>=-1)b.set(l,y,z,y<=61?TILE:y==63?CALCITE:BRICK);
                if(r<=2)b.set(r,y,z,y<=61?TILE:BRICK);
            }
        }
    }
}
