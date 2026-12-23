package br.com.mineflux.sanctuary;

import br.com.mineflux.MineFlux;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.io.InputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Reconstitui os voxels do laboratório R2; nenhum save é lido durante a análise do asset. */
public final class SanctuaryPlan {
    public static final int BASE_Y=64;
    public static final BlockPos ARRIVAL = new BlockPos(0,65,49);
    public static final BlockPos RETURN_TILE = new BlockPos(0,64,53);
    public static final BlockPos ARENA_STATION = new BlockPos(9,65,-53);
    public static final int MIN_X=-44, MAX_X=44, MIN_Z=-68, MAX_Z=54, MIN_Y=61, MAX_Y=76;
    public static final int EXPECTED_BLOCKS=21218;
    public static final int RUNTIME_BLOCKS=EXPECTED_BLOCKS+1;
    public static final String ASSET_ROOT="/data/mineflux/sanctuary/";
    public record Socket(String id,BlockPos block,BlockPos stand,Direction face){}
    public record Sign(List<String> lines){}
    public record Cell(BlockPos pos,BlockState state,Sign sign){}
    public record Sector(ChunkPos chunk,List<Cell> blocks){}
    private static final class Holder { static final SanctuaryPlan PLAN = load(); }
    public static SanctuaryPlan get(){return Holder.PLAN;}
    private final String fingerprint;
    private final Map<BlockPos,Cell> expected;
    private final Map<BlockPos,Socket> sockets;
    private final List<Sector> sectors;
    private SanctuaryPlan(String digest,Map<BlockPos,Cell> expected,Map<BlockPos,Socket> sockets,List<Sector> sectors){
        fingerprint=digest;this.expected=Map.copyOf(expected);this.sockets=Map.copyOf(sockets);this.sectors=List.copyOf(sectors);
    }
    public String digest(){return fingerprint;}
    public Map<BlockPos,Cell> blocks(){return expected;}
    public List<Sector> sectors(){return sectors;}
    public static Socket socketAt(BlockPos p){return get().sockets.get(p);}
    public static String stationAt(BlockPos p){var s=socketAt(p);return s==null?null:s.id();}
    public static BlockPos stationStand(BlockPos p){var s=socketAt(p);return s==null?null:s.stand();}
    public static Direction stationFace(BlockPos p){var s=socketAt(p);return s==null?null:s.face();}
    public static Collection<Socket> stations(){return get().sockets.values();}
    private static byte[] bytes(String file)throws Exception{
        try(InputStream in=SanctuaryPlan.class.getResourceAsStream(ASSET_ROOT+file)){
            if(in==null)throw new IllegalStateException(file+" missing");return in.readAllBytes();
        }
    }
    private static BlockPos coords(com.google.gson.JsonElement value){
        var a=value.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("position");
        return new BlockPos(a.get(0).getAsInt(),BASE_Y+a.get(1).getAsInt(),a.get(2).getAsInt());
    }
    public static boolean inside(BlockPos p){
        return p.getX()>=MIN_X && p.getX()<=MAX_X && p.getY()>=MIN_Y && p.getY()<=MAX_Y && p.getZ()>=MIN_Z && p.getZ()<=MAX_Z;
    }
    private static SanctuaryPlan load(){
        try{
            byte[] vox=bytes("voxels.tsv"),meta=bytes("layout.json");
            var digest=MessageDigest.getInstance("SHA-256");
            digest.update("mineflux-sanctuary-r2-runtime-v2:arena=9,65,-53,polished_deepslate".getBytes(StandardCharsets.UTF_8));digest.update(vox);digest.update(meta);
            String fingerprint=HexFormat.of().formatHex(digest.digest());
            JsonObject doc=JsonParser.parseString(new String(meta,StandardCharsets.UTF_8)).getAsJsonObject();
            if(doc.get("allBlocks").getAsInt()!=EXPECTED_BLOCKS)throw new IllegalStateException("layout changed");
            Map<BlockPos,Sign> signs=new HashMap<>();
            for(var e:doc.getAsJsonArray("waysigns")){
                var a=e.getAsJsonObject();var p=coords(a.get("xyz"));var arr=a.getAsJsonArray("lines");
                if(arr.size()!=4)throw new IllegalArgumentException("sign line count");
                var lines=new ArrayList<String>();
                for(var value:arr)lines.add(value.getAsString());
                // Repete o NBT de laboratório final, quatro linhas e seta, sem click events.
                lines.set(3,a.get("arrow").getAsString()+" "+lines.get(3));
                if(signs.put(p,new Sign(List.copyOf(lines)))!=null)throw new IllegalArgumentException("duplicate sign");
            }
            if(signs.size()!=6)throw new IllegalStateException("sign count");
            var raw=new LinkedHashMap<BlockPos,String>();
            for(String line:new String(vox,StandardCharsets.UTF_8).split("\\R")){
                if(line.isBlank())continue;String[] parts=line.split("\\t",-1);if(parts.length!=4)throw new IllegalArgumentException("row");
                var p=new BlockPos(Integer.parseInt(parts[0]),BASE_Y+Integer.parseInt(parts[1]),Integer.parseInt(parts[2]));
                String id=parts[3];if(!inside(p)||id.contains("copper")||id.contains(":")||raw.put(p,id)!=null)
                    throw new IllegalArgumentException("out-of-bound, copper, namespace or duplicate:"+p);
            }
            if(raw.size()!=EXPECTED_BLOCKS)throw new IllegalStateException("block count");
            // Visual criticism: the old wall-mounted pedestal covered the lower half of the
            // scenario from a normal-height viewer. Insert a single low plinth in validated air.
            if(!raw.containsKey(ARENA_STATION.below())||raw.containsKey(ARENA_STATION.above())
                ||raw.putIfAbsent(ARENA_STATION,"polished_deepslate")!=null)
                throw new IllegalStateException("arena overlay no longer fits");
            if(raw.size()!=RUNTIME_BLOCKS)throw new IllegalStateException("runtime count");
            Map<BlockPos,Cell> expected=new HashMap<>();Map<String,BlockState> palette=new HashMap<>();
            Map<Long,List<Cell>> chunks=new TreeMap<>();
            for(var row:raw.entrySet()){
                var p=row.getKey();String id=row.getValue();
                // As paredes contínuas ligam os braços entre si; estado determinado do próprio layout,
                // sem depender de vizinho atualmente carregado ou de update em cascata.
                if(id.equals("polished_blackstone_wall")){
                    var props=new ArrayList<String>();
                    for(Direction d:new Direction[]{Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST})
                        props.add(d.getName()+"="+(id.equals(raw.get(p.relative(d)))?"low":"none"));
                    id += "[up=true,"+String.join(",",props)+"]";
                }else if(id.endsWith("azalea_leaves")) id+="[distance=1,persistent=true,waterlogged=false]";
                else if(id.endsWith("_slab"))id+="[type=bottom,waterlogged=false]";
                var state=palette.get(id);
                if(state==null){
                    state=BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),"minecraft:"+id,false).blockState();
                    palette.put(id,state);
                }
                if(state.isAir()||!state.getFluidState().isEmpty()||state.hasBlockEntity()!=signs.containsKey(p))
                    throw new IllegalArgumentException("unexpected fluid/tile "+id);
                var cell=new Cell(p,state,signs.get(p));expected.put(p,cell);
                chunks.computeIfAbsent(new ChunkPos(p).toLong(),ignored->new ArrayList<>()).add(cell);
            }
            if(!expected.keySet().containsAll(signs.keySet()))throw new IllegalStateException("missing sign");
            Map<BlockPos,Socket> sockets=new HashMap<>();
            for(var group:doc.getAsJsonObject("sockets").entrySet()){
                for(var e:group.getValue().getAsJsonObject().entrySet()){
                    var a=e.getValue().getAsJsonObject();var p=coords(a.get("block"));var stand=coords(a.get("stand"));
                    var direction=Direction.byName(a.get("face").getAsString());
                    if(direction==null||!expected.containsKey(p)||!expected.containsKey(stand.below())
                            ||expected.containsKey(stand)||expected.containsKey(stand.above())
                            ||sockets.put(p,new Socket(group.getKey()+"/"+e.getKey(),p,stand,direction))!=null)
                        throw new IllegalStateException("invalid socket "+p);
                }
            }
            if(sockets.size()!=24)throw new IllegalStateException("socket count "+sockets.size());
            sockets.put(ARENA_STATION,new Socket("arena",ARENA_STATION,new BlockPos(8,65,-53),Direction.WEST));
            sockets.put(RETURN_TILE,new Socket("leave",RETURN_TILE,new BlockPos(0,65,52),Direction.UP));
            if(!expected.containsKey(ARRIVAL.below())||expected.containsKey(ARRIVAL)||expected.containsKey(ARRIVAL.above()))
                throw new IllegalStateException("arrival unsafe");
            ArrayList<Sector> sectors=new ArrayList<>();
            // Inspect every column of the containing rectangle, not only the non-air data.
            for(int x=MIN_X>>4;x<=MAX_X>>4;x++)for(int z=MIN_Z>>4;z<=MAX_Z>>4;z++){
                ChunkPos c=new ChunkPos(x,z);var cells=chunks.getOrDefault(c.toLong(),List.of());
                sectors.add(new Sector(c,cells.stream().sorted(Comparator.comparingInt((Cell a)->a.pos().getY())
                        .thenComparingInt(a->a.pos().getZ()).thenComparingInt(a->a.pos().getX())).toList()));
            }
            return new SanctuaryPlan(fingerprint,expected,sockets,sectors);
        }catch(Exception e){throw new IllegalStateException("Invalid packaged sanctuary R2",e);}
    }
}
