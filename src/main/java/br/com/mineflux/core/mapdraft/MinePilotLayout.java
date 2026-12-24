package br.com.mineflux.core.mapdraft;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Local-coordinate pilots exclusively for future mineflux:mines_v2.
 * No world IO, no update paths, no rewards and no old-dimension writes.
 * Static structure and ore population are deliberately separate.
 */
public final class MinePilotLayout {
    public static final int STATIC_MIN_Y=52,STATIC_MAX_Y=101,SCENIC=20;
    private static final String AIR="minecraft:air";
    // Fingerprints pinned from the preserved 0.55 MineLayout, not recalculated from a new candidate.
    public static final String LEGACY_MASK_SHA="78afca2e875ed101b3eda29d5dd9f70e6d5858c856c283574956ef9f93520a4e";
    private static final String IRON_FILL_SHA="42d64f03006c9f12bbc6d8a57c6163023171556d9b5693298bdd948abcb1eb0f";
    private static final String CRYSTAL_FILL_SHA="240333cec1112a936d3af5bb5e25e79b7a3f56e6d1a0e8d204aca2bc92959c1c";
    public record Cell(int x,int y,int z) implements Comparable<Cell> {
        @Override public int compareTo(Cell o){
            int c=Integer.compare(y,o.y);if(c!=0)return c;
            c=Integer.compare(z,o.z);return c!=0?c:Integer.compare(x,o.x);
        }
    }
    /** Feet in half-block units; a bottom slab's surface is an odd feet2. */
    public record Foot(int x,int feet2,int z) {
        public double y(){return feet2/2.0;}
    }
    public record Limits(int xMin,int xMax,int yMin,int yMax,int zMin,int zMax) {}
    public record Hatch(Foot base,Foot top,String facing) {
        /** Deliberate only upper approach, aligned to ladder face (opposite its supporting block). */
        public Foot approach(){
            return switch(facing){
                case "east"->new Foot(top.x+1,top.feet2,top.z);
                case "west"->new Foot(top.x-1,top.feet2,top.z);
                case "north"->new Foot(top.x,top.feet2,top.z-1);
                case "south"->new Foot(top.x,top.feet2,top.z+1);
                default->throw new IllegalArgumentException("invalid ladder facing");
            };
        }
    }
    public record Manifest(int mineId,Limits staticBounds,Limits playerBounds,Foot spawn,Foot peerSpawn,List<Foot> exits,
                           Foot quickFace,List<Foot> descent,Foot lowerEntry,List<Foot> lowerFaces,List<Hatch> hatches,
                           List<Foot> rimCandidates,int oreCount,String legacyMaskFingerprint,String legacySamplingFingerprint,String digest) {
        public Manifest {
            exits=List.copyOf(exits);descent=List.copyOf(descent);lowerFaces=List.copyOf(lowerFaces);
            hatches=List.copyOf(hatches);rimCandidates=List.copyOf(rimCandidates);
        }
    }
    public record Plan(Manifest manifest,NavigableMap<Cell,String> blocks) {
        public Plan {
            blocks=Collections.unmodifiableNavigableMap(new TreeMap<>(blocks));
        }
        /** chamberX is the slot center, not the legacy mine ordinal origin. */
        public void emitStatic(int chamberX,HubLayout.Sink sink){
            for(var e:blocks.entrySet()){
                var p=e.getKey();sink.set(chamberX+p.x,p.y,p.z,e.getValue());
            }
        }
    }

    private static final String IRON_BASE="minecraft:deepslate_bricks",IRON_TREAD="minecraft:polished_andesite",
            IRON_SLAB="minecraft:polished_andesite_slab[type=bottom,waterlogged=false]",
            CRYSTAL_BASE="minecraft:smooth_basalt",CRYSTAL_TREAD="minecraft:calcite",
            CRYSTAL_SLAB="minecraft:smooth_stone_slab[type=bottom,waterlogged=false]",
            AMBER="minecraft:ochre_froglight",PEARL="minecraft:pearlescent_froglight";

    private static final class Brush {
        final MineLayout.Mine mine;
        final TreeMap<Cell,String> cells=new TreeMap<>();
        Brush(MineLayout.Mine mine){this.mine=mine;}
        void set(int x,int y,int z,String state){
            if(Math.abs(x)>SCENIC||Math.abs(z)>SCENIC||y<STATIC_MIN_Y||y>STATIC_MAX_Y)
                throw new IllegalArgumentException("pilot outside reserved bounds: "+new Cell(x,y,z));
            if(!state.startsWith("minecraft:"))throw new IllegalArgumentException("non-vanilla material "+state);
            if(MineLayout.isMineable(mine,mine.originX()+x,y,z))
                throw new IllegalStateException("static plan touches ore mask "+new Cell(x,y,z));
            cells.put(new Cell(x,y,z),state);
        }
        void set(int x,int y,int z,String state,int endY){
            for(int h=y;h<=endY;h++)set(x,h,z,state);
        }
        void box(int x0,int y0,int z0,int x1,int y1,int z1,String s){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y0,z,s,y1);
        }
    }

    private MinePilotLayout(){}
    public static Plan build(int mineId){
        var mine=pilotMine(mineId);var b=new Brush(mine);
        boolean iron=mine==MineLayout.Mine.IRON;
        String rock=iron?IRON_BASE:CRYSTAL_BASE, deck=iron?IRON_TREAD:CRYSTAL_TREAD;
        common(b,rock,deck,iron?"minecraft:gray_stained_glass":"minecraft:white_stained_glass");
        int side=iron?-1:1;String light=iron?AMBER:PEARL;
        // Readable entrance lane, stage-I face and exit threshold, painted only on static floor.
        for(int i=2;i<=9;i++)b.set(side*i,64,10,i==5?light:deck);
        b.set(side*9,64,9,deck);b.set(side*9,64,8,light);
        for(int i=10;i<=12;i++)b.set(side*i,64,8,deck);
        for(int x=-1;x<=1;x++)b.set(x,64,12,"minecraft:polished_deepslate");
        b.set(-2,64,12,AMBER);b.set(2,64,12,AMBER);
        // A broad optional side access, actual half-step descent, no jumping or crossing the ore.
        var descent=new ArrayList<Foot>();
        int run=iron?12:16,lower=iron?118:114;
        for(int i=0;i<=run;i++){
            int z=8-i,feet2=130-i;
            for(int x:new int[]{side*12,side*13})rampCell(b,x,feet2,z,deck,iron?IRON_SLAB:CRYSTAL_SLAB);
            descent.add(new Foot(side*12,feet2,z));
        }
        int floor=lower/2-1;
        var faces=new ArrayList<Foot>();var hatches=new ArrayList<Hatch>();
        Foot lowerEntry;
        if(iron){
            // Straight working trench divided into visible bays, with broad protected floor.
            for(int x=-11;x<=-9;x++)for(int z=-7;z<=10;z++)
                galleryCell(b,x,floor,z,x==-11&&Math.floorMod(z,4)==0?light:deck,rock);
            for(int z=-7;z<=7;z++)faces.add(new Foot(-9,lower,z));
            lowerEntry=new Foot(-10,lower,-4);
            hatches.add(hatch(b,-11,-7,floor,"east",rock));
            hatches.add(hatch(b,-10,10,floor,"east",rock));
            ironScenery(b);
        }else{
            // Connected L with two alternative exposures, not a straight copy of the quarry.
            for(int x=3;x<=11;x++)for(int z=-11;z<=10;z++){
                if(x<9&&z> -9)continue;
                boolean marker=x==10&&(z==-10||z==-4||z==3)||z==-10&&x==5;
                galleryCell(b,x,floor,z,marker?light:deck,rock);
            }
            for(int z=-8;z<=5;z++)faces.add(new Foot(9,lower,z));
            for(int x=3;x<=8;x++)faces.add(new Foot(x,lower,-9));
            lowerEntry=new Foot(11,lower,-8);
            // Northern escape at the L elbow avoids a long upper detour (includes 8-step climb).
            hatches.add(hatch(b,9,-9,floor,"south",rock));
            hatches.add(hatch(b,10,10,floor,"west",rock));
            crystalScenery(b);
        }
        // Lip guards on deck side of the deep ramp. Leave hatch exit and entry open.
        for(int z=8-run;z<=5;z++){
            final int zz=z;
            if(hatches.stream().noneMatch(h->(h.top.x==side*11&&h.top.z==zz)||(h.approach().x==side*11&&h.approach().z==zz)))
                guard(b,side*11,z,rock,iron?"minecraft:gray_stained_glass":"minecraft:white_stained_glass");
        }
        for(int x:new int[]{side*12,side*13})
            guard(b,x,7-run,rock,iron?"minecraft:gray_stained_glass":"minecraft:white_stained_glass");
        // Three closed sides, one visibly marked approach. This prevents an ordinary
        // walk across a six/eight-block chute without facing its supported ladder.
        // Do not use moving trapdoors or doors whose collision depends on runtime state.
        for(var h:hatches){
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int x=h.top.x+d[0],z=h.top.z+d[1];
                if(x==h.approach().x&&z==h.approach().z){
                    b.set(x,64,z,light);
                }else guard(b,x,z,rock,iron?"minecraft:gray_stained_glass":"minecraft:white_stained_glass");
            }
        }

        var exits=new ArrayList<Foot>();var rims=new ArrayList<Foot>();
        for(int x=-1;x<=1;x++){
            exits.add(new Foot(x,130,12));
            for(int z:new int[]{-9,9})rims.add(new Foot(x,130,z));
        }
        var mask=oreMask(mineId);
        var spawn=new Foot(0,130,10);var peer=new Foot(2,130,10);var quick=new Foot(side*9,130,8);
        var metadata=new StringBuilder("bounds=-20,20,52,101,-20,20;authorized=-15,15,45,89,-15,15\n");
        for(var f:List.of(spawn,peer,quick,lowerEntry))appendFoot(metadata,f);
        for(var group:List.of(exits,descent,faces,rims)){
            metadata.append("group\n");for(var f:group)appendFoot(metadata,f);
        }
        for(var h:hatches){appendFoot(metadata,h.base);appendFoot(metadata,h.top);appendFoot(metadata,h.approach());metadata.append(h.facing).append('\n');}
        metadata.append("ore\n");for(var c:mask)metadata.append(c.x).append(',').append(c.y).append(',').append(c.z).append('\n');
        var manifest=new Manifest(mineId,new Limits(-20,20,52,101,-20,20),
                new Limits(-15,15,45,89,-15,15),spawn,peer,exits,
                quick,descent,lowerEntry,faces,hatches,rims,mask.size(),LEGACY_MASK_SHA,
                iron?IRON_FILL_SHA:CRYSTAL_FILL_SHA,digest(mineId,b.cells,metadata.append(LEGACY_MASK_SHA).append(iron?IRON_FILL_SHA:CRYSTAL_FILL_SHA).toString()));
        return new Plan(manifest,b.cells);
    }

    private static void guard(Brush b,int x,int z,String rock,String glass){
        // Full-height solid/transparent blocks, not shape-dependent wall posts.
        b.set(x,65,z,rock);b.set(x,66,z,glass);
    }
    private static void common(Brush b,String rock,String deck,String wall){
        // Same physical playable bounds; rock reserves all non-ore cells under the deck.
        for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));
            b.set(x,52,z,"minecraft:bedrock");
            if(ring>8){
                b.set(x,53,z,rock,63);
                // One darker extraction rim, lighter work deck; larger readable surfaces.
                b.set(x,64,z,ring==9?"minecraft:polished_deepslate":deck);
            }
            if(ring==14)guard(b,x,z,rock,wall);
        }
        // ORIGINAL central ladders and their full rear solid support are unchanged.
        for(int y=53;y<=64;y++){
            b.set(0,y,-8,"minecraft:ladder[facing=south]");
            b.set(0,y,8,"minecraft:ladder[facing=north]");
        }
        // Solid anchored scenic foundations beyond the playable boundary. Never move its boundary.
        for(int x=-20;x<=20;x++)for(int z=-20;z<=20;z++)
            if(Math.max(Math.abs(x),Math.abs(z))>14)b.set(x,58,z,rock,64);
    }
    private static void rampCell(Brush b,int x,int feet2,int z,String full,String slab){
        int top=Math.floorDiv(feet2,2);
        if((feet2&1)==0){b.set(x,top-1,z,full);b.set(x,top,z,AIR,68);}
        else {b.set(x,top,z,slab);b.set(x,top+1,z,AIR,68);}
    }
    private static void galleryCell(Brush b,int x,int floor,int z,String tread,String roof){
        b.set(x,floor,z,tread);
        b.set(x,floor+1,z,AIR,floor+3);b.set(x,floor+4,z,roof);
    }
    private static Hatch hatch(Brush b,int x,int z,int floor,String facing,String support){
        int sx=x,sz=z;
        switch(facing){case "east"->sx--;case "west"->sx++;case "north"->sz++;case "south"->sz--;default->throw new IllegalArgumentException("facing");}
        for(int y=floor+1;y<=64;y++){
            b.set(sx,y,sz,support);b.set(x,y,z,"minecraft:ladder[facing="+facing+"]");
        }
        b.set(x,65,z,AIR);b.set(x,66,z,AIR);b.set(x,67,z,AIR);
        return new Hatch(new Foot(x,2*(floor+1),z),new Foot(x,130,z),facing);
    }
    private static void ironScenery(Brush b){
        // Unequal benches, open south entrance and broken stratification. No tall rectangular
        // facade repeated on both sides: each cut is rooted in the original solid foundation.
        for(int side:new int[]{-1,1})for(int z=-19;z<=17;z++){
            int inner=15+(z>7?2:0)+(side>0&&z>=-3&&z<=3?1:0);
            int grade=70+Math.floorMod(z*7+side*13,5)+(z<0?3:0)+(side<0?1:0);
            if(z>=10)grade-=3;
            for(int ring=inner;ring<=19;ring++){
                int high=grade+(ring-inner)*2+(side<0?(ring-inner)/2:0);
                for(int y=65;y<=high;y++){
                    int vein=Math.floorMod(y+Math.floorDiv(z+side*ring,4),8);
                    String material=vein<=1?"minecraft:tuff":vein==6?"minecraft:andesite":IRON_BASE;
                    if(ring==inner&&y>=68&&y<=71&&Math.floorMod(z-3,13)<=1)material="minecraft:raw_iron_block";
                    b.set(side*ring,y,z,material);
                }
                // Small moss pocket on exposed upper rock, never on a player's route.
                if(ring>=17&&z>=9&&z<=12)b.set(side*ring,high,z,"minecraft:moss_block");
            }
        }
        // One grounded crane over the northern face, not a detached oversized prop.
        for(int x:new int[]{-15,15}){
            b.box(x-1,65,-10,x+1,67,-8,"minecraft:polished_andesite");
            b.box(x,68,-10,x+1,76,-9,"minecraft:polished_deepslate");
            b.box(x-1,76,-10,x+1,78,-8,"minecraft:cut_copper");
        }
        for(int x=-15;x<=15;x++){
            for(int z:new int[]{-10,-8})b.set(x,77,z,"minecraft:polished_deepslate");
            if(Math.floorMod(x,5)==0)b.box(x,77,-10,x,78,-8,"minecraft:cut_copper");
        }
        b.box(-1,76,-10,1,77,-8,"minecraft:iron_block");
        b.set(0,71,-9,"minecraft:chain[axis=y,waterlogged=false]",75);
        b.set(0,70,-9,"minecraft:raw_iron_block");b.set(1,76,-9,AMBER);
    }
    private static void crystalScenery(Brush b){
        // Lopsided, open geode at the entry; dark basalt shell split by calcite bands.
        for(int x=-20;x<=20;x++)for(int z=-20;z<=20;z++){
            double radius=Math.sqrt(x*x+(z+1)*(z+1));
            if(radius<14.8||radius>20||Math.max(Math.abs(x),Math.abs(z))<=14)continue;
            int top=69+(int)Math.round(Math.max(0,20-radius)*2)+Math.floorMod(x-z*3,4)+(z<0?3:0);
            if(z>7)top-=4;
            for(int y=65;y<=top;y++){
                int seam=Math.floorMod(y+Math.floorDiv(x-z,3),8);
                b.set(x,y,z,seam<=1?"minecraft:calcite":CRYSTAL_BASE);
            }
            if(z<-4&&Math.floorMod(x+z*2,11)<=2)b.set(x,top,z,"minecraft:amethyst_block");
        }
        // A partial mineral hood above the back face. Successive bands meet physically
        // (height changes by <=1). South half is open; no low roof over an approach.
        for(int z=-18;z<=-11;z++){
            int width=12-(z+18)/2;
            for(int x=-width;x<=width;x++){
                int top=78+(z+18)/2+Math.max(0,6-Math.abs(x)/2);
                if(z==-18)b.set(x,65,z,CRYSTAL_BASE,top);
                else b.set(x,top-2,z,CRYSTAL_BASE,top);
                b.set(x,top-2,z,"minecraft:calcite");
                if(z==-11||Math.abs(x)==width)b.set(x,top,z,"minecraft:calcite");
            }
        }
        // One rooted geode cluster, three unequal leaning facets joined at the foot.
        b.box(-7,65,-19,7,66,-15,"minecraft:calcite");
        prism(b,0,-17,90,3,2);
        prism(b,-4,-17,81,2,-3);
        prism(b,4,-17,78,2,3);
        for(int x:new int[]{-13,13})b.set(x,64,-12,PEARL);
    }
    private static void prism(Brush b,int startX,int centerZ,int highest,int radius,int drift){
        int height=highest-65;
        for(int y=65;y<=highest;y++){
            int progress=y-65,cx=startX+progress*drift/Math.max(1,height);
            int r=Math.max(1,radius-progress*radius/(height+1));
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                if(Math.abs(x)+Math.abs(z)<=r+1){
                    String s=y<68&&Math.abs(x)==r?"minecraft:calcite":"minecraft:amethyst_block";
                    b.set(cx+x,y,centerZ+z,s);
                }
        }
    }
    private static void appendFoot(StringBuilder out,Foot f){
        out.append(f.x).append(',').append(f.feet2).append(',').append(f.z).append('\n');
    }
    private static MineLayout.Mine pilotMine(int id){
        if(id!=MineLayout.Mine.IRON.ordinal()&&id!=MineLayout.Mine.CRYSTAL.ordinal())
            throw new IllegalArgumentException("only verified pilots Ferro/Cristal currently");
        return MineLayout.Mine.byId(id);
    }
    /** Historic exact ordered voxel list; independent of artistic structure. */
    public static List<Cell> oreMask(int mineId){
        var m=pilotMine(mineId);var out=new ArrayList<Cell>();
        MineLayout.fillPit(m,0,(x,y,z,state)->out.add(new Cell(x-m.originX(),y,z)));
        return List.copyOf(out);
    }
    /** Historic fill routine, same seed and sequence. Never fills any decorative coordinate. */
    public static void fill(int mineId,int chamberX,long seed,HubLayout.Sink sink){
        var m=pilotMine(mineId);
        MineLayout.fillPit(m,seed,(x,y,z,state)->sink.set(chamberX+x-m.originX(),y,z,state));
    }
    private static String digest(int id,NavigableMap<Cell,String> map,String metadata){
        try{
            var m=MessageDigest.getInstance("SHA-256");m.update(("mineflux-mines-v2-pilot-"+id+"\n"+metadata).getBytes(StandardCharsets.UTF_8));
            for(var e:map.entrySet()){
                var p=e.getKey();m.update((p.x+"\t"+p.y+"\t"+p.z+"\t"+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(m.digest());
        }catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
}
