package br.com.mineflux.hub.rebuild;

import br.com.mineflux.core.*;
import br.com.mineflux.core.world.NexusMigrationJournal;
import br.com.mineflux.core.world.NexusWorldContract;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.registry.ServiceBlock;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Static v42 geometry -> live, NEW Nexus only. Not an active world generator/initializer:
 * no tickets, reload, journal writes, player admission, entities, ore, recovery or legacy hooks.
 * Runtime caller owns the durable journal, per-sector pre-scan, permit and flush-before-commit.
 */
public final class Nexus42GeometryAdapter {
    public static final int MAX_OPERATIONS=128, MAX_WRITES=32;
    private static final int MIN_Y=0, HEIGHT=256;
    private static final BlockState AIR=Blocks.AIR.defaultBlockState();
    public enum Status {WAIT,CONTINUE,EXACT,FOREIGN}
    /** Trusted server-only accumulator, never serialized from a packet or supplied by a player. */
    public record ScanCursor(int index,int matched) {
        public ScanCursor {if(index<0||matched<0||matched>index)throw new IllegalArgumentException("scan cursor");}
        public static ScanCursor start(){return new ScanCursor(0,0);}
    }
    public record Check(Status status,ScanCursor cursor,int operations,String detail) {}
    public record Step(Status status,int cursor,int operations,int writes,String detail) {}
    @FunctionalInterface public interface WritePermit {
        /** One logical AIR placement, including its newly created sign payload if any.
         * The caller revalidates journal identity and current sector, never a client flag.
         * No pre-existing sign, expected block or foreign content is rewritten. */
        boolean mayPlace(int sector,NexusMigrationJournal.Observed observation);
    }
    @FunctionalInterface public interface ReopenEntityPermit {
        /** ACTIVE-world read-only reopen ONLY. Authenticate active generation, dimension,
         * owner/manifest and exact UUID, expected role/type and position. Return the
         * canonical NexusMaintenance.Anchor.tag(), or null for ANY uncertainty.
         * A tag alone is never authorization and this callback never mutates an entity. */
        String expectedAnchorKey(int sector,Entity entity);
    }
    public record Cell(BlockPos pos,BlockState state,String signKey) {}
    public record Sector(ChunkPos chunk,List<Cell> cells,Set<BlockPos> signs) {
        public Sector {cells=List.copyOf(cells);signs=Set.copyOf(signs);}
    }

    public static final class PlanData {
        private final List<Sector> sectors;
        private final Map<BlockPos,BlockState> states;
        private final String normalizedDigest;
        private final NexusMigrationJournal.Plan identity;
        private PlanData(List<Sector> sectors,Map<BlockPos,BlockState> states,String normalizedDigest){
            this.sectors=List.copyOf(sectors);this.states=Collections.unmodifiableMap(states);
            this.normalizedDigest=normalizedDigest;
            this.identity=new NexusMigrationJournal.Plan(NexusRaizes42.DIMENSION,NexusRaizes42.VERSION,
                    NexusRaizes42.digest(),this.sectors.size());
        }
        public NexusMigrationJournal.Plan planIdentity(){return identity;}
        public String normalizedDigest(){return normalizedDigest;}
        public int sectorCount(){return sectors.size();}
        public int blockCount(){return states.size();}
        public ChunkPos chunkAt(int sector){return sectors.get(sector).chunk();}
        public Sector sector(int sector){return sectors.get(sector);}
        public BlockState expectedAt(BlockPos pos){return states.getOrDefault(pos,AIR);}
        public List<NexusRaizes42.View> inspectionPoints(){return NexusRaizes42.inspectionPoints();}

        /** False includes unloaded/uncertain: no chunk generation requested. */
        public boolean blankLoaded(ServerLevel level,int sector){
            var area=sectors.get(sector);
            LevelChunk c=loaded(level,area);
            if(c==null||!level.players().isEmpty()||occupied(level,area,sector,null)||!c.getBlockEntitiesPos().isEmpty())return false;
            return countOccupied(c)==0;
        }
        /**
         * Inspect a full owned sector in bounded slices. In BUILDABLE, exact expected or
         * truly naked AIR in expected positions are accepted; after complete no extra
         * cells/BEs anywhere in the 16x16x256 chunk. EXACT requires all expected.
         * On restart do not allow arbitrary "safe decoration"; stricter read-only proof.
         * Caller owns trusted in-process cursors and must restart scan if a ticket unloads.
         */
        public Check scan(ServerLevel level,int sector,ScanCursor cursor,int budget,boolean buildable){
            // Inactive staging only (including dormant GEOMETRY READY reopen).
            return scan0(level,sector,cursor,budget,buildable,null);
        }
        /** Future active-generation read-only reopen. Never used to authorize writes. */
        public Check scanReopen(ServerLevel level,int sector,ScanCursor cursor,int budget,ReopenEntityPermit permit){
            if(permit==null)return new Check(Status.FOREIGN,cursor,0,"unverified active anchor manifest");
            return scan0(level,sector,cursor,budget,false,permit);
        }
        private Check scan0(ServerLevel level,int sector,ScanCursor cursor,int budget,boolean buildable,ReopenEntityPermit permit){
            Objects.requireNonNull(cursor);
            if(!destination(level))return new Check(Status.FOREIGN,cursor,0,"not a new-dimension server thread");
            // Login/respawn/recovery in staging: wait read-only for controller's safe
            // quarantine/return. Never convert ordinary admission timing into HOLD.
            if(!level.players().isEmpty())return new Check(Status.WAIT,ScanCursor.start(),0,"player recovery required before scan");
            if(sector<0||sector>=sectors.size()||budget<2||budget>MAX_OPERATIONS)
                return new Check(Status.FOREIGN,cursor,0,"invalid scan envelope");
            Sector area=sectors.get(sector);int i=cursor.index(),matched=cursor.matched(),ops=0;
            if(i>area.cells().size()||!buildable&&matched!=i)return new Check(Status.FOREIGN,cursor,ops,"invalid trusted scan cursor");
            var c=loaded(level,area);if(c==null)return new Check(Status.WAIT,ScanCursor.start(),1,"chunk or entities not loaded");
            ops+=2;
            if(occupied(level,area,sector,permit))return new Check(Status.FOREIGN,cursor,ops,"foreign entity or unverifiable managed anchor");
            // Never lazily unpack an orphan/foreign BE just to check it. First inspect
            // the chunk's BE position index, including deferred serialized positions.
            var indexed=c.getBlockEntitiesPos();
            if(!area.signs().containsAll(indexed))return new Check(Status.FOREIGN,cursor,ops,"foreign block entity index");
            while(i<area.cells().size()&&ops+2<=budget){
                var e=area.cells().get(i);var actual=c.getBlockState(e.pos());
                ops+=2;
                boolean hasBe=indexed.contains(e.pos());
                if(hasBe&&(e.signKey()==null||!actual.equals(e.state())))
                    return new Check(Status.FOREIGN,new ScanCursor(i,matched),ops,"misplaced block entity "+e.pos());
                var be=hasBe?c.getBlockEntity(e.pos()):null;
                if(matches(e,actual,be))matched++;
                else if(permit!=null&&be==null&&transientService(e,actual))
                    // Vanilla ServiceBlock schedules its own expiry (12 ticks).
                    // Wait under a bounded block-ticking ticket; never "repair" a
                    // saved active=true, or treat arbitrary state changes as decoration.
                    return new Check(Status.WAIT,ScanCursor.start(),ops,"await vanilla service pulse expiry "+e.pos());
                else if(!(buildable&&actual.equals(AIR)&&be==null))
                    return new Check(Status.FOREIGN,new ScanCursor(i,matched),ops,"foreign or missing cell "+e.pos());
                i++;
            }
            var next=new ScanCursor(i,matched);
            // All 16 palette summaries plus BE index form a fixed-size exact-footprint check.
            int summary=c.getSections().length+1;
            if(i<area.cells().size()||ops+summary>budget)return new Check(Status.CONTINUE,next,ops,"");
            ops+=summary;
            var bes=c.getBlockEntitiesPos();
            if(countOccupied(c)!=matched||!area.signs().containsAll(bes)||!buildable&&!bes.equals(area.signs()))
                return new Check(Status.FOREIGN,next,ops,"extra block/BE outside the exact sector or absent sign");
            if(!buildable&&matched!=area.cells().size())
                return new Check(Status.FOREIGN,next,ops,"missing expected state");
            return new Check(Status.EXACT,next,ops,"");
        }
        /**
         * Write only one already-loaded, pre-scanned sector. A fresh permit is necessary
         * for each cell; it covers the own sign BE payload as part of that logical placement.
         * If the chunk unloads, restart both the pre-scan and save cursor.
         * Caller must check EXACT readback, flush real region persistence, then journal commit.
         */
        public Step apply(ServerLevel level,int sector,int cursor,int budget,WritePermit permit){
            if(!destination(level)||sector<0||sector>=sectors.size()||budget<2||budget>MAX_OPERATIONS||permit==null)
                return new Step(Status.FOREIGN,cursor,0,0,"invalid destination/permit");
            if(!level.players().isEmpty())return new Step(Status.WAIT,0,0,0,"player recovery required before write");
            var area=sectors.get(sector);
            if(cursor<0||cursor>area.cells().size())return new Step(Status.FOREIGN,cursor,0,0,"write cursor");
            var c=loaded(level,area);if(c==null)return new Step(Status.WAIT,0,1,0,"chunk or entities not loaded");
            int i=cursor,ops=2,writes=0;
            if(occupied(level,area,sector,null))return new Step(Status.FOREIGN,i,ops,writes,"foreign entity");
            if(!area.signs().containsAll(c.getBlockEntitiesPos()))return new Step(Status.FOREIGN,i,ops,writes,"foreign block entity index");
            while(i<area.cells().size()){
                var e=area.cells().get(i);
                // Conservatively account for read + BE + placement + readback (and sign payload).
                int cost=e.signKey()==null?10:13;
                if(ops+cost>budget||writes+(e.signKey()==null?1:2)>MAX_WRITES)break;
                ops+=cost;
                var actual=c.getBlockState(e.pos());boolean hasBe=c.getBlockEntitiesPos().contains(e.pos());
                if(hasBe&&(e.signKey()==null||!actual.equals(e.state())))
                    return new Step(Status.FOREIGN,i,ops,writes,"misplaced block entity "+e.pos());
                var be=hasBe?c.getBlockEntity(e.pos()):null;
                if(matches(e,actual,be)){i++;continue;}
                if(!actual.equals(AIR)||be!=null)return new Step(Status.FOREIGN,i,ops,writes,"foreign at "+e.pos());
                if(!permit.mayPlace(sector,NexusMigrationJournal.Observed.AIR_UNOCCUPIED))
                    return new Step(Status.FOREIGN,i,ops,writes,"durable permit denied");
                // No callback may substitute the world, occupy the cell, or introduce an entity.
                if(!level.players().isEmpty())return new Step(Status.WAIT,0,ops,writes,"player recovery required after permit");
                if(!destination(level)||loaded(level,area)!=c||occupied(level,area,sector,null)||!c.getBlockState(e.pos()).equals(AIR)||c.getBlockEntitiesPos().contains(e.pos()))
                    return new Step(Status.FOREIGN,i,ops,writes,"live cell changed during permit");
                if(!level.setBlock(e.pos(),e.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))
                    return new Step(Status.FOREIGN,i,ops,writes,"setBlock refused "+e.pos());
                writes++;
                // Fresh own sign only. If crash between the block/payload, replay sees a
                // mismatched BE and HOLDs, not a write over an unknown sign.
                if(e.signKey()!=null){
                    if(!c.getBlockEntitiesPos().contains(e.pos())||!(c.getBlockEntity(e.pos()) instanceof SignBlockEntity sign)||!blankSign(sign))
                        return new Step(Status.FOREIGN,i,ops,writes,"unexpected newly-created sign "+e.pos());
                    var text=sign.getFrontText().setColor(DyeColor.WHITE).setHasGlowingText(false)
                            .setMessage(1,Component.translatable(e.signKey()));
                    sign.setText(text,true);sign.setWaxed(true);sign.setChanged();writes++;
                }
                if(!matches(e,c.getBlockState(e.pos()),c.getBlockEntitiesPos().contains(e.pos())?c.getBlockEntity(e.pos()):null))
                    return new Step(Status.FOREIGN,i,ops,writes,"derived state/payload mismatch "+e.pos());
                i++;
            }
            return new Step(i==area.cells().size()?Status.EXACT:Status.CONTINUE,i,ops,writes,"");
        }
    }

    /** Authenticate the complete shape and validate real registry/selection/collision/support before ANY world write. */
    public static PlanData prepare(){
        var states=new LinkedHashMap<BlockPos,BlockState>(NexusRaizes42.size()*4/3+1);
        var parsed=new HashMap<String,BlockState>();
        var signKeys=new HashMap<BlockPos,String>();
        for(var s:NexusRaizes42.labels()){
            var pos=new BlockPos(s.x(),s.y(),s.z());
            if(signKeys.put(pos,s.translation())!=null)throw bad("duplicate sign "+pos);
        }
        NexusRaizes42.build((x,y,z,s)->{
            var pos=new BlockPos(x,y,z);var state=parsed.computeIfAbsent(s,Nexus42GeometryAdapter::parse);
            if(y<MIN_Y||y>=MIN_Y+HEIGHT||state.isAir()||!state.getFluidState().isEmpty())
                throw bad("unbuildable registry state "+s);
            // Grass underneath a tree randomly turns to dirt: never redefine the authored
            // manifest to conceal changes. The canonical source must use stable groundcover.
            if(state.is(Blocks.GRASS_BLOCK))throw bad("unstable grass in static layout; use canonical moss source");
            if(state.hasBlockEntity()!=signKeys.containsKey(pos))throw bad("unexpected block entity "+pos);
            if(states.put(pos,state)!=null)throw bad("duplicate geometry position "+pos);
        });
        if(states.size()!=NexusRaizes42.size())throw bad("shape size");
        normalizeLeaves(states);
        normalizeWalls(states);
        var v=new VirtualView(states);
        for(var e:states.entrySet()){
            var p=e.getKey();var s=e.getValue();
            // Both real engine shapes (not inferred from textures/model cubic geometry).
            var collision=s.getCollisionShape(v,p);var outline=s.getShape(v,p);
            finite(collision,p);finite(outline,p);
            if(signKeys.containsKey(p)){
                if(!(s.getBlock() instanceof WallSignBlock))throw bad("sign type "+p);
                Direction facing=s.getValue(WallSignBlock.FACING);BlockPos support=p.relative(facing.getOpposite());
                if(!v.getBlockState(support).isFaceSturdy(v,support,facing))throw bad("sign backing "+p);
            }else if(s.getBlock() instanceof WallBlock&& (collision.isEmpty()||collision.bounds().maxY<1.499))
                throw bad("guard wall not 1.5 blocks tall "+p);
        }
        validateAnchors(v);
        validateSeed(v);
        // Runtime digest includes registry-resolved properties; journal geometry identity
        // remains the original authored immutable digest. If a new mapping differs after
        // restart exact inspection fails; it never repairs formerly expected blocks.
        var groups=new TreeMap<ChunkPos,List<Cell>>(Comparator.<ChunkPos>comparingInt(p->p.x).thenComparingInt(p->p.z));
        var keys=new HashSet<Long>();
        var md=sha();
        for(var e:states.entrySet()){
            var p=e.getKey();var state=e.getValue();var chunk=new ChunkPos(p);
            groups.computeIfAbsent(chunk,unused->new ArrayList<>()).add(new Cell(p,state,signKeys.get(p)));
            keys.add(chunk.toLong());
            md.update((p.getX()+" "+p.getY()+" "+p.getZ()+" "+state+"\n").getBytes(StandardCharsets.UTF_8));
        }
        if(!keys.equals(NexusRaizes42.chunks()))throw bad("sector manifest");
        List<Sector> sectors=new ArrayList<>();
        for(var g:groups.entrySet()){
            var cells=g.getValue();
            cells.sort(Comparator.comparing((Cell c)->c.signKey()!=null).thenComparingInt(c->c.pos().getY()).thenComparingInt(c->c.pos().getX()).thenComparingInt(c->c.pos().getZ()));
            // Floor-first stable order; own sign labels last, after backing in the same chunk.
            Set<BlockPos> signs=new HashSet<>();
            for(var e:cells)if(e.signKey()!=null)signs.add(e.pos());
            sectors.add(new Sector(g.getKey(),cells,signs));
        }
        return new PlanData(sectors,states,HexFormat.of().formatHex(md.digest()));
    }

    private static IllegalStateException bad(String text){return new IllegalStateException("Nexus42 "+text);}
    private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    private static BlockState parse(String text){
        try{return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),text,false).blockState();}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){throw new IllegalStateException("Nexus42 invalid registry state: "+text,e);}
    }
    /** Match vanilla persistent leaf distance for the whole final terrain. No neighbor repair pass. */
    private static void normalizeLeaves(Map<BlockPos,BlockState> m){
        var queue=new ArrayDeque<BlockPos>();var distance=new HashMap<BlockPos,Integer>();
        for(var e:m.entrySet()){
            if(e.getValue().is(BlockTags.LOGS)){distance.put(e.getKey(),0);queue.add(e.getKey());}
            else if(e.getValue().getBlock() instanceof LeavesBlock){
                if(!e.getValue().getValue(LeavesBlock.PERSISTENT))throw bad("decaying leaves "+e.getKey());
                e.setValue(e.getValue().setValue(LeavesBlock.DISTANCE,7));
            }
        }
        while(!queue.isEmpty()){
            var p=queue.remove();int d=distance.get(p)+1;if(d>=7)continue;
            for(var side:Direction.values()){
                var n=p.relative(side);var s=m.get(n);
                if(s==null||!(s.getBlock() instanceof LeavesBlock)||distance.getOrDefault(n,7)<=d)continue;
                distance.put(n,d);queue.add(n);m.put(n,s.setValue(LeavesBlock.DISTANCE,d));
            }
        }
    }
    /** Read-only virtual LevelAccessor for vanilla WallBlock neighbor updates.
     * Unsupported world-dependent methods fail closed; no fake scheduling or world writes.
     * Always dry; only the actual WallBlock.updateShape path is allowed. */
    private static void normalizeWalls(Map<BlockPos,BlockState> m){
        var virtual=new VirtualView(m);
        var accessor=(LevelAccessor)Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(),new Class<?>[]{LevelAccessor.class},(proxy,method,args)->{
            return switch(method.getName()){
                case "getBlockState" -> virtual.getBlockState((BlockPos)args[0]);
                case "getFluidState" -> virtual.getFluidState((BlockPos)args[0]);
                case "getBlockEntity" -> null;
                case "getMinBuildHeight" -> MIN_Y;
                case "getHeight" -> HEIGHT;
                case "getMaxBuildHeight" -> MIN_Y+HEIGHT;
                case "isClientSide" -> false;
                default -> {
                    if(method.isDefault()&&method.getName().equals("isOutsideBuildHeight"))
                        yield InvocationHandler.invokeDefault(proxy,method,args);
                    throw bad("unsupported shape-context call "+method);
                }
            };
        });
        List<BlockPos> walls=m.entrySet().stream().filter(e->e.getValue().getBlock() instanceof WallBlock).map(Map.Entry::getKey).toList();
        for(int i=0;i<8;i++){
            var next=new LinkedHashMap<BlockPos,BlockState>();
            for(var p:walls){
                var old=m.get(p);var shaped=Block.updateFromNeighbourShapes(old,accessor,p);
                if(shaped.getBlock()!=old.getBlock()||!shaped.getFluidState().isEmpty())throw bad("invalid derived wall "+p);
                if(!shaped.equals(old))next.put(p,shaped);
            }
            if(next.isEmpty())return;
            m.putAll(next);
        }
        throw bad("wall normalization did not converge");
    }

    private static final class VirtualView implements BlockGetter {
        private final Map<BlockPos,BlockState> m;
        VirtualView(Map<BlockPos,BlockState> m){this.m=m;}
        @Override public BlockEntity getBlockEntity(BlockPos p){return null;}
        @Override public BlockState getBlockState(BlockPos p){return m.getOrDefault(p,AIR);}
        @Override public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
        @Override public int getHeight(){return HEIGHT;}
        @Override public int getMinBuildHeight(){return MIN_Y;}
    }
    private static void finite(VoxelShape shape,BlockPos p){
        if(shape.isEmpty())return;var b=shape.bounds();
        if(!Double.isFinite(b.minX+b.maxX+b.minY+b.maxY+b.minZ+b.maxZ)
                ||b.minX<-.25||b.minY<-.25||b.minZ<-.25||b.maxX>1.75||b.maxY>1.75||b.maxZ>1.75)
            throw bad("invalid shape "+p);
    }
    private static void floor(VirtualView v,BlockPos feet){
        var support=feet.below();
        if(!v.getBlockState(support).isFaceSturdy(v,support,Direction.UP))throw bad("unsafe support "+feet);
        // Body is 0.6 wide / 1.95 tall. Include adjacent/below shape overhang (walls).
        var body=new AABB(feet.getX()+.2,feet.getY(),feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.95,feet.getZ()+.8);
        for(int dy=-1;dy<=2;dy++)for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
            var p=feet.offset(dx,dy,dz);var shape=v.getBlockState(p).getCollisionShape(v,p);
            for(var collision:shape.toAabbs())if(collision.move(p.getX(),p.getY(),p.getZ()).intersects(body))
                throw bad("body collision "+feet+" by "+p);
        }
    }
    private static void visible(VirtualView v,BlockPos feet,BlockPos target){
        // Account for shape overhang by testing adjacent blocks in the small ray volume.
        var eye=new Vec3(feet.getX()+.5,feet.getY()+1.62,feet.getZ()+.5);var dst=Vec3.atCenterOf(target);
        var expected=v.getBlockState(target);
        if(expected.isAir()||expected.getShape(v,target).clip(eye,dst,target)==null)
            throw bad("station target has no reachable outline "+target);
        int minX=(int)Math.floor(Math.min(eye.x,dst.x))-1,minY=(int)Math.floor(Math.min(eye.y,dst.y))-1,minZ=(int)Math.floor(Math.min(eye.z,dst.z))-1;
        int maxX=(int)Math.floor(Math.max(eye.x,dst.x))+1,maxY=(int)Math.floor(Math.max(eye.y,dst.y))+1,maxZ=(int)Math.floor(Math.max(eye.z,dst.z))+1;
        for(int x=minX;x<=maxX;x++)for(int y=minY;y<=maxY;y++)for(int z=minZ;z<=maxZ;z++){
            var p=new BlockPos(x,y,z);if(p.equals(target))continue;
            var s=v.getBlockState(p);if(!s.isAir()&&s.getShape(v,p).clip(eye,dst,p)!=null)
                throw bad("station outline blocked "+target+" by "+p);
        }
    }
    private static void validateSeed(VirtualView v){
        double r=NexusMotion.AMBER_SEED.size()/2;
        for(int tick=0;tick<360;tick++)for(int age:new int[]{-1,0,24,48,72,95}){
            var p=TreeArrival.seed(tick,age);
            var box=new AABB(p.x()-r,p.y()-r,p.z()-r,p.x()+r,p.y()+r,p.z()+r);
            for(int x=(int)Math.floor(box.minX)-1;x<=(int)Math.floor(box.maxX)+1;x++)
                for(int y=(int)Math.floor(box.minY)-1;y<=(int)Math.floor(box.maxY)+1;y++)
                    for(int z=(int)Math.floor(box.minZ)-1;z<=(int)Math.floor(box.maxZ)+1;z++){
                        var at=new BlockPos(x,y,z);
                        for(var a:v.getBlockState(at).getCollisionShape(v,at).toAabbs())
                            if(a.move(x,y,z).intersects(box))throw bad("single seed collision "+at);
                    }
        }
    }
    private static void validateAnchors(VirtualView v){
        NexusDevices.build((x,y,z,id)->{
            var p=new BlockPos(x,y,z);
            if(!BuiltInRegistries.BLOCK.getKey(v.getBlockState(p).getBlock()).toString().equals(id))
                throw bad("wrong registered service "+p+" "+id);
        });
        for(var site:NexusLore.SITES){
            var p=new BlockPos(site.x(),site.y(),site.z());
            if(!BuiltInRegistries.BLOCK.getKey(v.getBlockState(p).getBlock()).toString().equals("mineflux:"+site.block()))
                throw bad("wrong lore identity "+p);
        }
        for(var role:HubLayout.Role.values())floor(v,new BlockPos(role.pos.x(),role.pos.y(),role.pos.z()));
        for(var sector:HubLayout.Sector.values())floor(v,new BlockPos(sector.pos.x(),sector.pos.y(),sector.pos.z()));
        for(var station:NexusStations.ALL){
            var approach=new BlockPos(station.approachX(),station.approachY(),station.approachZ());
            floor(v,approach);visible(v,approach,new BlockPos(station.x(),station.y(),station.z()));
        }
        for(var stand:ArcanaPavilion.drawStands()){
            var p=new BlockPos(stand.approachX(),stand.y(),stand.z());floor(v,p);
            visible(v,p,new BlockPos(stand.x(),stand.y(),stand.z()));
        }
        for(var gear:HubLayout.gearDisplays()){
            var p=new BlockPos(gear.x(),gear.y(),gear.z());
            if(!v.getBlockState(p).isAir()||!v.getBlockState(p.west()).isFaceSturdy(v,p.west(),Direction.EAST))throw bad("gear backing "+p);
        }
        for(var a:EvolutionSanctuary.ALTARS)floor(v,new BlockPos(a.approachX(),65,a.approachZ()));
        for(var mine:MineLayout.Mine.values()){
            int[] c=MineLayout.portalCenter(mine);int step=Integer.signum(c[1]);
            floor(v,new BlockPos(c[0],65,c[1]));floor(v,new BlockPos(c[0],65,c[1]-step));
        }
        for(var p:HubLayout.secretSites())floor(v,new BlockPos(p[0],p[1],p[2]));
        for(var p:NexusRaizes42.inspectionPoints())floor(v,BlockPos.containing(p.x(),p.y(),p.z()));
    }

    private static boolean destination(ServerLevel l){
        return l!=null&&l.getServer().isSameThread()&&NexusWorldContract.NEXUS.equals(l.dimension().location().toString())
                &&l.getMinBuildHeight()==MIN_Y&&l.getHeight()==HEIGHT;
    }
    private static LevelChunk loaded(ServerLevel l,Sector s){
        if(!destination(l))return null;
        var p=s.chunk();return l.areEntitiesLoaded(p.toLong())?l.getChunkSource().getChunkNow(p.x,p.z):null;
    }
    private static boolean occupied(ServerLevel l,Sector s,int sector,ReopenEntityPermit permit){
        var c=s.chunk();var box=new AABB(c.getMinBlockX(),MIN_Y,c.getMinBlockZ(),c.getMinBlockX()+16,MIN_Y+HEIGHT,c.getMinBlockZ()+16);
        var entities=l.getEntitiesOfClass(Entity.class,box,x->true);
        if(permit==null)return !entities.isEmpty();
        var keys=new HashSet<String>();var uuids=new HashSet<UUID>();
        for(var e:entities){
            if(e.level()!=l||e instanceof net.minecraft.world.entity.player.Player||e.isRemoved())return true;
            String key=permit.expectedAnchorKey(sector,e);
            if(key==null||!keys.add(key)||!uuids.add(e.getUUID())||!managedAnchorIdentity(e,key))return true;
        }
        return false;
    }
    /** Independent structural/tag/type checks; the permit STILL has to authenticate
     * the exact active owner/generation UUID and any cross-sector anchor proof. */
    private static boolean managedAnchorIdentity(Entity e,String key){
        if(e.getTags().stream().filter(t->t.startsWith("mineflux_anchor_")).count()!=1L||!e.getTags().contains(key))return false;
        for(var a:NexusMaintenance.ANCHORS)if(a.tag().equals(key)){
            if(Math.abs(e.getX()-a.x()-.5)>1.5||Math.abs(e.getY()-a.y())>1.5||Math.abs(e.getZ()-a.z()-.5)>1.5)return false;
            return switch(a.kind()){
                case NPC -> e instanceof HubNpc npc&&npc.role().ordinal()==a.index();
                case GEAR -> e instanceof ItemFrame&&e.getTags().contains("mineflux_wall_mounted")&&e.getTags().contains("mineflux_nexus_gear_display");
                case PORTAL -> e instanceof Display.ItemDisplay&&e.getTags().contains("mineflux_nexus_portal_display");
                case ARCANA -> e instanceof Display.ItemDisplay&&e.getTags().contains("mineflux_nexus_arcana_display");
                case SIGN -> e instanceof Display.TextDisplay&&e.getTags().contains("mineflux_nexus_service_sign");
            };
        }
        return false;
    }
    private static boolean transientService(Cell expected,BlockState actual){
        if(actual.getBlock()!=expected.state().getBlock()||!(actual.getBlock() instanceof ServiceBlock))return false;
        var property=actual.getBlock().getStateDefinition().getProperty("active");
        return property instanceof BooleanProperty active&&actual.getValue(active)&&actual.setValue(active,false).equals(expected.state());
    }
    private static int countOccupied(LevelChunk c){
        int[] count={0};for(var section:c.getSections())
            section.getStates().count((state,n)->{if(!state.equals(AIR))count[0]+=n;});
        return count[0];
    }
    private static boolean blankSign(SignBlockEntity s){
        if(s.isWaxed())return false;
        return signText(s,false,null);
    }
    private static boolean signText(SignBlockEntity sign,boolean initialized,String key){
        var front=sign.getFrontText();var back=sign.getBackText();
        if(initialized&&(!sign.isWaxed()||front.getColor()!=DyeColor.WHITE||front.hasGlowingText()))return false;
        if(back.getColor()!=DyeColor.BLACK||back.hasGlowingText()||!sign.getPersistentData().isEmpty())return false;
        if(!initialized&&(front.getColor()!=DyeColor.BLACK||front.hasGlowingText()))return false;
        for(int i=0;i<4;i++){
            var text=initialized&&i==1?Component.translatable(key):Component.empty();
            for(boolean filtered:new boolean[]{false,true})if(!text.equals(front.getMessage(i,filtered))||!Component.empty().equals(back.getMessage(i,filtered)))return false;
        }
        return true;
    }
    private static boolean matches(Cell e,BlockState actual,BlockEntity be){
        return actual.equals(e.state())&&(e.signKey()==null?be==null:
                be instanceof SignBlockEntity sign&&signText(sign,true,e.signKey()));
    }
    private Nexus42GeometryAdapter(){}
}
