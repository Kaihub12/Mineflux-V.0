package br.com.mineflux.mine.fresh42;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/** Unregistered QA-ONLY fresh-slot builder; caller must tick on server and close on stop.
 * No teleport, allocation, rewards, inventory or production regeneration. */
public final class Mine42World implements AutoCloseable {
    public static final int CELL_BUDGET=192,WRITE_BUDGET=32;
    private static final int MAX_WAIT=1200;
    private static final TicketType<UUID> TICKET=TicketType.create("mineflux_mine42_candidate",Comparator.<UUID>naturalOrder());
    public enum Status{WAITING_CHUNKS,PREFLIGHT,BUILDING,VERIFYING,VERIFYING_COUNTS,VERIFYING_FEET,READY,HELD}
    private static final Map<ServerLevel,Map<Integer,Mine42World>> ACTIVE=new WeakHashMap<>();
    private final ServerLevel level;private final Mine42Lease lease;private final Mine42Lease.Authority authority;private final Mine42Plan plan;
    private final Set<ChunkPos> held=new LinkedHashSet<>();
    private Status status=Status.WAITING_CHUNKS;
    private int sector,cell,wait,ticketCursor,operations,writes,lastWrites;private boolean closed;private String reason="";
    private Mine42World(ServerLevel l,Mine42Lease q,Mine42Lease.Authority a,Mine42Plan p){level=l;lease=q;authority=a;plan=p;}
    public static Mine42World begin(ServerLevel l,Mine42Lease q,Mine42Lease.Authority a){
        Objects.requireNonNull(q);
        try{
            if(!q.fixture(l)||!q.authorized(l,a,Mine42Lease.Phase.STAGING)||!q.markerMatches(l))throw new IllegalStateException("lease/marker not authorized");
            var owners=ACTIVE.computeIfAbsent(l,k->new HashMap<>());
            if(owners.containsKey(q.chamberX()))throw new IllegalStateException("slot already being built");
            var job=new Mine42World(l,q,a,Mine42Plan.compile(l,q));
            if(!job.emptyOfActors())throw new IllegalStateException("slot occupied");
            owners.put(q.chamberX(),job);return job;
        }catch(java.io.IOException e){throw new IllegalStateException("invalid durable reservation",e);}
    }
    public Status status(){return status;}public String reason(){return reason;}public int lastOperations(){return operations;}
    public int writes(){return writes;}public int lastWrites(){return lastWrites;}public int heldTickets(){return held.size();}public Mine42Plan plan(){return plan;}
    /** Immutable description of a completed build, NOT admission permission and not proof
     * of current chunk residence. There is deliberately no method for admitting a player.
     * A future controller must independently hold its own legitimate tickets, validate entity
     * residency, current lease, active round and collision at a safe landing.
     */
    public record GeometryWitness(Mine42Lease lease,String digest,int writtenCells){}
    public Optional<GeometryWitness> geometryWitness(){
        if(closed||status!=Status.READY||!level.getServer().isSameThread()||!lease.fixture(level))return Optional.empty();
        return Optional.of(new GeometryWitness(lease,plan.manifest().digest(),writes));
    }
    private boolean owned(){var jobs=ACTIVE.get(level);return jobs!=null&&jobs.get(lease.chamberX())==this;}
    private boolean emptyOfActors(){
        int lo=Math.floorDiv(lease.chamberX()-20,16)*16,hi=(Math.floorDiv(lease.chamberX()+20,16)+1)*16;
        var box=new AABB(lo,level.getMinBuildHeight(),-32,hi,level.getMaxBuildHeight(),32);
        return level.players().stream().noneMatch(p->p.getBoundingBox().intersects(box))
            &&level.getEntitiesOfClass(Entity.class,box,e->!e.isRemoved()).isEmpty();
    }
    private LevelChunk loaded(Mine42Plan.Sector s){return level.getChunkSource().getChunkNow(s.chunk().x,s.chunk().z);}
    private boolean allReady(){
        // FULL block chunk does NOT imply entity storage has finished asynchronously loading.
        // Explicitly prove both for every sector before preflight and every mutation.
        for(var s:plan.sectors())if(loaded(s)==null||!level.areEntitiesLoaded(s.chunk().toLong()))return false;
        return true;
    }
    private void release(){
        for(var c:held)level.getChunkSource().removeRegionTicket(TICKET,c,0,lease.nonce());
        held.clear();var jobs=ACTIVE.get(level);
        if(jobs!=null&&jobs.get(lease.chamberX())==this){jobs.remove(lease.chamberX());if(jobs.isEmpty())ACTIVE.remove(level);}
    }
    private void hold(String detail){reason=detail;status=Status.HELD;release();}
    @Override public void close(){
        if(!level.getServer().isSameThread())throw new IllegalStateException("close off server thread");
        closed=true;if(status!=Status.READY&&status!=Status.HELD)hold("controller cancelled");else release();
    }
    private void advance(Status next){sector=cell=wait=0;status=next;}
    private boolean exact(Mine42Plan.Cell c,LevelChunk ch){return ch.getBlockEntity(c.pos())==null&&ch.getBlockState(c.pos()).equals(c.state());}
    private void place(Mine42Plan.Cell c,LevelChunk ch){
        if(!owned()||!lease.authorized(level,authority,Mine42Lease.Phase.STAGING)||!allReady()||!emptyOfActors()
                ||!level.isInWorldBounds(c.pos())
                ||!level.getWorldBorder().isWithinBounds(c.pos()))throw new IllegalStateException("write authority changed "+c.pos());
        if(ch.getBlockEntity(c.pos())!=null||!ch.getBlockState(c.pos()).isAir())throw new IllegalStateException("foreign target "+c.pos());
        if(c.state().isAir())return;
        if(!level.setBlock(c.pos(),c.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)||!exact(c,ch))
            throw new IllegalStateException("write rejected "+c.pos());
        writes++;lastWrites++;
    }
    public void tick(){
        if(!level.getServer().isSameThread())throw new IllegalStateException("tick off server thread");
        operations=lastWrites=0;if(closed||status==Status.HELD||status==Status.READY)return;
        try{
            if(!owned()||!lease.fixture(level)||!lease.authorized(level,authority,Mine42Lease.Phase.STAGING)||!lease.markerMatches(level)||!emptyOfActors()){
                hold("lease revoked, marker changed or slot occupied");return;}
            if(status==Status.WAITING_CHUNKS){
                if(ticketCursor<plan.sectors().size()){
                    var p=plan.sectors().get(ticketCursor++).chunk();level.getChunkSource().addRegionTicket(TICKET,p,0,lease.nonce());held.add(p);operations++;return;}
                if(!allReady()){if(++wait>MAX_WAIT)hold("FULL chunk/entity storage unavailable");return;}
                if(!emptyOfActors()){hold("foreign actor after entity storage loaded");return;}
                advance(Status.PREFLIGHT);return;
            }
            if(!allReady()){hold("resident FULL chunk/entity storage disappeared");return;}
            if(status==Status.PREFLIGHT){
                var s=plan.sectors().get(sector);var ch=loaded(s);operations++;
                if(!ch.getBlockEntitiesPos().isEmpty())throw new IllegalStateException("foreign block entity "+s.chunk());
                for(var sec:ch.getSections()){operations++;if(!sec.hasOnlyAir())throw new IllegalStateException("foreign terrain "+s.chunk());}
                if(++sector==plan.sectors().size())advance(Status.BUILDING);return;
            }
            if(status==Status.BUILDING||status==Status.VERIFYING){
                while(operations<CELL_BUDGET&&sector<plan.sectors().size()
                        &&(status!=Status.BUILDING||lastWrites<WRITE_BUDGET)){
                    var s=plan.sectors().get(sector);var ch=loaded(s);
                    if(cell>=s.cells().size()){sector++;cell=0;continue;}
                    var c=s.cells().get(cell++);operations++;
                    if(status==Status.BUILDING)place(c,ch);
                    else if(!exact(c,ch)||!c.state().isAir()&&(!c.state().canSurvive(level,c.pos())
                        ||!Block.updateFromNeighbourShapes(c.state(),level,c.pos()).equals(c.state())))throw new IllegalStateException("unexpected final state/attachment "+c.pos());
                }
                if(sector>=plan.sectors().size())advance(status==Status.BUILDING?Status.VERIFYING:Status.VERIFYING_COUNTS);return;
            }
            if(status==Status.VERIFYING_COUNTS){
                var s=plan.sectors().get(sector);var ch=loaded(s);int[] count={0};operations++;
                if(!ch.getBlockEntitiesPos().isEmpty())throw new IllegalStateException("unexpected new BE");
                for(var sec:ch.getSections()){operations++;if(!sec.hasOnlyAir())sec.getStates().count((st,n)->{if(!st.isAir())count[0]+=n;});}
                if(count[0]!=s.nonAir())throw new IllegalStateException("foreign/nonlisted block "+s.chunk());
                if(++sector==plan.sectors().size())advance(Status.VERIFYING_FEET);return;
            }
            if(status==Status.VERIFYING_FEET){
                var m=plan.manifest();var feet=new ArrayList<>(List.of(m.spawn(),m.peerSpawn(),m.quickFace(),m.lowerEntry()));
                feet.addAll(m.exits());feet.addAll(m.descent());feet.addAll(m.lowerFaces());feet.addAll(m.rimCandidates());
                for(var h:m.hatches()){feet.add(h.base());feet.add(h.approach());}
                while(operations<CELL_BUDGET&&cell<feet.size()){
                    var f=feet.get(cell++);operations++;if(!Mine42Collision.safeFoot(level,plan,f))throw new IllegalStateException("unsafe route anchor "+f);}
                if(cell==feet.size()){
                    for(var h:m.hatches())if(!Mine42Collision.backedHatch(level,plan,h))throw new IllegalStateException("invalid ladder chain "+h);
                    status=Status.READY;release();}
            }
        }catch(Exception|LinkageError e){hold(e.getClass().getSimpleName()+": "+e.getMessage());}
    }
}
