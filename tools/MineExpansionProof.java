import br.com.mineflux.core.*;
import br.com.mineflux.core.mapdraft.*;
import static br.com.mineflux.core.mapdraft.MinePilotLayout.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.io.*;

public final class MineExpansionProof {
    private static final long[] SEEDS={0,1,-1,0x2317_1abe_ff00_1001L,Long.MIN_VALUE,Long.MAX_VALUE,9123846234819L};
    // Independent copy of the historic enum entries at e793388e (not the draft).
    private static final String[][] TYPES={{"blackstone","basalt","magma_block","deepslate_gold_ore","deepslate_diamond_ore","deepslate_emerald_ore"},
        {"packed_ice","blue_ice","deepslate_lapis_ore","deepslate_diamond_ore","emerald_ore"}};
    private static final int[][] WEIGHTS={{42,21,10,14,8,5},{35,25,20,14,6}};
    private static final long[] COSTS={2500,12000};private static final int[] RESET={420,480};
    private static final String[] VERIFIED_PILOTS={"ed543d543ece0c457bb0e2ecf1750741971c6f2411d9c68e5de2205d3b979617",
        "d4a9058072897f7a5612797ebdc3996e4a5226a1d275d12ffafd7857c08b26be"};
    record Ore(int x,int y,int z,String state){}
    static long checks=0;
    static void require(boolean yes,String message){checks++;if(!yes)throw new AssertionError(message);}
    static List<Ore> independent(int id,long seed) {
        var random=new Random(seed*31+id);var list=new ArrayList<Ore>();
        for(int y=53;y<=64;y++)for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
            if(x==0&&Math.abs(z)==8)continue;
            int r=random.nextInt(100),i=0;while((r-=WEIGHTS[id-2][i])>=0)i++;
            list.add(new Ore(x,y,z,"minecraft:"+TYPES[id-2][i]));
        }return list;
    }
    static List<Ore> historical(int id,long seed) {
        var m=MineLayout.Mine.byId(id);var out=new ArrayList<Ore>();
        MineLayout.fillPit(m,seed,(x,y,z,s)->out.add(new Ore(x-m.originX(),y,z,s)));return out;
    }
    static String sampling(int id)throws Exception {
        var md=MessageDigest.getInstance("SHA-256");
        for(long seed:SEEDS){
            md.update(("seed="+seed+"\n").getBytes(StandardCharsets.UTF_8));
            var expected=independent(id,seed);var historical=historical(id,seed);var actual=new ArrayList<Ore>();
            MineExpansionLayout.fill(id,1280,seed,(x,y,z,s)->actual.add(new Ore(x-1280,y,z,s)));
            require(expected.size()==3444&&expected.size()==actual.size()&&historical.size()==actual.size(),"count");
            for(int i=0;i<expected.size();i++){
                Ore a=expected.get(i);require(a.equals(historical.get(i))&&a.equals(actual.get(i)),"historic RNG/order "+id+" "+seed+" "+i);
                md.update((a.x+"\t"+a.y+"\t"+a.z+"\t"+a.state+"\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        return HexFormat.of().formatHex(md.digest());
    }
    static void point(PrintWriter w,String group,Foot f){w.printf("%s\t%d\t%d\t%d%n",group,f.x(),f.feet2(),f.z());}
    static void export(Path out,int id,Plan p)throws Exception{
        try(var w=new PrintWriter(Files.newBufferedWriter(out.resolve("mine-"+id+"-static.tsv"),StandardCharsets.UTF_8))){
            w.println("x\ty\tz\tstate");for(var e:p.blocks().entrySet()){
                var c=e.getKey();w.printf("%d\t%d\t%d\t%s%n",c.x(),c.y(),c.z(),e.getValue());
            }
        }try(var w=new PrintWriter(Files.newBufferedWriter(out.resolve("mine-"+id+"-ore.tsv"),StandardCharsets.UTF_8))){
            w.println("x\ty\tz\tstate");for(var o:historical(id,9123L))w.printf("%d\t%d\t%d\t%s%n",o.x,o.y,o.z,o.state);
        }try(var w=new PrintWriter(Files.newBufferedWriter(out.resolve("mine-"+id+"-poses.tsv"),StandardCharsets.UTF_8))){
            var m=p.manifest();w.println("group\tx\tfeet2\tz");point(w,"spawn",m.spawn());point(w,"peer",m.peerSpawn());point(w,"quick",m.quickFace());point(w,"lower",m.lowerEntry());
            for(var f:m.exits())point(w,"exit",f);for(var f:m.rimCandidates())point(w,"rim",f);for(var f:m.descent())point(w,"ramp",f);for(var f:m.lowerFaces())point(w,"working_face",f);
            int i=0;for(var h:m.hatches()){point(w,"hatch_base_"+i,h.base());point(w,"hatch_top_"+i,h.top());point(w,"hatch_approach_"+i,h.approach());i++;}
        }try(var w=new PrintWriter(Files.newBufferedWriter(out.resolve("mine-"+id+"-hatches.tsv"),StandardCharsets.UTF_8))){
            w.println("x\tz\tbase_y\ttop_y\tfacing");for(var h:p.manifest().hatches())
                w.printf("%d\t%d\t%d\t%d\t%s%n",h.base().x(),h.base().z(),(int)h.base().y(),(int)h.top().y(),h.facing());
        }
    }
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[0]);Files.createDirectories(out);
        for(int i=0;i<2;i++)require(MinePilotLayout.build(i).manifest().digest().equals(VERIFIED_PILOTS[i]),"old pilot "+i+" digest changed");
        for(int id=2;id<=3;id++){
            var m=MineLayout.Mine.byId(id);require(m.ordinal()==id&&m.unlockCost==COSTS[id-2]&&m.resetSeconds==RESET[id-2],"economy/ordinal");
            String sampling=sampling(id);System.out.println("HISTORICAL_SAMPLE "+id+" "+sampling);
            var p=MineExpansionLayout.build(id);
            require(p.manifest().legacySamplingFingerprint().equals(sampling),"sampling pin");
            require(p.manifest().legacyMaskFingerprint().equals(MinePilotLayout.LEGACY_MASK_SHA),"mask pin");
            require(MineExpansionLayout.oreMask(id).equals(MinePilotLayout.oreMask(0)),"ordered mask exact");
            require(p.equals(MineExpansionLayout.build(id)),"deterministic plan");
            long nonAir=0;var mask=new HashSet<>(MineExpansionLayout.oreMask(id));
            for(var e:p.blocks().entrySet()){
                var c=e.getKey();String s=e.getValue();
                require(Math.abs(c.x())<=20&&Math.abs(c.z())<=20&&c.y()>=52&&c.y()<=101&&!mask.contains(c),"static footprint/ore overlap");
                require(s.startsWith("minecraft:")&&!s.contains("lava")&&!s.contains("waterlogged=true")&&!s.contains("powder_snow")
                        && !s.contains("magma_block")&&!s.equals("minecraft:water")&&!s.contains("chest"),"allowed decorative material "+s);
                if(!s.equals("minecraft:air"))nonAir++;
            }
            export(out,id,p);
            System.out.println("DRAFT "+id+" "+p.manifest().digest()+" static_cells="+p.blocks().size()+" static_nonair="+nonAir+" ore="+mask.size()+" checks="+checks);
        }
        for(int id:new int[]{-1,0,1,4,5,6,7,8})try{MineExpansionLayout.build(id);throw new AssertionError("unexpected id "+id);}catch(IllegalArgumentException ok){checks++;}
        System.out.println("MG_PURE_JAVA_PASS "+checks+"; NOT NeoForge runtime");
    }
}
