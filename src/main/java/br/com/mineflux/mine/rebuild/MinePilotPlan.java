package br.com.mineflux.mine.rebuild;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.mapdraft.MinePilotLayout;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Parse every state, validate footprint and historical mask before requesting chunks. */
public final class MinePilotPlan {
    private static final String IRON="ed543d543ece0c457bb0e2ecf1750741971c6f2411d9c68e5de2205d3b979617";
    private static final String CRYSTAL="25d5a61ac922559f7156a7f739af74a13e09cbf3368735750ab116c970c0b329";
    public record Cell(BlockPos pos,BlockState state,boolean ore){}
    public record Sector(ChunkPos chunk,List<Cell> cells,int nonAir){public Sector{cells=List.copyOf(cells);}}
    private final MinePilotLease lease;
    private final MinePilotLayout.Manifest manifest;
    private final List<Sector> sectors;
    private final Map<BlockPos,BlockState> ore;
    private MinePilotPlan(MinePilotLease l,MinePilotLayout.Manifest m,List<Sector> s,Map<BlockPos,BlockState> o){
        lease=l;manifest=m;sectors=List.copyOf(s);ore=Map.copyOf(o);
    }
    public MinePilotLease lease(){return lease;}
    public MinePilotLayout.Manifest manifest(){return manifest;}
    public List<Sector> sectors(){return sectors;}
    public Map<BlockPos,BlockState> ore(){return ore;}
    public boolean mineable(BlockPos pos){
        return pos!=null&&ore.containsKey(pos)&&MineLayout.isMineable(MineLayout.Mine.byId(lease.mineId()),
            pos.getX()-lease.chamberX()+MineLayout.Mine.byId(lease.mineId()).originX(),pos.getY(),pos.getZ());
    }
    static MinePilotPlan compile(ServerLevel level,MinePilotLease l){
        if(!level.dimension().equals(MinePilotLease.LEVEL)||!level.getServer().isSameThread())throw new IllegalArgumentException("dimension/thread");
        var p=MinePilotLayout.build(l.mineId());var m=p.manifest();
        if(!l.digest().equals(m.digest())||!m.digest().equals(l.mineId()==0?IRON:CRYSTAL)
                ||m.oreCount()!=3444||!m.legacyMaskFingerprint().equals(MinePilotLayout.LEGACY_MASK_SHA))
            throw new IllegalStateException("unexpected pilot manifest");
        int x=l.chamberX();
        var palette=new HashMap<String,BlockState>();var cells=new HashMap<BlockPos,Cell>();var ore=new LinkedHashMap<BlockPos,BlockState>();
        p.emitStatic(x,(px,y,z,s)->{if(!s.startsWith("minecraft:"))throw new IllegalArgumentException("non-vanilla decoration");
            add(level,l,cells,palette,px,y,z,s,false);});
        MinePilotLayout.fill(l.mineId(),x,l.seed(level,0),(px,y,z,s)->{
            var c=add(level,l,cells,palette,px,y,z,s,true);
            if(c.state().isAir()||ore.put(c.pos(),c.state())!=null)throw new IllegalArgumentException("invalid ore");});
        var historical=new HashSet<BlockPos>();
        for(var c:MinePilotLayout.oreMask(l.mineId()))historical.add(new BlockPos(x+c.x(),c.y(),c.z()));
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
        return new MinePilotPlan(l,m,sectors,ore);
    }
    private static Cell add(ServerLevel level,MinePilotLease l,Map<BlockPos,Cell> cells,Map<String,BlockState> palette,int x,int y,int z,String text,boolean ore){
        var p=new BlockPos(x,y,z);var m=MineLayout.Mine.byId(l.mineId());
        boolean inMask=MineLayout.isMineable(m,x-l.chamberX()+m.originX(),y,z);
        if(Math.abs(x-l.chamberX())>20||Math.abs(z)>20||y<52||y>101||!level.isInWorldBounds(p)
                ||!level.getWorldBorder().isWithinBounds(p)||inMask!=ore)throw new IllegalArgumentException("outside footprint/mask "+p);
        BlockState s=palette.computeIfAbsent(text,MinePilotPlan::parse);
        if(s.hasBlockEntity()||!s.getFluidState().isEmpty())throw new IllegalArgumentException("unsupported state "+text);
        var c=new Cell(p,s,ore);if(cells.put(p,c)!=null)throw new IllegalArgumentException("duplicate cell "+p);return c;
    }
    static BlockState parse(String text){
        try{return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),text,false).blockState();}
        catch(CommandSyntaxException ex){throw new IllegalArgumentException("unregistered state "+text,ex);}
    }
}
