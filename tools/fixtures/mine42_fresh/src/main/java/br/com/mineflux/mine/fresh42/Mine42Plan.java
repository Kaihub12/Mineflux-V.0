package br.com.mineflux.mine.fresh42;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.mapdraft.*;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Parse every state, validate footprint and historical mask before requesting chunks. */
public final class Mine42Plan {
    private static final List<String> DIGESTS=List.of("ed543d543ece0c457bb0e2ecf1750741971c6f2411d9c68e5de2205d3b979617",
    "d4a9058072897f7a5612797ebdc3996e4a5226a1d275d12ffafd7857c08b26be",
"04393e5e7c402b4acfee7a2d304e1332905b9d6e98363366d3a12011bc85630e",
"cd00e1c9129c062d26f23caa7c650e13712d9c79f317836ac45bd47e51bc2251",
"dbfb1beb3821e8e0c0332e8307595ca6e3829cedbf1f04c0296cecbabd12938a",
"8db23dc9cd2a3b0a59d216a4f4c18e59c998b81a373757ae29c4e619b86658c9",
"a642bdf1d4eb29d09707a9d3796ef8deb20b6f776bd605e06d5c84a23b2e2cc7",
"c9df757a37b6e8e42f2f2faa690cd5355b740c4f7b47d07723387943dcb114e2");
    public static String digest(int mine){
        if(mine<0||mine>=8) throw new IllegalArgumentException("mine ordinal");
        return DIGESTS.get(mine);
    }
    public static MinePilotLayout.Plan geometry(int mine){
        digest(mine);
        var plan=mine<2?MinePilotLayout.build(mine):mine<4?MineExpansionLayout.build(mine):mine<6?MineDepthsDraftLayout.build(mine):MineCelestialCircuitDraft.build(mine);
        var manifest=plan.manifest();
        if(!digest(mine).equals(manifest.digest())||manifest.mineId()!=mine||manifest.oreCount()!=3444
                ||!manifest.legacyMaskFingerprint().equals(MinePilotLayout.LEGACY_MASK_SHA))throw new IllegalStateException("geometry identity/mask");
        return plan;
    }
    public static Set<BlockPos> canonicalMask(int mine,int center){
        digest(mine);var m=MineLayout.Mine.byId(mine);var result=new HashSet<BlockPos>();
        for(int x=-MineLayout.PIT;x<=MineLayout.PIT;x++)for(int z=-MineLayout.PIT;z<=MineLayout.PIT;z++)
            for(int y=MineLayout.FLOOR-MineLayout.DEPTH+1;y<=MineLayout.FLOOR;y++)
                if(MineLayout.isMineable(m,x+m.originX(),y,z))result.add(new BlockPos(center+x,y,z));
        if(result.size()!=3444)throw new IllegalStateException("legacy mask changed");
        return Set.copyOf(result);
    }
    public static void fill(int mine,int center,long seed,br.com.mineflux.core.HubLayout.Sink sink){
        digest(mine);var m=MineLayout.Mine.byId(mine);
        MineLayout.fillPit(m,seed,(x,y,z,s)->sink.set(x-m.originX()+center,y,z,s));
    }
    /** Refill planning only: caller must hold same explicit READY lease, freeze both players,
     * validate cycle and collision, and retain original static witness. Does not authorize writes. */
    public static Map<BlockPos,BlockState> refill(Mine42Lease lease,long worldSeed,int cycle){
        var out=new java.util.HashMap<BlockPos,BlockState>();
        if(!lease.digest().equals(digest(lease.mineId())))throw new IllegalArgumentException("lease digest");
        fill(lease.mineId(),lease.chamberX(),lease.seed(worldSeed,cycle),(x,y,z,s)->{
            var p=new BlockPos(x,y,z);var m=MineLayout.Mine.byId(lease.mineId());
            if(!MineLayout.isMineable(m,x-lease.chamberX()+m.originX(),y,z)||!m.generates(s)||out.put(p,parse(s))!=null)
                throw new IllegalStateException("refill mask/palette changed");
        });
        if(!out.keySet().equals(canonicalMask(lease.mineId(),lease.chamberX())))throw new IllegalStateException("refill mask changed");
        return Map.copyOf(out);
    }
    public record Cell(BlockPos pos,BlockState state,boolean ore){}
    public record Sector(ChunkPos chunk,List<Cell> cells,int nonAir){public Sector{cells=List.copyOf(cells);}}
    private final Mine42Lease lease;
    private final MinePilotLayout.Manifest manifest;
    private final List<Sector> sectors;
    private final Map<BlockPos,BlockState> ore;
    private Mine42Plan(Mine42Lease l,MinePilotLayout.Manifest m,List<Sector> s,Map<BlockPos,BlockState> o){
        lease=l;manifest=m;sectors=List.copyOf(s);ore=Map.copyOf(o);
    }
    public Mine42Lease lease(){return lease;}
    public MinePilotLayout.Manifest manifest(){return manifest;}
    public List<Sector> sectors(){return sectors;}
    public Map<BlockPos,BlockState> ore(){return ore;}
    public boolean mineable(BlockPos pos){
        return pos!=null&&ore.containsKey(pos)&&MineLayout.isMineable(MineLayout.Mine.byId(lease.mineId()),
            pos.getX()-lease.chamberX()+MineLayout.Mine.byId(lease.mineId()).originX(),pos.getY(),pos.getZ());
    }
    static Mine42Plan compile(ServerLevel level,Mine42Lease l){
        if(!level.dimension().equals(Mine42Lease.LEVEL)||!level.getServer().isSameThread())throw new IllegalArgumentException("dimension/thread");
        var p=geometry(l.mineId());var m=p.manifest();
        if(!l.digest().equals(m.digest())||!m.digest().equals(digest(l.mineId()))
                ||m.oreCount()!=3444||!m.legacyMaskFingerprint().equals(MinePilotLayout.LEGACY_MASK_SHA))
            throw new IllegalStateException("unexpected pilot manifest");
        int x=l.chamberX();
        var palette=new HashMap<String,BlockState>();var cells=new HashMap<BlockPos,Cell>();var ore=new LinkedHashMap<BlockPos,BlockState>();
        p.emitStatic(x,(px,y,z,s)->{if(!s.startsWith("minecraft:"))throw new IllegalArgumentException("non-vanilla decoration");
            add(level,l,cells,palette,px,y,z,s,false);});
        fill(l.mineId(),x,l.seed(level.getSeed(),0),(px,y,z,s)->{
            var c=add(level,l,cells,palette,px,y,z,s,true);
            if(c.state().isAir()||ore.put(c.pos(),c.state())!=null)throw new IllegalArgumentException("invalid ore");});
        var historical=canonicalMask(l.mineId(),x);
        if(ore.size()!=3444||!ore.keySet().equals(historical))throw new IllegalStateException("historical mask changed");
        var groups=new TreeMap<Long,List<Cell>>();var chunks=new LinkedHashMap<Long,ChunkPos>();
        for(int cx=Math.floorDiv(x-20,16);cx<=Math.floorDiv(x+20,16);cx++)for(int cz=-2;cz<=1;cz++){
            var ch=new ChunkPos(cx,cz);groups.put(ch.toLong(),new ArrayList<>());chunks.put(ch.toLong(),ch);}
        for(var c:cells.values()){
            var group=groups.get(new ChunkPos(c.pos()).toLong());if(group==null)throw new IllegalArgumentException("outside footprint");group.add(c);}
        var sectors=new ArrayList<Sector>();
        for(var e:groups.entrySet()){
            var list=e.getValue();list.sort(Comparator.comparingInt((Cell a)->a.pos.getY()).thenComparingInt(a->a.pos.getZ()).thenComparingInt(a->a.pos.getX()));
            sectors.add(new Sector(chunks.get(e.getKey()),list,(int)list.stream().filter(c->!c.state.isAir()).count()));}
        return new Mine42Plan(l,m,sectors,ore);
    }
    private static Cell add(ServerLevel level,Mine42Lease l,Map<BlockPos,Cell> cells,Map<String,BlockState> palette,int x,int y,int z,String text,boolean ore){
        var p=new BlockPos(x,y,z);var m=MineLayout.Mine.byId(l.mineId());
        boolean inMask=MineLayout.isMineable(m,x-l.chamberX()+m.originX(),y,z);
        if(Math.abs(x-l.chamberX())>20||Math.abs(z)>20||y<52||y>101||!level.isInWorldBounds(p)
                ||!level.getWorldBorder().isWithinBounds(p)||inMask!=ore)throw new IllegalArgumentException("outside footprint/mask "+p);
        BlockState s=palette.computeIfAbsent(text,Mine42Plan::parse);
        if(s.hasBlockEntity()||!s.getFluidState().isEmpty())throw new IllegalArgumentException("unsupported state "+text);
        var c=new Cell(p,s,ore);if(cells.put(p,c)!=null)throw new IllegalArgumentException("duplicate cell "+p);return c;
    }
    static BlockState parse(String text){
        try{return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),text,false).blockState();}
        catch(CommandSyntaxException ex){throw new IllegalArgumentException("unregistered state "+text,ex);}
    }
}
