package br.com.mineflux.core.mapdraft;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import static br.com.mineflux.core.mapdraft.MinePilotLayout.*;

/**
 * Pure, unactivated Cosmic/Flux draft. Separate from the two verified pilots:
 * no server IO, dimension, rewards, network, admission or legacy writes.
 * The historical ordered ore mask and RNG remain owned by MineLayout.
 */
public final class MineCelestialCircuitDraft {
    private static final String AIR="minecraft:air", BEDROCK="minecraft:bedrock";
    private static final String COSMIC_FILL_SHA="6899be142d90e0d3a1771d8d2af14b974ec22848eb24879d59e30e8f627b9206",FLUX_FILL_SHA="acc5edf3f45a065af1dedd5e36e34502089e3a375f449854ce028d7cdd6a882e";
    private static String v(String block){return "minecraft:"+block;}
    private MineCelestialCircuitDraft(){}

    private static MineLayout.Mine mine(int id) {
        if(id!=6 && id!=7)throw new IllegalArgumentException("Cosmic/Flux draft only");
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
                b.column(x,53,z,63,rock);b.set(x,64,z,ring==9?guard:tread);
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

    public static Plan build(int id) {
        var m=mine(id); var b=new Brush(m); boolean cosmos=id==6;
        int side=cosmos?1:-1, length=cosmos?9:8, end=3+length, lower=130-2*length, floor=lower/2-1;
        String base=v(cosmos?"end_stone":"andesite"), tread=v(cosmos?"end_stone_bricks":"polished_andesite"),
                slab=v(cosmos?"end_stone_brick_slab[type=bottom,waterlogged=false]":"polished_andesite_slab[type=bottom,waterlogged=false]"),
                guard=v(cosmos?"smooth_basalt":"dark_prismarine"), glass=v(cosmos?"white_stained_glass":"light_gray_stained_glass"),
                light=v(cosmos?"pearlescent_froglight":"sea_lantern"), accent=v(cosmos?"purpur_block":"waxed_weathered_cut_copper");
        common(b,base,tread,guard,glass);
        // Switchback on the south shoulder, not inside the historic 17x17 ore mask.
        // Keep the lower flight on z10/11 (rather than 9/10), leaving continuous
        // barrier at z9 and the old z9 rescue. The return does not use the ore face.
        var descent=new ArrayList<Foot>();
        for(int d=0;d<=length;d++) {
            int x=side*(3+d), h=130-d;
            for(int z:new int[]{13,14})rampCell(b,x,h,z,tread,slab);
            descent.add(new Foot(x,h,13));
        }
        for(int i=end;i<=end+1;i++)for(int z=10;z<=14;z++)rampCell(b,side*i,130-length,z,tread,slab);
        descent.add(new Foot(side*end,130-length,12));
        descent.add(new Foot(side*end,130-length,11));
        for(int d=1;d<=length;d++){
            int x=side*(end-d),h=130-length-d;
            for(int z:new int[]{10,11})rampCell(b,x,h,z,tread,slab);
            descent.add(new Foot(x,h,11));
        }
        // TWO-BLOCK SOLID/GUARDED edges. Known hatch mouths and first ramp entry are the only openings.
        // Divider is a stone spine with a high wing; lower lip is sheltered under a walkable cap.
        for(int i=3;i<end;i++)b.guard(side*i,12,guard,glass);
        for(int i=3;i<=end+1;i++){
            b.guard(side*i,9,guard,glass); b.guard(side*i,15,guard,glass);
        }
        for(int z=9;z<=15;z++) b.guard(side*(end+2),z,guard,glass);
        for(int z:new int[]{10,11}){
            b.set(side*3,64,z,tread); b.guard(side*3,z,guard,glass);
        }
        // The side lane may also be entered through z14 from the arrival court.
        b.column(side*2,65,14,67,AIR);b.guard(side*2,15,guard,glass);
        // Behind the small portal opening, close outer rim before scenic ground can be reached.
        b.guard(side,14,guard,glass);
        int g0=cosmos?-11:-2,g1=cosmos?2:11;
        var faces=new ArrayList<Foot>();
        for(int x=g0;x<=g1;x++)for(int z=9;z<=11;z++){
            if(x==0&&z==9)continue; // permanent backing of vanilla historical pit ladder
            String floorState=(z==11&&(x==g0+2||x==g1-1))?light:tread;
            galleryCell(b,x,floor,z,floorState,cosmos?base:guard);
            if(z==9&&x!=0&&Math.abs(x)<=8)faces.add(new Foot(x,lower,z));
        }
        int xmin=cosmos?-11:9,xmax=cosmos?-9:11, loZ=cosmos?3:-2;
        for(int x=xmin;x<=xmax;x++)for(int z=loZ;z<=8;z++){
            // Real bifurcation: one route either side of the return-channel spine, not a painted buff.
            if(!cosmos&&x==10&&z>=1&&z<=3)continue;
            String floorState=(x==(cosmos?-11:11)&&(z==loZ||z==6))?light:tread;
            galleryCell(b,x,floor,z,floorState,base);
            if(Math.abs(x)==9)faces.add(new Foot(x,lower,z));
        }
        // The low stage has its own landmark at eye level, not just a colour change on its floor.
        // These positions replace the existing outside wall and ceiling only. No new aisle obstacles.
        if(cosmos){
            for(int z=3;z<=8;z++){
                b.set(-12,floor+2,z,v("smooth_basalt"));
                if(z==3||z==6||z==8){
                    b.set(-12,floor+1,z,v("purpur_block")); b.set(-12,floor+3,z,v("end_stone_bricks"));
                    for(int x=-11;x<=-9;x++)b.set(x,floor+4,z,v("end_stone_bricks"));
                }
            }
            // Discrete alignment band on the gallery's south retaining wall faces the ore.
            for(int x=-10;x<=1;x++)b.set(x,floor+2,12,(x==-7||x==-2)?light:v("smooth_basalt"));
        }else{
            // The fork uses a real static spine; the patina stripe follows the lower return around the elbow.
            for(int z=-2;z<=8;z++)b.set(12,floor+2,z,z==-1||z==6?light:v("waxed_weathered_cut_copper"));
            for(int x=-1;x<=10;x++)b.set(x,floor+2,12,x<=2?v("waxed_exposed_cut_copper"):v("waxed_weathered_cut_copper"));
            for(int z=1;z<=3;z++){
                b.set(10,floor+2,z,v("waxed_oxidized_cut_copper"));b.set(10,floor+3,z,v("dark_prismarine"));
            }
        }
        Foot quick=new Foot(-side*5,130,9), lowerEntry=new Foot(side*2,lower,11);
        var hatches=new ArrayList<Hatch>();
        if(cosmos){
            hatches.add(hatch(b,-8,11,floor,"north",base));hatches.add(hatch(b,-3,11,floor,"north",base));
            observatory(b);
        }else{
            hatches.add(hatch(b,3,11,floor,"north",base));hatches.add(hatch(b,11,10,floor,"west",base));
            returnCircuit(b);
        }
        b.set(quick.x(),64,quick.z(),light);
        for(var h:hatches)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int x=h.top().x()+d[0], z=h.top().z()+d[1];
            if(x==h.approach().x()&&z==h.approach().z())b.set(x,64,z,light);else b.guard(x,z,guard,glass);
        }
        // Small inset of the same material as the focal marks the route from the court.
        // Keep both spawn positions, exits, rescue candidates and old ladder projections clear.
        for(int x=-1;x<=1;x++)b.set(x,64,12,guard);
        b.set(side*2,64,12,accent); b.set(-side*2,64,12,accent);
        b.set(side*2,64,13,light);
        var exits=new ArrayList<Foot>(); var rims=new ArrayList<Foot>();
        for(int x=-1;x<=1;x++){exits.add(new Foot(x,130,12));for(int z:new int[]{-9,9})rims.add(new Foot(x,130,z));}
        var mask=oreMask(id);
        if(mask.size()!=3444||!mask.equals(MinePilotLayout.oreMask(0)))throw new IllegalStateException("historical mask changed");
        var spawn=new Foot(0,130,10); var peer=new Foot(2,130,10);
        String sampling=cosmos?COSMIC_FILL_SHA:FLUX_FILL_SHA;
        var meta=new StringBuilder("bounds=-20,20,52,101,-20,20;authorized=-15,15,45,89,-15,15\n");
        for(var f:List.of(spawn,peer,quick,lowerEntry))append(meta,f);
        for(var group:List.of(exits,descent,faces,rims)){meta.append("group\n");for(var f:group)append(meta,f);}
        for(var h:hatches){append(meta,h.base());append(meta,h.top());append(meta,h.approach());meta.append(h.facing()).append('\n');}
        for(var c:mask)meta.append(c.x()).append(',').append(c.y()).append(',').append(c.z()).append('\n');
        var sha=hash(id,b.cells,meta.append(LEGACY_MASK_SHA).append(sampling).toString());
        return new Plan(new Manifest(id,new Limits(-20,20,52,101,-20,20),new Limits(-15,15,45,89,-15,15),
                spawn,peer,exits,quick,descent,lowerEntry,faces,hatches,rims,mask.size(),LEGACY_MASK_SHA,sampling,sha),b.cells);
    }
    private static void append(StringBuilder out,Foot f){out.append(f.x()).append(',').append(f.feet2()).append(',').append(f.z()).append('\n');}
    private static String hash(int id,NavigableMap<Cell,String> map,String meta){
        try{var m=MessageDigest.getInstance("SHA-256");m.update(("mineflux-mines-v2-draft-"+id+"\n"+meta).getBytes(StandardCharsets.UTF_8));
            for(var e:map.entrySet()){var c=e.getKey();m.update((c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+e.getValue()+"\n").getBytes(StandardCharsets.UTF_8));}
            return HexFormat.of().formatHex(m.digest());
        }catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }

    /** A grounded crescent auditorium with one corbelled observatory opening.
     * Negative space in the stone is the focus; no suspended stars or particle cloud.
     */
    private static void observatory(Brush b) {
        String shell=v("end_stone"),cut=v("end_stone_bricks"),lip=v("purpur_block"),dark=v("smooth_basalt"),pearl=v("pearlescent_froglight");
        for(int x=-19;x<=19;x++)for(int z=-19;z<=9;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));if(ring<15)continue;
            // A rising arc, offset west: open south, low east rim, stepped banks at the back.
            double radial=Math.hypot((x+2)*.83,z+1);int tier=Math.min(4,Math.max(0,(int)((radial-12.5)/1.8)));
            int swell=z<-10?2:x<0?1:0; int top=65+tier+swell+(x<0&&z<0?1:0);
            b.column(x,65,z,top-1,shell);b.set(x,top,z,tier>=3&&z<=-15?cut:shell);
        }
        // Asymmetric stepped piers converge in a short supported lintel. A sky aperture remains clear.
        for(int z=-18;z<=-16;z++) {
            int cx=-3;
            for(int y=65;y<=83;y++){
                int rise=y-65, outer=rise<6?9:rise<13?8:rise<=16?7:6;
                int inner=rise<5?5:rise<12?5:rise<14?4:rise<16?3:rise<17?2:0;
                for(int dx=-outer;dx<=outer;dx++) {
                    if(inner>0&&Math.abs(dx)<inner){b.set(cx+dx,y,z,AIR);continue;}
                    String s=(z==-16&&Math.abs(dx)==inner&&inner>0)?lip:rise<=3?dark:cut;
                    b.set(cx+dx,y,z,s);
                }
            }
        }
        // At the center of the solid cap, two low lights define the crest, not a floating ornament.
        b.set(-3,82,-16,pearl);b.set(-3,83,-16,lip);
        for(int x:new int[]{-10,4})b.set(x,68,-16,pearl);
    }
    /** A low L-shaped return conduit. Weathered copper changes patina with distance,
     * not randomly. Supports land on masonry and the return channel can be traced to its source.
     */
    private static void returnCircuit(Brush b) {
        String base=v("andesite"),cut=v("polished_andesite"),rim=v("dark_prismarine"),light=v("sea_lantern");
        String[] seam={v("waxed_cut_copper"),v("waxed_exposed_cut_copper"),v("waxed_weathered_cut_copper"),v("waxed_oxidized_cut_copper")};
        // Retaining terraces and a layered, broad east intake; open south-west court.
        for(int x=-19;x<=19;x++)for(int z=-19;z<=7;z++){
            int r=Math.max(Math.abs(x),Math.abs(z));if(r<15)continue;
            int top=65+(r-15)+(x>6?1:0)+(z<-15?1:0);
            b.column(x,65,z,top-1,base);b.set(x,top,z,cut);
        }
        // Rear bridge-circuit: distinguish paired horizontal conduits and leave open bays below.
        for(int x=-14;x<=16;x++){
            int n=x+14; boolean pier=n%7<=1||x>=14;
            for(int z=-18;z<=-16;z++){
                if(pier)b.column(x,65,z,75,cut);
                b.set(x,75,z,rim);b.set(x,76,z,z==-16?seam[Math.min(3,n/8)]:rim);
                b.set(x,77,z,cut);
            }
            if(n%7==0)b.set(x,74,-16,light);
        }
        for(int z=-15;z<=5;z++){
            boolean pier=(z+15)%6<=1||z>=3;
            for(int x=15;x<=17;x++){
                if(pier)b.column(x,65,z,75,cut);
                b.set(x,75,z,rim);b.set(x,76,z,x==15?seam[3]:rim);b.set(x,77,z,cut);
            }
            if((z+15)%6==0)b.set(15,74,z,light);
        }
        // Copper-clad, asymmetrically stepped inlet on east; no apparent working machinery.
        for(int x=15;x<=18;x++)for(int z=2;z<=7;z++){
            int cap=78+(x>=16&&z>=3&&z<=6?2:0)+(x==17&&z>=4&&z<=5?1:0);
            b.column(x,65,z,cap-2,cut);b.set(x,cap-1,z,seam[3]);b.set(x,cap,z,rim);
        }
        for(int z:new int[]{3,6})b.set(15,72,z,light);
    }
}
