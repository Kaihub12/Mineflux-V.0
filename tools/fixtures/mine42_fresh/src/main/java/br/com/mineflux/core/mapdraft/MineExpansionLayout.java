package br.com.mineflux.core.mapdraft;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import static br.com.mineflux.core.mapdraft.MinePilotLayout.*;

/**
 * Pure, unactivated Magma/Glacial draft. Separate from the two verified pilots:
 * no server IO, dimension, rewards, network, admission or legacy writes.
 * The historical ordered ore mask and RNG remain owned by MineLayout.
 */
public final class MineExpansionLayout {
    private static final String AIR="minecraft:air", BEDROCK="minecraft:bedrock";
    private static final String MAGMA_ROCK="minecraft:tuff", MAGMA_TREAD="minecraft:polished_andesite",
            MAGMA_SLAB="minecraft:polished_andesite_slab[type=bottom,waterlogged=false]",
            MAGMA_GUARD="minecraft:polished_blackstone", MAGMA_GLASS="minecraft:orange_stained_glass",
            AMBER="minecraft:shroomlight";
    private static final String ICE_ROCK="minecraft:calcite", ICE_TREAD="minecraft:smooth_quartz",
            ICE_SLAB="minecraft:smooth_quartz_slab[type=bottom,waterlogged=false]",
            ICE_GUARD="minecraft:calcite", ICE_GLASS="minecraft:light_blue_stained_glass",
            PEARL="minecraft:sea_lantern";
    // Canonical sampling: seed + ordered local x,y,z,state UTF-8, line-by-line.
    // A separate fixture freezes these from the historical version and compares
    // independent RNG and every coordinate. These constants are set from that baseline.
    private static final String MAGMA_FILL_SHA="5752b1dbf2af3688b7abe974ac67ec2171de69dc27d646c07e89b785abc079cc";
    private static final String GLACIAL_FILL_SHA="70968d07f72db7e42f0539a2cea966f1ba621c9521c62d007207fbb9baacccd7";
    private MineExpansionLayout(){}

    private static MineLayout.Mine mine(int id) {
        if(id!=2 && id!=3)throw new IllegalArgumentException("Magma/Glacial draft only");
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
        boolean hot=mineId==2;int side=hot?-1:1,run=hot?12:10,startZ=10,finishZ=startZ-run,lower=130-run,floor=lower/2-1;
        String rock=hot?MAGMA_ROCK:ICE_ROCK,tread=hot?MAGMA_TREAD:ICE_TREAD,slab=hot?MAGMA_SLAB:ICE_SLAB,
                guard=hot?MAGMA_GUARD:ICE_GUARD,glass=hot?MAGMA_GLASS:ICE_GLASS,light=hot?AMBER:PEARL;
        common(b,rock,tread,guard,glass);
        // Single readable line from arrival to face/ramp; no decorative obstacles.
        for(int i=2;i<=11;i++)b.set(side*i,64,10,tread);
        String inlay=hot?"minecraft:terracotta":"minecraft:light_blue_terracotta";
        b.set(side*3,64,10,inlay);b.set(side*3,64,11,inlay);
        for(int i=4;i<=12;i++)b.set(side*i,64,11,inlay);
        // One grounded shoulder (part of outer guard) identifies the descending
        // mouth from the arrival angle; neither ramp lane gets a column.
        b.column(side*14,67,11,68,guard);b.set(side*14,69,11,light);
        var quick=new Foot(side*5,130,9);
        b.set(side*5,64,9,light);
        for(int x=-1;x<=1;x++)b.set(x,64,12,"minecraft:polished_deepslate");
        b.set(-2,64,12,AMBER);b.set(2,64,12,AMBER);
        var descent=new ArrayList<Foot>();
        for(int i=0;i<=run;i++){
            int z=startZ-i,feet2=130-i;
            for(int x:new int[]{side*12,side*13})rampCell(b,x,feet2,z,tread,slab);
            descent.add(new Foot(side*12,feet2,z));
        }
        var faces=new ArrayList<Foot>();var hatches=new ArrayList<Hatch>();
        Foot lowerEntry=new Foot(side*11,lower,finishZ);
        if(hot) {
            // Recesses in the hot face are cut in STATIC rock, not the ore.
            for(int x=-11;x<=-9;x++)for(int z=-7;z<=9;z++){
                if(x==-9&&(z==-4||z==-3||z==2||z==3))continue;
                galleryCell(b,x,floor,z,x==-11&&(z==-6||z==0||z==6)?light:tread,z>=-6&&z<=-4||z>=3&&z<=6?"minecraft:tuff":rock);
            }
            for(int z=-7;z<=8;z++)if(z!=-4&&z!=-3&&z!=2&&z!=3)faces.add(new Foot(-9,lower,z));
            hatches.add(hatch(b,-10,9,floor,"east",rock));
            hatches.add(hatch(b,-10,-5,floor,"east",rock));
            magmaScenery(b);
        }else{
            // Two short ice-cut niches at the NE shoulder; deliberately avoids
            // the long northern wrap whose weighted escape was too close to limit.
            for(int x=9;x<=11;x++)for(int z=-10;z<=9;z++)
                galleryCell(b,x,floor,z,x==11&&(z==-8||z==-2||z==5)?light:tread,z<=-6?"minecraft:packed_ice":rock);
            for(int x=7;x<=8;x++)for(int z=-10;z<=-9;z++)
                galleryCell(b,x,floor,z,x==7&&z==-10?light:tread,rock);
            for(int z=-8;z<=7;z++)faces.add(new Foot(9,lower,z));
            for(int x=7;x<=8;x++)faces.add(new Foot(x,lower,-9));
            hatches.add(hatch(b,10,-4,floor,"south",rock));
            // Move the south escape to the actual corner: the former mouth at
            // (10,8) closed the inner deck and forced a full perimeter detour.
            hatches.add(hatch(b,9,9,floor,"east",rock));
            glacialScenery(b);
        }
        // Guard the inner side of the descending corridor and its north end,
        // except the exact hatch mouths. Both ramp lanes remain visible/clear.
        for(int z=finishZ;z<=8;z++){
            final int zz=z;
            if(hatches.stream().noneMatch(h->(h.top().x()==side*11&&h.top().z()==zz)
                    ||(h.approach().x()==side*11&&h.approach().z()==zz)))
                b.guard(side*11,z,guard,glass);
        }
        for(int x:new int[]{side*12,side*13})b.guard(x,finishZ-1,guard,glass);
        for(var h:hatches)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int x=h.top().x()+d[0],z=h.top().z()+d[1];
            if(x==h.approach().x()&&z==h.approach().z())b.set(x,64,z,light);
            else {
                b.guard(x,z,guard,glass);
                // Taller backing marker, not a roof over the climb/approach.
                if(x==h.top().x()- (h.approach().x()-h.top().x())&&z==h.top().z()-(h.approach().z()-h.top().z()))b.set(x,67,z,guard);
            }
        }
        var exits=new ArrayList<Foot>();var rims=new ArrayList<Foot>();
        for(int x=-1;x<=1;x++){
            exits.add(new Foot(x,130,12));for(int z:new int[]{-9,9})rims.add(new Foot(x,130,z));
        }
        var mask=oreMask(mineId);if(mask.size()!=3444||!mask.equals(MinePilotLayout.oreMask(0)))
            throw new IllegalStateException("historical ordered mask changed");
        var spawn=new Foot(0,130,10);var peer=new Foot(2,130,10);
        String sampling=hot?MAGMA_FILL_SHA:GLACIAL_FILL_SHA;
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
    private static void magmaScenery(Brush b) {
        // Large continuous bands, open southern entry, and a single supported
        // stepped throat. Tuff is dominant and blackstone appears only deeper.
        for(int x=-19;x<=19;x++)for(int z=-19;z<=9;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));if(ring<=14)continue;
            int flank=z<-14?1:0,west=x<0?1:0;
            int high=68+(ring-15)*2+Math.floorMod(Math.floorDiv(x,4)+Math.floorDiv(z,5),3)+flank*3+west*2;
            if(z>2)high-=2;
            for(int y=65;y<=high;y++){
                int band=Math.floorMod(y+Math.floorDiv(x-z,6),10);
                String s=y<=66?"minecraft:blackstone":band>=7?"minecraft:basalt":"minecraft:tuff";
                b.set(x,y,z,s);
            }
        }
        // A wide, tapered recut above the grounded base. Actually clear the
        // recess (rather than leaving the general ridge behind it), and retain
        // contiguous rock backing. Ember seam is a small detail in the throat.
        for(int x=-10;x<=4;x++)for(int z=-19;z<=-15;z++){
            int dx=x+4,high=78+Math.max(0,10-2*Math.abs(dx))+Math.floorDiv(-z-15,2);
            for(int y=65;y<=high;y++){
                int opening=y<=71?3:y<=76?4:y<=79?2:1;
                boolean fissure=Math.abs(dx)<=opening&&y>=69&&y<=81;
                if(fissure&&z>=-16){b.set(x,y,z,AIR);continue;}
                String rock=(y+Math.floorDiv(x,4))%10>=7?"minecraft:basalt":"minecraft:tuff";
                if(y<=66)rock="minecraft:blackstone";
                if(fissure&&z==-17&&Math.abs(dx)<=2&&y>=71&&y<=78)
                    rock=(Math.abs(dx)<=1&&(y==73||y==77))?"minecraft:shroomlight":Math.abs(dx)==2?"minecraft:terracotta":"minecraft:red_terracotta";
                b.set(x,y,z,rock);
            }
        }
        b.set(-9,64,-7,AMBER);
    }
    private static void glacialScenery(Brush b) {
        // Broad snow patches and an irregular but coherent taper toward NE.
        // Packed ice stands in the inaccessible ridge; sealed mineral floor is
        // smooth quartz. Blue ice appears only as a narrow visible seam.
        for(int x=-19;x<=19;x++)for(int z=-19;z<=10;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));if(ring<=14)continue;
            int ne=Math.max(0,9-Math.abs(x-10)/3-Math.abs(z+16)/3);
            int high=67+(ring-15)+ne+Math.floorMod(Math.floorDiv(x,4)+Math.floorDiv(z,4),2);
            if(z>=4)high-=1;
            if(x<0&&z>-13)high-=1;
            for(int y=65;y<=high;y++){
                boolean seam=y>=73&&y<=80&&Math.abs(x+z+3)<=1;
                String s=y<=69?"minecraft:calcite":seam?"minecraft:blue_ice":"minecraft:packed_ice";
                b.set(x,y,z,s);
            }
            if(ring>=17&&z<=-11&&x>=2&&high>=74)b.set(x,high,z,"minecraft:snow_block");
        }
        // Rear crest taller, frontal ice bevel drops two blocks per band.
        // Adjacent, anchored columns and wide snowcap, not random serrations.
        for(int x=4;x<=16;x++)for(int z=-19;z<=-15;z++){
            int center=9+Math.floorDiv(z+19,2),high=74+2*(-z-15)+Math.max(0,11-2*Math.abs(x-center));
            for(int y=65;y<=high;y++){
                boolean seam=Math.abs(x-center+1)<=1&&y>=76&&y<=82;
                String s=y<=69?"minecraft:calcite":seam?"minecraft:blue_ice":"minecraft:packed_ice";
                b.set(x,y,z,s);
            }
            if(high>=79&&x>=5&&x<=15)b.set(x,high,z,"minecraft:snow_block");
        }
        b.set(9,68,-15,PEARL);b.set(13,64,10,PEARL);b.set(9,64,-9,PEARL);
    }
}
