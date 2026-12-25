package br.com.mineflux.perfqa;
import br.com.mineflux.hub.*;
import br.com.mineflux.hub.rebuild.Nexus42StagingRuntime;
import br.com.mineflux.core.world.*;
import br.com.mineflux.perfqa.mixin.ChunkInventory;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import jdk.jfr.Recording;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.util.Unit;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import com.google.gson.*;
import static java.nio.file.StandardOpenOption.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Driver {
 private static final int W=1200,N=6000,K=96;
 private static final TicketType<ChunkPos> PIN=TicketType.create("mf_perf_static",Comparator.comparingLong(ChunkPos::toLong));
 private static final ChunkPos CENTER=new ChunkPos(0,0);
 private static final int[] expected=new int[K]; private static final BlockPos[] positions=new BlockPos[K];
 private static final AtomicReference<String> violation=new AtomicReference<>();
 public static volatile boolean preparing=false;
 private static volatile boolean monitoring=false;
 private static MinecraftServer server; private static ServerLevel hub,stage,selected;
 private static Path dir,journal; private static String wid,mode="prep",phase="idle",run,baseline,baselineFile,plan;
 private static int idx,prepTicks,prepStable,nextAbs,good,attempt; private static long clockTolerance;private static long sum,lastEnd=Long.MIN_VALUE,expectedSum;
 private static Recording rec; private static Timed event;
 private static void require(boolean x,String msg){if(!x)throw new IllegalStateException("NEXUS PERF: "+msg);}
 public static void rejectGen(String why){violation.compareAndSet(null,why);throw new IllegalStateException(why);}
 public static void join(EntityJoinLevelEvent e){quiet("entity joined");}
 public static void leave(EntityLeaveLevelEvent e){quiet("entity left");}
 public static void move(EntityEvent.EnteringSection e){if(monitoring && !e.getNewPos().chunk().equals(e.getOldPos().chunk()))quiet("entity moved between chunks");}
 public static void chunkIn(ChunkEvent.Load e){if(preparing&&e.isNewChunk())rejectGen("newly generated chunk during prep");quiet("chunk load");}
 public static void chunkOut(ChunkEvent.Unload e){quiet("chunk unload");}
 public static void quiet(String why){if(monitoring){violation.compareAndSet(null,why);throw new IllegalStateException("NEXUS PERF quiet guard: "+why);}}
 private static final TicketWitness endWitness=new TicketWitness(Driver::quiet);
 private static final EndSchedule settling=new EndSchedule(why->violation.compareAndSet(null,why));
 private static int absentEndCalls,warmEndCalls;
 private static boolean clear(ChunkInventory.TicketMap stores,TickingTracker sim,long pos){
  // No computeIfAbsent/getTickets: the observer must not create native buckets, even empty ones.
  return !stores.perfQA$tickets().containsKey(pos) && !stores.perfQA$forced().containsKey(pos)
    && !((ChunkInventory.SimulationMap)(Object)sim).perfQA$tickets().containsKey(pos);
 }
 public static <T> void dragonRelease(ServerChunkCache source,TicketType<T> type,ChunkPos pos,int radius,T key){
  if(!monitoring){source.removeRegionTicket(type,pos,radius,key);return;}
  if(!server.isSameThread() || server.getLevel(Level.END)==null || source!=server.getLevel(Level.END).getChunkSource()
      || type!=(Object)TicketType.DRAGON || pos.x!=0 || pos.z!=0 || radius!=9 || key!=Unit.INSTANCE)quiet("foreign End ticket request");
  // The original no-op is admitted exclusively in monitored settling, never warmup/measurement.
  if(!mode.equals("settle"))quiet("native End release outside settling");
  int tick=server.getTickCount();settling.beforeCall(tick);
  DistanceManager dm=source.chunkMap.getDistanceManager();var stores=(ChunkInventory.TicketMap)dm;
  TickingTracker sim=stores.perfQA$simulation();long at=pos.toLong();
  endWitness.open(true,clear(stores,sim,at),dm,sim);
  try{
   source.removeRegionTicket(type,pos,radius,key); // exactly once, identical receiver and arguments
   endWitness.close(clear(stores,sim,at));settling.record(tick);absentEndCalls++;
  }catch(RuntimeException|Error ex){violation.compareAndSet(null,"native End ticket transaction failed");throw ex;}
  finally{endWitness.discard();}
 }
 public static void ticketHead(int layer,Object obj,long pos,Ticket<?> t){
  if(!monitoring)return;
  if(!server.isSameThread())quiet("ticket remove off server thread");
  endWitness.head(layer,obj,t,pos==0L && t.getType()==TicketType.DRAGON && t.getTicketLevel()==24
    && ((ChunkInventory.TicketKey)(Object)t).perfQA$key()==Unit.INSTANCE && !t.isForceTicks());
 }
 public static boolean nativeRemove(int layer,Object obj,SortedArraySet<?> members,Object t){
  if(!monitoring)return members.remove(t);
  if(!server.isSameThread())quiet("native ticket mutation off server thread");
  endWitness.before(layer,obj,t,members.isEmpty());
  boolean removed=members.remove(t); // native call, not a synthetic false
  endWitness.after(layer,obj,t,removed);return removed;
 }
 private static String env(String k){return Objects.requireNonNull(System.getenv("MF_PERF_"+k),k);}
 private static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 private static void fresh(Path path,String s)throws Exception{Path tmp=path.resolveSibling(path.getFileName()+".part");Files.writeString(tmp,s,CREATE_NEW,WRITE);Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE);}
 private static String digestInventory(MinecraftServer s)throws Exception{
  TreeSet<String> rows=new TreeSet<>();
  for(ServerLevel l:s.getAllLevels()){
   String id=l.dimension().location().toString();rows.add("D|"+id);
   for(var e:((ChunkInventory.TicketMap)l.getChunkSource().chunkMap.getDistanceManager()).perfQA$tickets().long2ObjectEntrySet())
    for(var ticket:e.getValue()){
     Object key=((ChunkInventory.TicketKey)(Object)ticket).perfQA$key();
     String repr=String.valueOf(key);require(!repr.matches(".*@[0-9a-fA-F]{1,16}$"),"noncanonical ticket key; cannot compare");
     require(rows.add("T|"+id+"|"+e.getLongKey()+"|"+ticket.getType()+"|"+ticket.getTicketLevel()+"|"+key.getClass().getName()+"|"+repr),"duplicate ticket identity");
    }
   for(var h:((ChunkInventory)l.getChunkSource().chunkMap).perfQA$holders()){
    var pos=h.getPos();var c=l.getChunkSource().getChunkNow(pos.x,pos.z);
    if(c!=null)rows.add("C|"+id+"|"+pos.x+"|"+pos.z+"|"+h.getFullStatus()+"|"+(h.getTickingChunk()!=null)+"|"+h.getEntityTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()+"|"+l.areEntitiesLoaded(pos.toLong()));
   }
   for(var e:l.getAllEntities())rows.add("E|"+id+"|"+e.getUUID()+"|"+net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())+"|"+e.chunkPosition().toLong());
  }
  byte[] data=String.join("\n",rows).getBytes(UTF_8);String sig=sha(data);
  Path p=dir.resolve("layout-"+sig+".txt");if(!Files.exists(p))Files.write(p,data,CREATE_NEW);return sig;
 }
 private static int sample(ServerLevel l,int k){BlockPos p=positions[k];int cx=p.getX()>>4,cz=p.getZ()>>4;
  LevelChunk c=l.getChunkSource().getChunkNow(cx,cz);require(c!=null&&c.getPos().x==cx&&c.getPos().z==cz,"unresident/wrong chunk");return Block.getId(c.getBlockState(p));}
 private static final long FNV=0xcbf29ce484222325L;
 private static long advance(long h,int k,int state){return (h^(((long)k<<32)|(state&0xffffffffL)))*0x100000001b3L;}
 private static long reference(int count){long h=FNV;for(int t=0;t<count;t++)for(int j=0;j<K;j++){int k=(j*37+t)%K;h=advance(h,k,expected[k]);}return h;}
 private static boolean ready(){for(ServerLevel l:List.of(hub,stage))for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++)
  if(l.getChunkSource().getChunkNow(x,z)==null||!l.areEntitiesLoaded(ChunkPos.asLong(x,z)))return false;return true;}
 private static void verify(MinecraftServer s)throws Exception{
  require(violation.get()==null,"contamination "+violation.get());require(s.getPlayerList().getPlayerCount()==0&&!Nexus42StagingRuntime.qaBusy(s),"player or migration work");
  require(sha(Files.readAllBytes(journal)).equals(baselineFile),"journal changed");
  require(digestInventory(s).equals(baseline),"cross-phase all-dimension residency/entity identity changed");
  require(HubData.get(hub).version()==41&&HubManager.isCurrentHub(hub)&&!HubManager.isCurrentHub(stage),"active world changed");
 }
 public static void start(ServerStartedEvent e){try{
  var s=e.getServer();require(Boolean.getBoolean("mineflux.perf.fixture")&&s.isDedicatedServer()&&s.isSameThread(),"dedicated-only");
  dir=Path.of(".").toRealPath();run=env("RUN");UUID.fromString(run);
  require(dir.equals(Path.of(env("DIR")).toRealPath())&&dir.getFileName().toString().equals("run-"+run)&&dir.getParent().getFileName().toString().startsWith("nexus-perf-")&&Files.readString(dir.resolve("perf.guard")).equals(run+"\n"),"disposable run guard");
  Path save=s.getWorldPath(LevelResource.ROOT).toRealPath();require(save.equals(dir.resolve("world"))&&!Files.isSymbolicLink(save),"world escape/override");
  hub=s.getLevel(HubManager.HUB);stage=s.getLevel(Nexus42StagingRuntime.DIMENSION);
  require(hub!=null&&stage!=null&&HubData.get(hub).version()==41&&HubManager.isCurrentHub(hub)&&!HubManager.isCurrentHub(stage)&&s.getPlayerList().getPlayerCount()==0,"unexpected hub/staging/player selection");
  String arm=env("ARM");require(Set.of("A","B").contains(arm),"unknown arm");selected="A".equals(arm)?hub:stage;
  var snap=new NexusJournalStore(save.resolve("data")).read().orElseThrow();require(snap.phase()==NexusMigrationJournal.Phase.READY&&snap.verification()==NexusMigrationJournal.Verification.REOPEN&&snap.verified()==110&&snap.committed()==110,"need genuine READY REOPEN 110/110");
  journal=save.resolve("data/mineflux_nexus_v2_migration.journal");baselineFile=sha(Files.readAllBytes(journal));require(baselineFile.equals(env("JOURNAL_SHA")),"journal pin");plan=snap.plan().digest();
  for(int i=0;i<K;i++){int x=i%12-6,z=i/12-4;positions[i]=new BlockPos(x,63+(i%3),z);}
  // Fixed, equal bootstrap leases for both dims, ONCE, after offline existing-region preflight.
  // No renewals, synchronous getChunk, forceload commands or tickets during warmup/measurement.
  clockTolerance=ClockCalibration.capture(dir.resolve("calibration.jfr"));
  preparing=true;for(ServerLevel l:List.of(hub,stage))l.getChunkSource().addRegionTicket(PIN,CENTER,2,CENTER);
  server=s;
 }catch(Exception ex){throw new IllegalStateException("QA start failed",ex);}}
 public static void head(MinecraftServer s){if(server!=s||!mode.equals("measure"))return;
  require(s.getTickCount()==nextAbs+idx&&event==null&&violation.get()==null,"bad HEAD sequence");
  Timed ev=new Timed();require(ev.isEnabled(),"JFR disabled");ev.window=wid;ev.phase=phase;ev.index=idx+1;ev.absoluteTick=s.getTickCount();
  ev.outerStart=System.nanoTime();ev.begin();ev.monoStart=System.nanoTime();require(ev.monoStart>=lastEnd,"overlapping monotonic intervals");event=ev;
 }
 private static void workload(){if(!phase.equals("probe"))return;for(int j=0;j<K;j++){int k=(j*37+idx)%K;attempt++;
   int state=sample(selected,k);require(state==expected[k],"baseline cell changed");good++;sum=advance(sum,k,state);}}
 private static void reset(){idx=good=attempt=absentEndCalls=0;sum=FNV;}
 private static void checkWork(int ticks){int target=phase.equals("probe")?K*ticks:0;
  require(absentEndCalls==0,"native End call in warm/measure");
  require(attempt==target&&good==target&&sum==(phase.equals("probe")?expectedSum:FNV),"probe accounting/checksum drift");}
 private static void arm(MinecraftServer s)throws Exception{
  verify(s);reset();expectedSum=phase.equals("probe")?reference(N):FNV;
  rec=new Recording();rec.enable(Timed.class).withoutStackTrace().withThreshold(Duration.ZERO);rec.setToDisk(true);rec.start();
  wid=env(phase.toUpperCase(Locale.ROOT));nextAbs=s.getTickCount();
  require(nextAbs==EndSchedule.END+W+(phase.equals("probe")?N+W:0),"wrong fixed window start");
  var t=Thread.currentThread();var info=new JsonObject();
  info.addProperty("firstAbsoluteTick",nextAbs);info.addProperty("javaThreadId",t.threadId());info.addProperty("osThreadId",Long.parseLong(Path.of("/proc/thread-self").toRealPath().getFileName().toString()));
  info.addProperty("javaThreadName",t.getName());info.addProperty("heapMaxBytes",Runtime.getRuntime().maxMemory());info.addProperty("seed",Long.toString(s.overworld().getSeed()));
  info.addProperty("planSha256",plan);info.addProperty("residentLayoutSha256",baseline);info.addProperty("pid",ProcessHandle.current().pid());var runtime=new JsonObject();runtime.addProperty("version",Runtime.version().toString());runtime.addProperty("vendor",System.getProperty("java.vendor"));runtime.addProperty("javaHome",System.getProperty("java.home"));runtime.addProperty("viewDistance",s.getPlayerList().getViewDistance());runtime.addProperty("simulationDistance",s.getPlayerList().getSimulationDistance());runtime.addProperty("processors",Runtime.getRuntime().availableProcessors());runtime.addProperty("heap",Runtime.getRuntime().maxMemory());runtime.add("arguments",new Gson().toJsonTree(java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()));info.add("runtime",runtime);info.addProperty("clockToleranceNs",clockTolerance);
  fresh(dir.resolve(phase+".arm"),info.toString());
  // External controller seals its own metadata, timestamps and hashes before allowing NEXT HEAD.
  long until=System.nanoTime()+Duration.ofSeconds(20).toNanos();Path pin=dir.resolve(phase+".go");
  while(!Files.exists(pin)&&System.nanoTime()<until)Thread.sleep(10);
  require(Files.isRegularFile(pin)&&Files.readString(pin).strip().equals(sha(Files.readAllBytes(dir.resolve(phase+".expected.json")))),"no independent pinned expectation");
  mode="measure";
 }
 public static void tail(MinecraftServer s){if(server!=s)return;try{
  if(violation.get()!=null)throw new IllegalStateException("contaminated: "+violation.get());
  require(s.isSameThread()&&s.getPlayerList().getPlayerCount()==0&&!Nexus42StagingRuntime.qaBusy(s),"unexpected player, job or thread");
  if(mode.equals("prep")){
   require(++prepTicks<=1800,"residency never stabilized");
   require(s.getTickCount()<=EndSchedule.ALIGN,"resident preparation missed settling alignment");
   if(!ready()){prepStable=0;return;}if(++prepStable<100)return;
   baseline=digestInventory(s);for(int i=0;i<K;i++)expected[i]=sample(selected,i);
   if(Arrays.stream(expected).distinct().count()<2)throw new IllegalStateException("degenerate probe all same state");
   fresh(dir.resolve("state-ids.json"),new Gson().toJson(expected));
   settling.begin(s.getTickCount());
   preparing=false;monitoring=true;mode="settle";reset();return;
  }
  if(mode.equals("settle")){
   settling.finishTick(s.getTickCount());
   if(!settling.done())return;
   verify(s);require(ready(),"lost residency in settling");
   for(int i=0;i<K;i++)require(sample(selected,i)==expected[i],"settled state changed");
   require(absentEndCalls==settling.releases.size(),"native End witness count drift");
   var receipt=new JsonObject();receipt.addProperty("schema","mineflux-end-settle/v1");receipt.addProperty("runId",run);
   receipt.addProperty("guardStartTick",settling.start);receipt.addProperty("settleEndTick",s.getTickCount());
   receipt.add("releaseTicks",new Gson().toJsonTree(settling.releases));receipt.add("quietTicks",new Gson().toJsonTree(settling.quiet));
   receipt.addProperty("residentLayoutSha256",baseline);receipt.addProperty("journalSha256",baselineFile);
   fresh(dir.resolve("settle.done"),receipt.toString());
   mode="warm";reset();return;
  }
  workload(); // real block read inside server tick, before Timed.end()
  if(mode.equals("measure")){
   Timed ev=event;require(ev!=null,"missing HEAD");ev.monoEnd=System.nanoTime();ev.end();ev.outerEnd=System.nanoTime();ev.tickDuration=ev.monoEnd-ev.monoStart;lastEnd=ev.monoEnd;
   ev.heapUsed=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();require(ev.tickDuration>0,"empty tick");ev.commit();event=null;
   if(++idx<N)return;checkWork(N);rec.stop();rec.dump(dir.resolve(phase+".jfr"));rec.close();rec=null;
   verify(s);var done=new JsonObject();done.addProperty("attempts",attempt);done.addProperty("successes",good);done.addProperty("checksum",Long.toUnsignedString(sum,16));done.addProperty("postLayout",baseline);done.addProperty("ticks",idx);done.addProperty("absentEndReleases",absentEndCalls);done.addProperty("warmAbsentEndReleases",warmEndCalls);
   fresh(dir.resolve(phase+".done"),done.toString());
   if(phase.equals("probe")){monitoring=false;for(ServerLevel l:List.of(hub,stage))l.getChunkSource().removeRegionTicket(PIN,CENTER,2,CENTER);
    server=null;fresh(dir.resolve("passed"),run+"\n");s.halt(false);return;}
   phase="probe";mode="warm";reset();expectedSum=reference(W);return;
  }
  require(mode.equals("warm"),"invalid phase");if(++idx==W){checkWork(W);warmEndCalls=absentEndCalls;arm(s);}
 }catch(Exception ex){throw new IllegalStateException("QA runtime failed",ex);}}
}

/** Witness only. Never removes tickets or changes game/benchmark state. One instance per server JVM.
 * Only native witnesses issued on the original synchronous EndDragonFight call may finish this protocol.
 * Any unexpected context/entry/result is a latched rejection, not an ignored call. */
final class TicketWitness {
 private final java.util.function.Consumer<String> reject;
 private Object distance,simulation,ticket; private int step; private Thread owner;
 public TicketWitness(java.util.function.Consumer<String> reject){this.reject=reject;}
 private void check(boolean ok,String why){if(!ok){reject.accept("ticket witness: "+why);throw new IllegalStateException(why);}}
 public void open(boolean exactSource,boolean clear,Object dm,Object sim){
  check(step==0 && exactSource && clear && dm!=null && sim!=null && dm!=sim,"unexpected origin, nonempty store or nested call");
  owner=Thread.currentThread();distance=dm;simulation=sim;step=1;
 }
 private void entry(int layer,Object obj,int base){
  check(owner==Thread.currentThread() && (layer==0||layer==1) && step==base+3*layer
    && obj==(layer==0?distance:simulation),"foreign/out of order native hook");
 }
 public void head(int layer,Object obj,Object t,boolean exact){
  entry(layer,obj,1);check(exact&&t!=null&&(layer==0||t==ticket),"ticket identity/position/force mismatch");
  if(layer==0)ticket=t;step++;
 }
 public void before(int layer,Object obj,Object t,boolean empty){
  entry(layer,obj,2);check(ticket==t && empty,"target set has members or ticket changed");step++;
 }
 public void after(int layer,Object obj,Object t,boolean removed){
  entry(layer,obj,3);check(ticket==t&&!removed,"native remove returned true or wrong ticket");step++;
 }
 public void close(boolean clear){
  check(owner==Thread.currentThread()&&step==7&&clear,"missing native results or changed stores");
 }
 public void discard(){step=0;owner=null;distance=simulation=ticket=null;}
}

/** Pure schedule checker for actual native witnesses, NOT a simulation of the dragon.
 * tickServer increments its counter before world ticks. For a playerless,
 * unforced 1.21.1 End, ServerLevel.emptyTime++ < 300 includes tick 300.
 * Divergence of readiness, tick counts or the native sequence refuses the run.
 */
final class EndSchedule {
 static final int ALIGN=200,CUTOFF=300,END=400,MIN_READY=100;
 final java.util.ArrayList<Integer> releases=new java.util.ArrayList<>(),quiet=new java.util.ArrayList<>();
 int start=-1;private int next=-1;private boolean witnessed;
 private final java.util.function.Consumer<String> reject;
 EndSchedule(java.util.function.Consumer<String> reject){this.reject=reject;}
 private void check(boolean ok,String why){if(!ok){reject.accept("End settling: "+why);throw new IllegalStateException("NEXUS PERF End settling: "+why);}}
 void begin(int tick){
  check(start==-1 && MIN_READY<=tick && tick<=ALIGN,"late/invalid preparation");start=tick;next=tick+1;
 }
 void beforeCall(int tick){
  check(start!=-1 && tick==next && tick<=CUTOFF && !witnessed,"unexpected or repeated native release");
 }
 void record(int tick){beforeCall(tick);releases.add(tick);witnessed=true;}
 void finishTick(int tick){
  check(start!=-1 && tick==next && tick<=END,"missing/extra/out-of-order tick");
  check(witnessed==(tick<=CUTOFF),"missing release or contaminated quiet tick");
  if(tick>CUTOFF)quiet.add(tick);
  witnessed=false;next++;
 }
 boolean done(){return next==END+1;}
}
