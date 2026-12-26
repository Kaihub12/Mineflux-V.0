package br.com.mineflux.mine.fresh42;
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

/** Standalone CI-only dedicated smoke in a true, new, localhost empty world.
 * No admission, actual member, player profile, client, economy, old save or production update.
 * Deliberately fault-inject optimistic allocator evidence to test independent runtime vetoes.
 */
public final class Mine42RuntimeSmoke {
    static final String GUARD="MINEFLUX_FRESH42_CI_ONLY";
    static final UUID OWNER=new UUID(42,1), PEER=new UUID(42,2), TICKET_ID=new UUID(42,3), FOREIGN_ENTITY_ID=new UUID(42,4);
    static final Mine42Lease.WorldIdentity WORLD=new Mine42Lease.WorldIdentity(new UUID(42,10),new UUID(42,11),"a".repeat(64));
    static final TicketType<UUID> QA=TicketType.create("mineflux_fresh42_qa",Comparator.<UUID>naturalOrder());
    static final Map<Integer,Mine42Lease.Phase> STATES=new HashMap<>();
    static final Set<ChunkPos> PINS=new LinkedHashSet<>();
    static final int FIRST=1024,FOREIGN_SLOT=FIRST+8*256,ENTITY_SLOT=FIRST+9*256,PRE_REVOKE_SLOT=FIRST+10*256,PARTIAL_SLOT=FIRST+11*256;
    static final BlockPos ENTITY_POS=new BlockPos(ENTITY_SLOT+26,150,26),FOREIGN_POS=new BlockPos(FOREIGN_SLOT+26,150,26);
    static final String PHASE=System.getenv("MINEFLUX_FRESH42_QA_PHASE"),SEEDED="MINE42_SEEDED",READY="MINE42_DEDICATED_OK",REOPEN="MINE42_REOPEN_OK";
    static final StringBuilder report=new StringBuilder();
    static final List<Long> durations=new ArrayList<>();
    static MinecraftServer server;static ServerLevel level;static Mine42World job;static Mine42Lease lease;
    static Mine42Plan plan;static Path work;static int stage,age,assertions,mine,mode,beginAge,paused;static boolean failure;
    static Iterator<BlockPos> mutate;static Map<BlockPos,BlockState> target;
    static final Mine42Lease.Authority AUTH=(l,q)->new Mine42Lease.Snapshot(l,Mine42Lease.WorldMode.FRESH42_READY,WORLD,q,STATES.get(q.chamberX()),true,true);
    static void require(boolean ok,String why){assertions++;if(!ok)throw new IllegalStateException(why);}
    static void rejects(Runnable f,String reason){try{f.run();}catch(IllegalStateException|IllegalArgumentException e){assertions++;return;}throw new IllegalStateException("not rejected "+reason);}
    static Mine42Lease make(int mine,int x){return new Mine42Lease(WORLD,new UUID(42,x+1),OWNER,new UUID(42,x+2),PEER,new UUID(42,x+3),mine,x,Mine42Plan.digest(mine));}
    static void createUnique(Path file,String text)throws IOException{
        Files.createDirectories(file.getParent());
        try(var ch=FileChannel.open(file,StandardOpenOption.WRITE,StandardOpenOption.CREATE_NEW)){
            var buf=ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));while(buf.hasRemaining())ch.write(buf);ch.force(true);}
    }
    static void reserve(Mine42Lease q)throws IOException{
        createUnique(q.marker(level),q.markerText());STATES.put(q.chamberX(),Mine42Lease.Phase.STAGING);
    }
    static void begin(int mine,int x)throws Exception{
        lease=make(mine,x);reserve(lease);job=Mine42World.begin(level,lease,AUTH);beginAge=age;
        require(job.geometryWitness().isEmpty(),"STAGING witness forbidden");
    }
    static void pin(ChunkPos c){if(PINS.add(c))level.getChunkSource().addRegionTicket(QA,c,0,TICKET_ID);}
    static void pin(Mine42Plan p){for(var s:p.sectors())pin(s.chunk());}
    static boolean resident(ChunkPos c){return level.getChunkSource().getChunkNow(c.x,c.z)!=null&&level.areEntitiesLoaded(c.toLong());}
    static boolean resident(){return PINS.stream().allMatch(Mine42RuntimeSmoke::resident);}
    static void release(){for(var c:PINS)level.getChunkSource().removeRegionTicket(QA,c,0,TICKET_ID);PINS.clear();}
    static void close(){if(job!=null){job.close();require(job.geometryWitness().isEmpty(),"closed witness");job=null;}release();}
    static void doTick(){
        long before=System.nanoTime();job.tick();durations.add(System.nanoTime()-before);
        require(job.lastOperations()<=Mine42World.CELL_BUDGET&&job.lastWrites()<=Mine42World.WRITE_BUDGET,"budgets");
        if(job.lastWrites()>0)for(var s:job.plan().sectors())require(resident(s.chunk()),"write without FULL/entities");
    }
    static void complete(String name)throws Exception{
        durations.sort(Long::compare);
        if(!durations.isEmpty())report.append("adapter_tick_ms_p50=").append(durations.get(durations.size()/2)/1e6)
            .append(" p95=").append(durations.get(Math.min(durations.size()-1,(int)(durations.size()*.95)))/1e6)
            .append(" max=").append(durations.getLast()/1e6).append(" samples=").append(durations.size()).append('\n');
        createUnique(work.resolve(name),name+" assertions="+assertions+"\n"+report);
        System.out.println(name+" assertions="+assertions);stage=999;close();server.halt(false);
    }
    static void verifyStatic(Mine42Plan p,int cycle,String state){
        var expected=Mine42Plan.refill(p.lease(),level.getSeed(),cycle);int count=0;
        for(var s:p.sectors())for(var c:s.cells()){
            var pos=c.pos();BlockState want=c.ore()?expected.get(pos):c.state();
            if(c.ore()&&("empty".equals(state)||"half".equals(state)&&((pos.getX()+pos.getY()+pos.getZ())&1)!=0))want=Blocks.AIR.defaultBlockState();
            require(level.getBlockState(pos).equals(want),"live block mismatch "+pos);if(c.ore())count++;
        }
        require(count==3444&&p.ore().keySet().equals(expected.keySet()),"exact 3444");
    }
    static void changeMask(int nextMode,int cycle){
        mode=nextMode;target=Mine42Plan.refill(lease,level.getSeed(),cycle);mutate=target.keySet().iterator();
    }
    static boolean mutateMask() {
        for(int n=0;n<32&&mutate.hasNext();n++){
            var p=mutate.next();require(plan.mineable(p)&&resident(new ChunkPos(p)),"QA ore-only write");
            var want=mode==2||mode==1&&((p.getX()+p.getY()+p.getZ())&1)!=0?Blocks.AIR.defaultBlockState():target.get(p);
            if(!level.getBlockState(p).equals(want))require(level.setBlock(p,want,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"QA write");
        }
        return !mutate.hasNext();
    }
    public static void run(ServerStartedEvent e) {
        server=e.getServer();level=server.getLevel(Mine42Lease.LEVEL);
        try{
            work=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getParent();
            require(server.isDedicatedServer()&&Files.readString(work.resolve("disposable.guard")).equals(GUARD)&&Mine42Lease.WORLD_NAME.equals(server.getWorldData().getLevelName()),"disposable guard");
            require(level!=null&&server.getPlayerList().getPlayerCount()==0,"real empty dimension");
            server.tickRateManager().setTickRate(40.0f); // paced async generation; not a benchmark of gameplay TPS
            if("seed".equals(PHASE)){
                createUnique(server.getWorldPath(LevelResource.ROOT).resolve("mineflux-fresh42.fixture"),make(0,FIRST).worldText());
                pin(new ChunkPos(ENTITY_POS));pin(new ChunkPos(FOREIGN_POS));
                level.getChunkSource().addRegionTicket(QA,new ChunkPos(ENTITY_POS),2,TICKET_ID);stage=-10;return;
            }
            require(Files.readString(work.resolve(SEEDED)).equals(SEEDED),"seed history");
            require(make(0,FIRST).fixture(level),"fixture identity");
            if("reopen".equals(PHASE)){
                require(Files.readString(work.resolve(READY)).startsWith(READY+" assertions="),"previous dedicated pass");mine=0;lease=make(mine,FIRST);plan=Mine42Plan.compile(level,lease);pin(plan);stage=90;return;
            }
            require("verify".equals(PHASE),"explicit phase");
            rejects(()->Mine42World.begin(server.overworld(),make(0,FIRST),AUTH),"wrong dimension");
            rejects(()->Mine42World.begin(level,make(0,FIRST),AUTH),"no marker/authority");
            require(!Files.exists(make(0,FIRST).marker(level)),"adapter creates no reservation");
            require(level.getEntity(FOREIGN_ENTITY_ID)==null,"persisted actor not yet loaded");
            begin(0,ENTITY_SLOT);stage=-3;
        }catch(Throwable x){fail(x);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||failure||stage==999)return;
        try{
            require(server.getPlayerList().getPlayerCount()==0,"no player admitted");if(++age>18000)throw new IllegalStateException("QA deadline stage="+stage+" mine="+mine);
            switch(stage){
              case -10 -> {if(!resident()||!level.isPositionEntityTicking(ENTITY_POS))return;
                  var stand=new ArmorStand(EntityType.ARMOR_STAND,level);stand.setUUID(FOREIGN_ENTITY_ID);stand.setNoGravity(true);stand.moveTo(ENTITY_POS.getX()+.5,ENTITY_POS.getY(),ENTITY_POS.getZ()+.5,0,0);
                  require(level.addFreshEntity(stand),"seed actor");require(level.setBlock(FOREIGN_POS,Blocks.CHEST.defaultBlockState(),Block.UPDATE_CLIENTS),"seed foreign chest");
                  require(level.getBlockEntity(FOREIGN_POS)!=null,"seed foreign BE");createUnique(work.resolve(SEEDED),SEEDED);stage=999;server.halt(false);
              }
              case -3 -> {doTick();require(job.writes()==0,"foreign persisted entity writes");if(job.status()!=Mine42World.Status.HELD)return;
                  require(job.heldTickets()==0&&job.geometryWitness().isEmpty(),"actor HOLD");System.out.println("MINE42_FOREIGN_ENTITY_HELD writes=0 "+job.reason());close();pin(new ChunkPos(ENTITY_POS));stage=-2;
              }
              case -2 -> {if(!resident())return;require(level.getEntity(FOREIGN_ENTITY_ID) instanceof ArmorStand,"foreign actor preserved");release();begin(0,FOREIGN_SLOT);stage=-1;}
              case -1 -> {doTick();require(job.writes()==0,"foreign BE writes");if(job.status()!=Mine42World.Status.HELD)return;
                  require(job.heldTickets()==0&&job.geometryWitness().isEmpty(),"chest HOLD");System.out.println("MINE42_FOREIGN_BE_HELD writes=0 "+job.reason());close();pin(new ChunkPos(FOREIGN_POS));stage=0;}
              case 0 -> {if(!resident())return;require(level.getBlockEntity(FOREIGN_POS)!=null&&level.getBlockState(FOREIGN_POS).is(Blocks.CHEST),"saved BE preserved");release();
                  begin(0,PRE_REVOKE_SLOT);STATES.put(lease.chamberX(),Mine42Lease.Phase.HELD);stage=1;}
              case 1 -> {doTick();require(job.status()==Mine42World.Status.HELD&&job.writes()==0&&job.heldTickets()==0,"before write revocation");System.out.println("MINE42_BEFORE_WRITE_REVOKED writes=0");close();
                  begin(0,PARTIAL_SLOT);stage=2;}
              case 2 -> {doTick();require(job.status()!=Mine42World.Status.HELD,"partial fixture build "+job.reason());if(job.writes()==0)return;
                  paused=job.writes();STATES.put(lease.chamberX(),Mine42Lease.Phase.HELD);stage=3;}
              case 3 -> {doTick();require(job.status()==Mine42World.Status.HELD&&job.writes()==paused&&job.heldTickets()==0,"partial revocation");
                  require(Files.exists(lease.marker(level)),"held reserved");System.out.println("MINE42_PARTIAL_REVOKED retained="+paused);close();mine=0;begin(mine,FIRST+mine*256);stage=10;}
              // One job at a time => entire adapter global writes <=32 per server tick in this smoke.
              case 10 -> {doTick();require(job.status()!=Mine42World.Status.HELD,"build "+mine+" "+job.reason());if(job.status()!=Mine42World.Status.READY)return;
                  require(job.heldTickets()==0&&job.geometryWitness().orElseThrow().digest().equals(lease.digest()),"witness no authority");
                  plan=job.plan();pin(plan);stage=11;}
              case 11 -> {if(!resident())return;verifyStatic(plan,0,"full");verifyRoutes(plan,"full");changeMask(1,0);stage=12;}
              case 12 -> {if(!resident())return;if(!mutateMask())return;verifyStatic(plan,0,"half");verifyRoutes(plan,"half");changeMask(2,0);stage=13;}
              case 13 -> {if(!resident())return;if(!mutateMask())return;verifyStatic(plan,0,"empty");verifyRoutes(plan,"empty");changeMask(0,1);stage=14;}
              case 14 -> {if(!resident())return;if(!mutateMask())return;verifyStatic(plan,1,"full");verifyRoutes(plan,"cycle1");
                  require(job.geometryWitness().isPresent(),"unclosed witness");System.out.println("MINE42_REGEN_QA_OK mine="+mine+" cells=3444 elapsed_ticks="+(age-beginAge));close();
                  if(++mine==8){complete(READY);return;}
                  begin(mine,FIRST+mine*256);stage=10;}
              case 90 -> {if(!resident())return;require(lease.markerMatches(level),"durable marker");verifyStatic(plan,1,"full");verifyRoutes(plan,"reopen");
                  System.out.println("MINE42_RO_REOPEN_OK mine="+mine);release();
                  if(++mine==8){complete(REOPEN);return;}lease=make(mine,FIRST+mine*256);plan=Mine42Plan.compile(level,lease);pin(plan);}
              default -> throw new IllegalStateException("unknown step");
            }
        }catch(Throwable x){fail(x);}
    }
    private static void verifyRoutes(Mine42Plan p,String state){
        var m=p.manifest();var feet=new ArrayList<MinePilotLayout.Foot>(List.of(m.spawn(),m.peerSpawn(),m.quickFace(),m.lowerEntry()));
        feet.addAll(m.exits());feet.addAll(m.rimCandidates());feet.addAll(m.descent());feet.addAll(m.lowerFaces());
        for(var h:m.hatches()){require(Mine42Collision.backedHatch(level,p,h),"backed ladder "+h);feet.add(h.base());feet.add(h.approach());}
        for(var f:feet)require(Mine42Collision.safeFoot(level,p,f),"physical foot "+f);
        for(int i=1;i<m.descent().size();i++)require(Mine42Collision.step(level,p,m.descent().get(i-1),m.descent().get(i)),"ramp no jump step "+i);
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
            System.out.println("MINE42_HATCH_METRIC "+detail);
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
            require(Mine42Collision.safeFoot(level,p,new MinePilotLayout.Foot(0,106,z)),"old pit ladder base");
            for(int y=53;y<=64;y++)require(Mine42Collision.ladder(level,p,0,y,z,z<0?"south":"north"),"old pit ladder");
            require(Mine42Collision.clear(level,p,new MinePilotLayout.Foot(0,130,z)),"old pit ladder top");}
        require(quick<=20&&entry<=32&&mate<=45,"bounded physical paths "+quick+"/"+entry+"/"+mate);
        // Only two marked deep accesses on the upper deck, apart from the intentional ore pit.
        int deep=0;
        for(var a:start.keySet())if(a.feet2()>=129)for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int x=a.x()+d[0],z=a.z()+d[1];
            if(Math.abs(x)<=8&&Math.abs(z)<=8)continue;
            var same=new MinePilotLayout.Foot(x,a.feet2(),z);
            if(!Mine42Collision.clear(level,p,same))continue;
            boolean near=false;
            for(int dy=-1;dy<=1;dy++)if(Mine42Collision.safeFoot(level,p,new MinePilotLayout.Foot(x,a.feet2()+dy,z))){near=true;break;}
            if(near)continue;
            int drop=99;for(int y=a.feet2()-2;y>=104;y--)if(Mine42Collision.safeFoot(level,p,new MinePilotLayout.Foot(x,y,z))){drop=a.feet2()-y;break;}
            if(drop<=6)continue;
            require(m.hatches().stream().anyMatch(h->h.top().x()==x&&h.top().z()==z&&h.approach().equals(a)),"unmarked deep drop "+a+" -> "+same);
            deep++;
        }
        require(deep==2,"two marked deep approaches");
        report.append("mine="+m.mineId()+" ore="+state+" quick="+quick+" lower="+entry+" peer="+mate+" return="+worst+" worstFace="+worstFace+"\n");
    }
    /** Reconstruct the exact physically traversable shortest route for CI diagnostics.
     * Uses the existing BFS distance map, not an independent relaxed traversal. */
    private static List<MinePilotLayout.Foot> routePath(Mine42Plan p,Map<MinePilotLayout.Foot,Integer> d,MinePilotLayout.Foot target){
        if(!d.containsKey(target))return List.of();
        var path=new ArrayList<MinePilotLayout.Foot>();var at=target;path.add(at);
        while(d.get(at)>0){
            MinePilotLayout.Foot prev=null;
            scan: for(int[] v:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int dy=-1;dy<=1;dy++){
                var candidate=new MinePilotLayout.Foot(at.x()+v[0],at.feet2()+dy,at.z()+v[1]);
                if(d.getOrDefault(candidate,-1)==d.get(at)-1&&Mine42Collision.step(level,p,candidate,at)){
                    prev=candidate;break scan;
                }
            }
            if(prev==null)throw new IllegalStateException("cannot reconstruct real path "+at+" distance="+d.get(at));
            at=prev;path.add(at);
        }
        Collections.reverse(path);return List.copyOf(path);
    }
    private static Map<MinePilotLayout.Foot,Integer> dist(Mine42Plan p,MinePilotLayout.Foot origin,Map<MinePilotLayout.Foot,Boolean> cache){
        var out=new HashMap<MinePilotLayout.Foot,Integer>();var q=new ArrayDeque<MinePilotLayout.Foot>();out.put(origin,0);q.add(origin);
        while(!q.isEmpty()){
            var a=q.remove();
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int dy=-1;dy<=1;dy++){
                var b=new MinePilotLayout.Foot(a.x()+d[0],a.feet2()+dy,a.z()+d[1]);
                if(Math.abs(b.x())<=8&&Math.abs(b.z())<=8||Math.abs(b.x())>13||Math.abs(b.z())>13
                    ||b.feet2()<104||b.feet2()>130||out.containsKey(b))continue;
                if(!cache.computeIfAbsent(b,f->Mine42Collision.safeFoot(level,p,f))||!Mine42Collision.step(level,p,a,b))continue;
                out.put(b,out.get(a)+1);q.add(b);}
        }
        return out;
    }
    static void fail(Throwable x){failure=true;x.printStackTrace();if(job!=null)job.close();if(level!=null){release();level.getChunkSource().removeRegionTicket(QA,new ChunkPos(ENTITY_POS),2,TICKET_ID);}if(server!=null)server.halt(false);}
    public static void stop(ServerStoppingEvent e){if(job!=null)job.close();if(level!=null){release();level.getChunkSource().removeRegionTicket(QA,new ChunkPos(ENTITY_POS),2,TICKET_ID);}}
}
