package br.com.mineflux.trial.world;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Meridiano Partido. Read-only geometry of the dedicated trial dimension. No save access. */
public final class TrialPlan {
    public static final int MIN_X=0,MAX_X=31,MIN_Z=0,MAX_Z=63,BASE_Y=64,MIN_Y=62,MAX_Y=77;
    public static final BlockPos ENTRY=new BlockPos(15,65,4), EXIT=new BlockPos(15,65,60);
    public static final int EXPECTED_COUNT=6856;
    private static final String RESOURCE="/data/mineflux/trial/voxels.tsv";
    private static final String GEOMETRY_SHA="e0dabe5938683b22babf07917c27fa257004d1b149abc3e8e8034b512fd5ec19";
    private static final Set<String> MATERIALS=Set.of("deepslate_bricks","polished_deepslate","deepslate_tiles",
            "calcite","waxed_weathered_cut_copper","ochre_froglight","polished_blackstone","chiseled_deepslate",
            "waxed_oxidized_cut_copper","pearlescent_froglight","polished_tuff","verdant_froglight");
    /** All server-operated targets are full, flush floor blocks. Approach from z+1 or x+1. */
    private static final Set<BlockPos> ACTIONS=Set.of(floor(15,7),floor(7,16),floor(23,16),floor(15,23),
            floor(7,31),floor(23,31),floor(7,37),floor(23,37),floor(15,41),
            floor(7,49),floor(7,55),floor(23,49),floor(23,55),floor(15,60));
    public record Cell(BlockPos pos,BlockState state){}
    public record Sector(ChunkPos chunk,List<Cell> blocks){}
    private static final class Holder { static final TrialPlan PLAN=load(); }
    private final String hash;
    private final Map<BlockPos,Cell> cells;
    private final List<Sector> sectors;
    private TrialPlan(String hash,Map<BlockPos,Cell> cells,List<Sector> sectors){
        this.hash=hash;this.cells=Map.copyOf(cells);this.sectors=List.copyOf(sectors);
    }
    public static TrialPlan get(){return Holder.PLAN;}
    public String digest(){return hash;}
    public Map<BlockPos,Cell> blocks(){return cells;}
    public List<Sector> sectors(){return sectors;}
    public static Set<BlockPos> actions(){return ACTIONS;}
    public static boolean isAction(BlockPos p,Direction face){return face==Direction.UP&&ACTIONS.contains(p);}
    private static BlockPos floor(int x,int z){return new BlockPos(x,BASE_Y,z);}
    public static boolean inside(BlockPos p){
        return p.getX()>=MIN_X&&p.getX()<=MAX_X&&p.getZ()>=MIN_Z&&p.getZ()<=MAX_Z&&p.getY()>=MIN_Y&&p.getY()<=MAX_Y;
    }
    private static boolean walkable(Map<BlockPos,Cell> cells,BlockPos feet){
        return feet.getY()==BASE_Y+1&&cells.containsKey(feet.below())&&!cells.containsKey(feet)&&!cells.containsKey(feet.above());
    }
    private static TrialPlan load(){
        try{
            byte[] vox;
            try(InputStream in=TrialPlan.class.getResourceAsStream(RESOURCE)){
                if(in==null)throw new IllegalStateException("trial geometry missing");
                vox=in.readAllBytes();
            }
            var sha=MessageDigest.getInstance("SHA-256");
            if(!HexFormat.of().formatHex(sha.digest(vox)).equals(GEOMETRY_SHA))
                throw new IllegalStateException("authored trial geometry fingerprint changed");
            sha.update("mineflux-trial-meridiano-v1:y64:floor-up\n".getBytes(StandardCharsets.UTF_8));
            for(var a:ACTIONS.stream().sorted(Comparator.comparingInt((BlockPos p)->p.getZ()).thenComparingInt(p->p.getX())).toList())
                sha.update((a.getX()+","+a.getY()+","+a.getZ()+"\n").getBytes(StandardCharsets.UTF_8));
            sha.update(vox);String hash=HexFormat.of().formatHex(sha.digest());
            Map<BlockPos,Cell> cells=new HashMap<>();
            Map<String,BlockState> palette=new HashMap<>();
            Map<Long,List<Cell>> chunks=new TreeMap<>();
            for(String line:new String(vox,StandardCharsets.UTF_8).split("\\R")){
                if(line.isBlank())continue;
                String[] p=line.split("\\t",-1);
                if(p.length!=4||!MATERIALS.contains(p[3]))throw new IllegalArgumentException("invalid trial palette/row");
                var pos=new BlockPos(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));
                if(!inside(pos)||cells.containsKey(pos))throw new IllegalArgumentException("invalid/duplicate "+pos);
                var st=palette.get(p[3]);
                if(st==null){
                    st=BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),"minecraft:"+p[3],false).blockState();
                    if(st.isAir()||st.hasBlockEntity()||!st.getFluidState().isEmpty())throw new IllegalArgumentException("unexpected material");
                    palette.put(p[3],st);
                }
                var cell=new Cell(pos,st);cells.put(pos,cell);
                chunks.computeIfAbsent(new ChunkPos(pos).toLong(),ignored->new ArrayList<>()).add(cell);
            }
            if(cells.size()!=EXPECTED_COUNT||!walkable(cells,ENTRY)||!walkable(cells,EXIT))
                throw new IllegalStateException("trial count or unsafe landing");
            for(var a:ACTIONS){
                if(!walkable(cells,a.above())||!walkable(cells,a.offset(0,1,1))||!walkable(cells,a.offset(1,1,0)))
                    throw new IllegalStateException("blocked action "+a);
            }
            List<Sector> sectors=new ArrayList<>();
            for(int cx=MIN_X>>4;cx<=MAX_X>>4;cx++)for(int cz=MIN_Z>>4;cz<=MAX_Z>>4;cz++){
                ChunkPos p=new ChunkPos(cx,cz);
                sectors.add(new Sector(p,chunks.getOrDefault(p.toLong(),List.of()).stream()
                        .sorted(Comparator.comparingInt((Cell c)->c.pos().getY()).thenComparingInt(c->c.pos().getZ()).thenComparingInt(c->c.pos().getX())).toList()));
            }
            if(sectors.size()!=8)throw new IllegalStateException("trial sector count");
            return new TrialPlan(hash,cells,sectors);
        }catch(Exception e){throw new IllegalStateException("Invalid packaged trial layout",e);}
    }
}
