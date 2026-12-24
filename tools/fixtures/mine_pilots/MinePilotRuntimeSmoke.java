package br.com.mineflux.mine.rebuild;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.mapdraft.MinePilotLayout;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Disposable dedicated server gate. No real players, graphical client or economy integration. */
public final class MinePilotRuntimeSmoke {
    private static final UUID WORLD=new UUID(42,8),A=new UUID(42,9),B=new UUID(42,10),TICKET_ID=new UUID(42,11);
    private static final TicketType<UUID> QA=TicketType.create("mineflux_pilot_qa",Comparator.<UUID>naturalOrder());
    private static final Map<Integer,MinePilotLease.Phase> STATES=new HashMap<>();
    private static final Set<ChunkPos> PINS=new LinkedHashSet<>();
    private static final String OK="MINEFLUX_MINE_PILOTS_DEDICATED_OK",SEEDED="MINEFLUX_PILOT_ENTITY_SEEDED";
    private static final boolean SEED="seed".equals(System.getenv("MINEFLUX_PILOT_QA_PHASE"));
    private static final UUID FOREIGN_ENTITY_ID=new UUID(42,2048);
    private static final BlockPos ENTITY_POS=new BlockPos(2048+30,150,30);
    private static final int ENTITY_SLOT=2048;
    private static final BlockPos FOREIGN=new BlockPos(1536+30,150,30),NEIGHBOR=new BlockPos(1280+40,150,0);
    private static MinecraftServer server;private static ServerLevel level;private static MinePilotWorld job;
    private static MinePilotLease lease;private static Path work;private static int stage,age,assertions;
    private static boolean failed;private static String report="";
    private static void require(boolean b,String s){assertions++;if(!b)throw new IllegalStateException(s);}
    private static MinePilotLease make(int id,int x,UUID nonce){
        return new MinePilotLease(WORLD,nonce,new UUID(42,x),id,x,Set.of(A,B),MinePilotLayout.build(id).manifest().digest());
    }
    private static final MinePilotLease.Authority AUTH=(l,q)->new MinePilotLease.Snapshot(l,q,STATES.get(q.chamberX()),true,true);
    private static void reserve(MinePilotLease q)throws IOException{
        var file=q.marker(level);Files.createDirectories(file.getParent());
        try(FileChannel ch=FileChannel.open(file,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            var b=ByteBuffer.wrap(q.markerText().getBytes(StandardCharsets.UTF_8));while(b.hasRemaining())ch.write(b);ch.force(true);}
        STATES.put(q.chamberX(),MinePilotLease.Phase.STAGING);
    }
    private static void pin(ChunkPos c){if(PINS.add(c))level.getChunkSource().addRegionTicket(QA,c,0,TICKET_ID);}
    // Seed and inspect a real entity in dedicated process at entity-ticking residence.
    private static void pinEntity(ChunkPos c){level.getChunkSource().addRegionTicket(QA,c,2,TICKET_ID);}
    private static void unpinEntity(ChunkPos c){level.getChunkSource().removeRegionTicket(QA,c,2,TICKET_ID);}
    private static void release(){for(var c:PINS)level.getChunkSource().removeRegionTicket(QA,c,0,TICKET_ID);PINS.clear();}
    private static boolean resident(BlockPos p){return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    private static void begin(int id,int x)throws IOException{
        lease=make(id,x,new UUID(42,x+1));reserve(lease);job=MinePilotWorld.begin(level,lease,AUTH);
        require(job.geometryWitness().isEmpty(),"no geometry witness while STAGING");
    }
    private static void rejects(Runnable f,String reason){boolean blocked=false;try{f.run();}catch(IllegalStateException ex){blocked=true;}require(blocked,reason);}
    public static void run(ServerStartedEvent e){
        server=e.getServer();level=server.getLevel(MinePilotLease.LEVEL);
        try{
            work=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getParent();
            require(work!=null&&Files.readString(work.resolve("disposable.guard")).equals("MINEFLUX_PILOTS_DISPOSABLE_42"),"not disposable");
            require(level!=null,"fixture dimension missing");
            if(SEED){
                pinEntity(new ChunkPos(ENTITY_POS));
                stage=-10;
                return;
            }
            require(Files.readString(work.resolve(SEEDED)).equals(SEEDED),"first JVM witness");
            // Entity is physically persisted, not visible before deliberate loading in this JVM.
            require(level.getEntity(FOREIGN_ENTITY_ID)==null&&!level.areEntitiesLoaded(new ChunkPos(ENTITY_POS).toLong()),
                "foreign entity not yet visible after process restart");
            // Deliberately simulate an incorrect allocator's pristine-slot assertion. The
            // independently loaded entity storage must still veto all terrain writes.
            begin(0,ENTITY_SLOT);
            stage=-3;
        }catch(Exception|Error x){fail(x);}
    }
    private static void startOrdinary() throws IOException {
        lease=make(0,1024,new UUID(42,1025));
        rejects(()->MinePilotWorld.begin(server.getLevel(br.com.mineflux.mine.MineManager.MINES),lease,AUTH),"legacy write rejected");
        rejects(()->MinePilotWorld.begin(level,lease,AUTH),"missing authority/marker");
        require(!Files.exists(lease.marker(level)),"adapter never creates owner marker");
        begin(0,1024);
        rejects(()->MinePilotWorld.begin(level,make(0,1024,new UUID(42,100)),AUTH),"wrong nonce");
        rejects(()->MinePilotWorld.begin(level,lease,AUTH),"duplicate active slot");
        pin(new ChunkPos(NEIGHBOR));stage=0;
    }
    private static boolean entityResident(){
        return resident(ENTITY_POS)&&level.areEntitiesLoaded(new ChunkPos(ENTITY_POS).toLong());
    }
    private static void verifyBudget(){
        require(job.lastOperations()<=MinePilotWorld.CELL_BUDGET&&job.lastWrites()<=MinePilotWorld.WRITE_BUDGET,
            "cell/write budgets");
        if(job.lastWrites()>0)
            for(var sector:job.plan().sectors())require(level.getChunkSource().getChunkNow(sector.chunk().x,sector.chunk().z)!=null
                &&level.areEntitiesLoaded(sector.chunk().toLong()),"all FULL and entity storage ready for writes");
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||failed||stage==99)return;
        try{
            if(++age>12000)throw new IllegalStateException("fixture deadline "+stage);
            switch(stage){
                case -10 -> {
                    var c=new ChunkPos(ENTITY_POS);
                    if(!entityResident()||!level.isPositionEntityTicking(ENTITY_POS))return;
                    require(level.getEntity(FOREIGN_ENTITY_ID)==null,"seed exactly one foreign entity");
                    var stand=new ArmorStand(EntityType.ARMOR_STAND,level);
                    stand.setUUID(FOREIGN_ENTITY_ID);stand.setNoGravity(true);
                    stand.moveTo(ENTITY_POS.getX()+.5,ENTITY_POS.getY(),ENTITY_POS.getZ()+.5,0,0);
                    require(level.addFreshEntity(stand),"persisted foreign actor placed");
                    stage=-11;
                }
                case -11 -> {
                    require(level.getEntity(FOREIGN_ENTITY_ID)!=null,"seed actor visible");
                    // Graceful shutdown saves region/entity NBT; do not discard the actor.
                    Files.writeString(work.resolve(SEEDED),SEEDED,StandardOpenOption.CREATE_NEW);
                    stage=99;server.halt(false);
                }
                case -3 -> {
                    job.tick();verifyBudget();require(job.writes()==0&&job.geometryWitness().isEmpty(),"no writes or witness across delayed entity load");
                    if(job.status()!=MinePilotWorld.Status.HELD)return;
                    require((job.reason().contains("occupied")||job.reason().contains("foreign actor"))
                        &&job.heldTickets()==0,"foreign actor caused HOLD, builder tickets cleaned: "+job.reason());
                    pinEntity(new ChunkPos(ENTITY_POS));stage=-2;
                }
                case -2 -> {
                    if(!entityResident())return;
                    var seen=level.getEntity(FOREIGN_ENTITY_ID);
                    require(seen instanceof ArmorStand&&seen.blockPosition().equals(ENTITY_POS),"exact persisted entity preserved");
                    require(lease.markerMatches(level)&&job.writes()==0,"owner marker and untouched slot");
                    require(level.getBlockState(ENTITY_POS).isAir(),"entity not replaced by geometry");
                    job.close();unpinEntity(new ChunkPos(ENTITY_POS));startOrdinary();
                }
                case 0 ->{
                    if(!resident(NEIGHBOR))return;
                    require(level.setBlock(NEIGHBOR,Blocks.DIAMOND_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"outside sentinel");stage=1;}
                case 1,2 ->{
                    job.tick();verifyBudget();
                    require(job.status()!=MinePilotWorld.Status.HELD,"builder held "+job.reason());
                    if(job.status()==MinePilotWorld.Status.VERIFYING_FEET)for(var s:job.plan().sectors())pin(s.chunk());
                    if(job.status()!=MinePilotWorld.Status.READY)return;
                    require(job.heldTickets()==0,"released builder tickets");
                    var witness=job.geometryWitness().orElseThrow();
                    require(witness.lease().equals(lease)&&witness.digest().equals(job.plan().manifest().digest())
                        &&witness.writtenCells()==job.writes(),"passive exact geometry witness; no live admission API");
                    STATES.put(lease.chamberX(),MinePilotLease.Phase.READY);
                    var p=job.plan();for(var s:p.sectors())require(level.getChunkSource().getChunkNow(s.chunk().x,s.chunk().z)!=null,"QA FULL residence");
                    verifyOre(p);verifyRoutes(p,"full");int i=0;
                    for(var q:p.ore().keySet())if((i++&1)==0)require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"half mask test");
                    verifyRoutes(p,"half");
                    for(var q:p.ore().keySet())if(!level.getBlockState(q).isAir())require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"empty mask test");
                    verifyRoutes(p,"empty");
                    require(resident(NEIGHBOR)&&level.getBlockState(NEIGHBOR).is(Blocks.DIAMOND_BLOCK),"outside sentinel preserved");
                    job.close();require(job.geometryWitness().isEmpty(),"closed geometry witness invalidated");release();pin(new ChunkPos(NEIGHBOR));
                    if(stage==1){begin(1,1280);stage=2;}else{pin(new ChunkPos(FOREIGN));stage=3;}}
                case 3 ->{
                    if(!resident(FOREIGN))return;
                    require(level.setBlock(FOREIGN,Blocks.CHEST.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"foreign BE");
                    require(level.getBlockEntity(FOREIGN)!=null,"foreign chest entity");
                    begin(0,1536);stage=4;}
                case 4 ->{
                    job.tick();verifyBudget();require(job.status()!=MinePilotWorld.Status.READY,"foreign never READY");
                    if(job.status()!=MinePilotWorld.Status.HELD)return;
                    require(job.reason().contains("foreign")&&job.writes()==0&&job.heldTickets()==0,"foreign held before ANY writes");
                    require(level.getBlockState(FOREIGN).is(Blocks.CHEST)&&level.getBlockEntity(FOREIGN)!=null,"foreign chest preserved");
                    job.close();begin(1,1792);stage=5;}
                case 5 ->{
                    job.tick();verifyBudget();require(job.status()!=MinePilotWorld.Status.HELD,"revoke setup "+job.reason());
                    if(job.writes()==0)return;
                    int old=job.writes();STATES.put(lease.chamberX(),MinePilotLease.Phase.HELD);job.tick();
                    require(job.status()==MinePilotWorld.Status.HELD&&job.writes()==old&&job.heldTickets()==0,"no write after revoke");
                    job.close();STATES.put(lease.chamberX(),MinePilotLease.Phase.STAGING);
                    job=MinePilotWorld.begin(level,lease,AUTH);stage=6;}
                case 6 ->{
                    job.tick();verifyBudget();require(job.status()!=MinePilotWorld.Status.READY,"partial retry never READY");
                    if(job.status()!=MinePilotWorld.Status.HELD)return;
                    require(job.reason().contains("foreign")&&job.writes()==0&&job.heldTickets()==0,"partial HOLD, zero overwrite");
                    job.close();release();stage=99;Files.writeString(work.resolve(OK),OK+" assertions="+assertions+"\n"+report);server.halt(false);}
                default ->throw new IllegalStateException("stage "+stage);
            }
        }catch(Exception|Error x){fail(x);}
    }
    private static void verifyOre(MinePilotPlan p){
        var l=p.lease();var mine=MineLayout.Mine.byId(l.mineId());var independent=new HashMap<BlockPos,BlockState>();
        MineLayout.fillPit(mine,level.getSeed()^l.roundId().getMostSignificantBits()^l.roundId().getLeastSignificantBits(),
            (x,y,z,s)->independent.put(new BlockPos(x-mine.originX()+l.chamberX(),y,z),MinePilotPlan.parse(s)));
        require(independent.size()==3444&&p.ore().equals(independent),"historic fill exact");
        for(var a:independent.entrySet())require(p.mineable(a.getKey())&&level.getBlockState(a.getKey()).equals(a.getValue()),"actual ore "+a.getKey());
        require(!p.mineable(FOREIGN)&&!p.mineable(NEIGHBOR)&&!p.mineable(new BlockPos(l.chamberX()+256,64,0)),"bounded own mask");
    }
    private static void verifyRoutes(MinePilotPlan p,String state){
        var m=p.manifest();var feet=new ArrayList<MinePilotLayout.Foot>(List.of(m.spawn(),m.peerSpawn(),m.quickFace(),m.lowerEntry()));
        feet.addAll(m.exits());feet.addAll(m.rimCandidates());feet.addAll(m.descent());feet.addAll(m.lowerFaces());
        for(var h:m.hatches()){require(MinePilotCollision.backedHatch(level,p,h),"backed ladder "+h);feet.add(h.base());feet.add(h.approach());}
        for(var f:feet)require(MinePilotCollision.safeFoot(level,p,f),"physical foot "+f);
        for(int i=1;i<m.descent().size();i++)require(MinePilotCollision.step(level,p,m.descent().get(i-1),m.descent().get(i)),"ramp no jump step "+i);
        var cache=new HashMap<MinePilotLayout.Foot,Boolean>();
        var start=dist(p,m.spawn(),cache);var peer=dist(p,m.peerSpawn(),cache);var lower=dist(p,m.lowerEntry(),cache);
        require(start.containsKey(m.quickFace())&&start.containsKey(m.lowerEntry())&&peer.containsKey(m.lowerEntry()),"solo/peer stage route");
        for(var f:m.lowerFaces())require(lower.containsKey(f),"lower face "+f);
        for(var f:m.rimCandidates())require(start.containsKey(f),"rim rescue");
        int quick=start.get(m.quickFace()),entry=start.get(m.lowerEntry()),mate=peer.get(m.lowerEntry()),worst=0;
        var fromHatches=new ArrayList<Map<MinePilotLayout.Foot,Integer>>();var costs=new ArrayList<Integer>();
        for(var h:m.hatches()){
            String context="mine="+m.mineId()+" ore="+state+" hatch="+h;
            require(lower.containsKey(h.base())&&start.containsKey(h.approach()),"two independent exits "+context);
            var upper=dist(p,h.approach(),cache);
            var exitFoot=m.exits().stream().min(Comparator.comparingInt(f->upper.getOrDefault(f,100000))).orElseThrow();
            int end=upper.getOrDefault(exitFoot,100000),climb=(int)(h.top().y()-h.base().y())+1;
            require(end<1000,"hatch upper to exit "+context);
            int total=lower.get(h.base())+climb+end;
            String detail=context+" lower="+lower.get(h.base())+" climb+mouth="+climb+" upper="+end+" total="+total
                +" lowerPath="+routePath(p,lower,h.base())+" upperPath="+routePath(p,upper,exitFoot);
            System.out.println("PILOT_HATCH_METRIC "+detail);
            require(total<=45,"each hatch return "+detail);worst=Math.max(worst,total);
            fromHatches.add(dist(p,h.base(),cache));costs.add(climb+end);
        }
        int worstFace=0;
        for(var f:m.lowerFaces()){
            int best=100000,bestHatch=-1;
            for(int i=0;i<fromHatches.size();i++){
                int candidate=fromHatches.get(i).getOrDefault(f,100000)+costs.get(i);
                if(candidate<best){best=candidate;bestHatch=i;}
            }
            if(best>45){
                String path=bestHatch<0?"unreachable":routePath(p,fromHatches.get(bestHatch),f).toString();
                require(false,"every face return mine="+m.mineId()+" ore="+state+" face="+f+" best="+best
                    +" hatchIndex="+bestHatch+" hatchToFace="+path);
            }
            // Retain an individual assertion for every face, no acceptance weakening.
            require(best<=45,"bounded working face "+f);worstFace=Math.max(worstFace,best);
        }
        for(int z:new int[]{-8,8}){
            require(MinePilotCollision.safeFoot(level,p,new MinePilotLayout.Foot(0,106,z)),"old pit ladder base");
            for(int y=53;y<=64;y++)require(MinePilotCollision.ladder(level,p,0,y,z,z<0?"south":"north"),"old pit ladder");
            require(MinePilotCollision.clear(level,p,new MinePilotLayout.Foot(0,130,z)),"old pit ladder top");}
        require(quick<=20&&entry<=32&&mate<=45,"bounded physical paths "+quick+"/"+entry+"/"+mate);
        // Only two marked deep accesses on the upper deck, apart from the intentional ore pit.
        int deep=0;
        for(var a:start.keySet())if(a.feet2()>=129)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int x=a.x()+d[0],z=a.z()+d[1];
            if(Math.abs(x)<=8&&Math.abs(z)<=8)continue;
            var same=new MinePilotLayout.Foot(x,a.feet2(),z);
            if(!MinePilotCollision.clear(level,p,same))continue;
            boolean near=false;
            for(int dy=-1;dy<=1;dy++)if(MinePilotCollision.safeFoot(level,p,new MinePilotLayout.Foot(x,a.feet2()+dy,z))){near=true;break;}
            if(near)continue;
            int drop=99;for(int y=a.feet2()-2;y>=104;y--)if(MinePilotCollision.safeFoot(level,p,new MinePilotLayout.Foot(x,y,z))){drop=a.feet2()-y;break;}
            if(drop<=6)continue;
            require(m.hatches().stream().anyMatch(h->h.top().x()==x&&h.top().z()==z&&h.approach().equals(a)),"unmarked deep drop "+a+" -> "+same);
            deep++;
        }
        require(deep==2,"two marked deep approaches");
        report+="mine="+m.mineId()+" ore="+state+" quick="+quick+" lower="+entry+" peer="+mate+" return="+worst+" worstFace="+worstFace+"\n";
    }
    /** Reconstruct the exact physically traversable shortest route for CI diagnostics.
     * Uses the existing BFS distance map, not an independent relaxed traversal. */
    private static List<MinePilotLayout.Foot> routePath(MinePilotPlan p,Map<MinePilotLayout.Foot,Integer> d,MinePilotLayout.Foot target){
        if(!d.containsKey(target))return List.of();
        var path=new ArrayList<MinePilotLayout.Foot>();var at=target;path.add(at);
        while(d.get(at)>0){
            MinePilotLayout.Foot prev=null;
            scan: for(int[] v:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int dy=-1;dy<=1;dy++){
                var candidate=new MinePilotLayout.Foot(at.x()+v[0],at.feet2()+dy,at.z()+v[1]);
                if(d.getOrDefault(candidate,-1)==d.get(at)-1&&MinePilotCollision.step(level,p,candidate,at)){
                    prev=candidate;break scan;
                }
            }
            if(prev==null)throw new IllegalStateException("cannot reconstruct real path "+at+" distance="+d.get(at));
            at=prev;path.add(at);
        }
        Collections.reverse(path);return List.copyOf(path);
    }
    private static Map<MinePilotLayout.Foot,Integer> dist(MinePilotPlan p,MinePilotLayout.Foot origin,Map<MinePilotLayout.Foot,Boolean> cache){
        var out=new HashMap<MinePilotLayout.Foot,Integer>();var q=new ArrayDeque<MinePilotLayout.Foot>();out.put(origin,0);q.add(origin);
        while(!q.isEmpty()){
            var a=q.remove();
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int dy=-1;dy<=1;dy++){
                var b=new MinePilotLayout.Foot(a.x()+d[0],a.feet2()+dy,a.z()+d[1]);
                if(Math.abs(b.x())<=8&&Math.abs(b.z())<=8||Math.abs(b.x())>13||Math.abs(b.z())>13
                    ||b.feet2()<114||b.feet2()>130||out.containsKey(b))continue;
                if(!cache.computeIfAbsent(b,f->MinePilotCollision.safeFoot(level,p,f))||!MinePilotCollision.step(level,p,a,b))continue;
                out.put(b,out.get(a)+1);q.add(b);}
        }
        return out;
    }
    private static void fail(Throwable x){failed=true;x.printStackTrace();if(job!=null)job.close();if(level!=null){release();unpinEntity(new ChunkPos(ENTITY_POS));}if(server!=null)server.halt(false);}
    public static void stop(ServerStoppingEvent e){if(job!=null)job.close();if(level!=null){release();unpinEntity(new ChunkPos(ENTITY_POS));}}
}
