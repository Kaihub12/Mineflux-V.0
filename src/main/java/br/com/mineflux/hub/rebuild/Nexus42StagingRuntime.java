package br.com.mineflux.hub.rebuild;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubStorageProtection;
import br.com.mineflux.core.world.*;
import br.com.mineflux.core.world.NexusMigrationJournal.*;
import br.com.mineflux.core.world.NexusWorldContract.Evidence;
import br.com.mineflux.hub.HiddenNexusData;
import br.com.mineflux.hub.HubManager;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** QA-only explicit staging; no active pointer, services, rewards, or legacy terrain writes. */
public final class Nexus42StagingRuntime {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,MineFlux.id("nexus_v2"));
    private static final String OWNER="mineflux_nexus42.owner";
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_nexus42_stage",Comparator.comparingLong(ChunkPos::toLong),100);
    private static final Map<MinecraftServer,Job> jobs=new WeakHashMap<>();
    private static final Map<MinecraftServer,CompletableFuture<Nexus42Backup.Verified>> pending=new WeakHashMap<>();
    private static final Map<MinecraftServer,String> notices=new WeakHashMap<>();
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"MineFlux-Nexus42-ReadOnlyIO");t.setDaemon(true);return t;});
    private enum Pass { PRE_SCAN,WRITE,POST_SCAN,DISK }
    private static final class Job {
        final ServerLevel level;final Nexus42GeometryAdapter.PlanData plan;final NexusJournalStore journal;
        final Nexus42Backup.Verified backup;final DiscoveryMigrationLedger.Source source;
        Snapshot snapshot;Pass pass=Pass.PRE_SCAN;Nexus42GeometryAdapter.ScanCursor scan=Nexus42GeometryAdapter.ScanCursor.start();
        int cursor,wait,verifyCursor;ChunkPos ticket;boolean sourceCheck=true;
        CompletableFuture<Boolean> disk;CompletableFuture<Nexus42Backup.Verified> finalBackup;
        // Distinct per-phase/sector retry budgets survive ticket WAIT,
        // visitor pauses and verification cursor rewind.
        final Nexus42RegionExtent.RetryBudget buildRetry,verifyRetry;
        Job(ServerLevel l,Nexus42GeometryAdapter.PlanData p,NexusJournalStore j,Nexus42Backup.Verified b,DiscoveryMigrationLedger.Source src,Snapshot s){
            level=l;plan=p;journal=j;backup=b;source=src;snapshot=s;
            buildRetry=new Nexus42RegionExtent.RetryBudget(p.sectorCount());verifyRetry=new Nexus42RegionExtent.RetryBudget(p.sectorCount());
            if(s.phase()==Phase.VERIFYING)pass=Pass.POST_SCAN;
        }
        int sector(){return snapshot.phase()==Phase.BUILDING?snapshot.committed():verifyCursor;}
    }
    private Nexus42StagingRuntime(){}
    public static boolean dimension(Level l){return l!=null&&DIMENSION.equals(l.dimension());}
    public static boolean qaBusy(MinecraftServer s){return qa()&&(jobs.containsKey(s)||pending.containsKey(s));}
    public static boolean qa(){return Boolean.getBoolean("mineflux.nexus42.staging.qa");}
    public static Optional<Snapshot> qaJournal(MinecraftServer s)throws IOException{
        if(!qa()||!s.isSameThread())return Optional.empty();return new NexusJournalStore(root(s).resolve("data")).read();
    }
    public static void register(IEventBus bus){
        if(!qa())return;
        bus.addListener((RegisterCommandsEvent e)->e.getDispatcher().register(Commands.literal("mf_nexus42")
                .requires(s->s.hasPermission(4)&&s.getEntity()==null)
                .then(Commands.literal("status").executes(c->status(c.getSource())))
                .then(Commands.literal("stage").executes(c->start(c.getSource())))
                .then(Commands.literal("pause").executes(c->{stop(c.getSource().getServer());notices.put(c.getSource().getServer(),"PAUSED; same backup required");return status(c.getSource());}))));
        bus.addListener((ServerTickEvent.Post e)->tick(e.getServer()));
        bus.addListener((ServerStoppedEvent e)->stop(e.getServer()));
    }
    private static int status(CommandSourceStack c){
        var s=c.getServer();var j=jobs.get(s);
        String text=j!=null?j.snapshot.phase()+" "+j.snapshot.committed()+"/"+j.plan.sectorCount()+" checked "+j.snapshot.verified():
                pending.containsKey(s)?"VERIFYING BACKUP":notices.getOrDefault(s,"IDLE; no automatic conversion");
        c.sendSuccess(()->Component.literal("Nexus42: "+text),false);return 1;
    }
    private static int start(CommandSourceStack c){
        var s=c.getServer();if(!qa()||!idle(s)||qaBusy(s)){
            c.sendFailure(Component.literal("Nexus42: console/empty server and one staging job only"));return 0;}
        Path w=root(s);pending.put(s,verifyBackup(w));return status(c);
    }
    private static CompletableFuture<Nexus42Backup.Verified> verifyBackup(Path world){
        return CompletableFuture.supplyAsync(()->{try{return Nexus42Backup.verify(world);}catch(IOException e){throw new CompletionException(e);}},IO);
    }
    private static Path root(MinecraftServer s){return s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();}
    private static Path storage(ServerLevel l){return DimensionType.getStorageFolder(DIMENSION,root(l.getServer()));}
    private static Path claims(Path w){return DimensionType.getStorageFolder(HubManager.HUB,w).resolve("data/mineflux_hidden_nexus.dat");}
    private static boolean idle(MinecraftServer s){return s.isSameThread()&&s.getPlayerList().getPlayers().isEmpty();}
    private static void pathSafe(Path p)throws IOException{for(p=p.toAbsolutePath().normalize();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Untrusted storage path");}
    private static String mark(Snapshot s){return s.world()+"\n"+s.nonce()+"\n"+s.plan().digest()+"\n"+s.ledgerDigest()+"\n";}
    private static Path owner(ServerLevel l){return storage(l).resolve("data").resolve(OWNER);}
    private static boolean ownerValid(ServerLevel l,Snapshot s)throws IOException{
        Path p=owner(l);pathSafe(p);return Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)<=512&&Files.readString(p).equals(mark(s));
    }
    private static void createOwner(ServerLevel l,Snapshot s)throws IOException{
        Path p=owner(l);pathSafe(p);Files.createDirectories(p.getParent());
        try(var fd=FileChannel.open(p,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            var buf=java.nio.ByteBuffer.wrap(mark(s).getBytes(java.nio.charset.StandardCharsets.US_ASCII));while(buf.hasRemaining())fd.write(buf);fd.force(true);
        }
        if(!ownerValid(l,s))throw new IOException("Owner read-back");
    }
    private static Evidence evidence(Nexus42Backup.Verified b,NexusWorldContract.StorageEvidence storage){
        return new Evidence(b.consent().worldId(),NexusWorldContract.LegacyEvidence.PRESENT,storage,true,true,b.digest(),NexusWorldContract.Choice.ACCEPTED,true,true);
    }
    private static boolean blankLive(ServerLevel l,Nexus42GeometryAdapter.PlanData p){
        if(!l.players().isEmpty()||l.getAllEntities().iterator().hasNext())return false;
        for(int i=0;i<p.sectorCount();i++){var c=p.chunkAt(i);if(l.getChunkSource().getChunkNow(c.x,c.z)!=null&&!p.blankLoaded(l,i))return false;}
        return true;
    }
    private static Job prepare(MinecraftServer s,Nexus42Backup.Verified b)throws IOException{
        if(!idle(s)||!Nexus42Backup.readConsent(root(s)).equals(b.consent()))throw new IOException("Consent or idle changed");
        var legacy=s.getLevel(HubManager.HUB);var l=s.getLevel(DIMENSION);
        if(legacy==null||l==null||!HubManager.isCurrentHub(legacy))throw new IOException("Verified legacy 40/41 and staging dimension required");
        pathSafe(storage(l));
        var src=HiddenNexusData.readVerifiedLegacy(claims(b.snapshot()));
        if(!src.ready()||!src.equals(HiddenNexusData.readVerifiedLegacy(claims(root(s))))||!HiddenNexusData.matchesLiveLegacy(legacy,src))
            throw new IOException("Legacy source unverifiable/changed");
        var p=Nexus42GeometryAdapter.prepare();var journal=new NexusJournalStore(root(s).resolve("data"));
        Snapshot snap=journal.read().orElse(null);
        if(snap==null){
            if(!HubStorageProtection.virginStorage(storage(l))||!Files.notExists(owner(l),LinkOption.NOFOLLOW_LINKS)||!blankLive(l,p))
                throw new IOException("Nonempty or unknown staging");
            snap=journal.reserve(evidence(b,NexusWorldContract.StorageEvidence.VERIFIED_EMPTY),p.planIdentity(),b.consent().nonce(),src);
            createOwner(l,snap); // crash in between => no owner => HOLD, never write
        }else{
            if(!NexusMigrationJournal.matches(snap,b.consent().worldId(),p.planIdentity(),b.consent().nonce())||snap.origin()!=Origin.EXISTING_AUTHORIZED
                ||!snap.backupDigest().equals(b.digest())||!snap.ledgerDigest().equals(src.digest())||!ownerValid(l,snap)||snap.phase()==Phase.HOLD)
                throw new IOException("Held/unknown identity");
            if(snap.phase()==Phase.READY){var next=NexusMigrationJournal.reopen(snap);if(!journal.compareAndSet(snap,next))throw new IOException("Reopen conflict");snap=next;}
        }
        return new Job(l,p,journal,b,src,snap);
    }
    private static void transition(Job j,Snapshot next)throws IOException{
        if(!j.journal.compareAndSet(j.snapshot,next))throw new IOException("Journal conflict");j.snapshot=next;
    }
    private static void release(Job j){
        if(j.ticket!=null){j.level.getChunkSource().removeRegionTicket(TICKET,j.ticket,1,j.ticket);j.ticket=null;}
    }
    private static void reset(Job j,Pass pass){j.pass=pass;j.scan=Nexus42GeometryAdapter.ScanCursor.start();j.cursor=0;j.wait=0;}
    private static boolean renew(Job j,int i){
        var c=j.plan.chunkAt(i);if(!c.equals(j.ticket)){release(j);j.ticket=c;}
        j.level.getChunkSource().addRegionTicket(TICKET,c,1,c);return j.level.getChunkSource().getChunkNow(c.x,c.z)!=null;
    }
    private static boolean trusted(Job j)throws IOException{
        var s=j.level.getServer();return idle(s)&&ownerValid(j.level,j.snapshot)&&Nexus42Backup.readConsent(root(s)).equals(j.backup.consent())
                &&j.snapshot.equals(j.journal.read().orElse(null));
    }
    private static void checkSource(Job j)throws IOException{
        var s=j.level.getServer();var legacy=s.getLevel(HubManager.HUB);
        if(legacy==null||!j.source.equals(HiddenNexusData.readVerifiedLegacy(claims(root(s))))||!HiddenNexusData.matchesLiveLegacy(legacy,j.source))
            throw new IOException("Legacy claim source changed");
    }
    private static void stop(MinecraftServer s){
        var p=pending.remove(s);if(p!=null)p.cancel(false);
        Job j=jobs.remove(s);if(j!=null){release(j);if(j.disk!=null)j.disk.cancel(false);if(j.finalBackup!=null)j.finalBackup.cancel(false);}
    }
    private static void hold(MinecraftServer s,Job j,String reason){
        try{if(j!=null&&j.snapshot.phase()!=Phase.HOLD)transition(j,NexusMigrationJournal.hold(j.snapshot,HoldReason.IO));}catch(IOException|RuntimeException ignored){}
        stop(s);notices.put(s,"HOLD: "+reason);com.mojang.logging.LogUtils.getLogger().warn("MineFlux Nexus42 HOLD: {}",reason);
    }
    private static Pass afterWait(Job j){
        // Once the authored cells have been applied, loss of a ticket or an
        // unstable disk sample must revalidate exact content, never write again.
        return j.snapshot.phase()==Phase.BUILDING&&j.pass!=Pass.POST_SCAN&&j.pass!=Pass.DISK?Pass.PRE_SCAN:Pass.POST_SCAN;
    }
    private static void pauseForVisitors(Job j){
        release(j);j.sourceCheck=true;
        if(j.disk!=null){j.disk.cancel(false);j.disk=null;}if(j.finalBackup!=null){j.finalBackup.cancel(false);j.finalBackup=null;}
        if(j.snapshot.phase()==Phase.VERIFYING)j.verifyCursor=0;
        reset(j,afterWait(j));
    }
    private static void tick(MinecraftServer s){
        var pendingJob=pending.get(s);
        if(pendingJob!=null&&pendingJob.isDone()){
            pending.remove(s);try{jobs.put(s,prepare(s,pendingJob.join()));}catch(Exception e){hold(s,null,e.getMessage());}
        }
        Job j=jobs.get(s);if(j==null)return;
        if(!idle(s)){pauseForVisitors(j);return;}
        try{
            if(!trusted(j))throw new IOException("Lost identity");if(j.sourceCheck){checkSource(j);j.sourceCheck=false;}
            Phase phase=j.snapshot.phase();
            if(phase==Phase.RESERVED){transition(j,NexusMigrationJournal.begin(j.snapshot));reset(j,Pass.PRE_SCAN);return;}
            if(phase==Phase.BUILDING&&j.snapshot.committed()==j.plan.sectorCount()){
                transition(j,NexusMigrationJournal.beginVerify(j.snapshot));release(j);reset(j,Pass.POST_SCAN);return;
            }
            if(phase==Phase.VERIFYING&&j.verifyCursor==j.plan.sectorCount()){
                if(j.snapshot.verified()!=j.plan.sectorCount())throw new IOException("Verification cursor conflict");
                if(j.finalBackup==null){j.finalBackup=verifyBackup(root(s));return;}if(!j.finalBackup.isDone())return;
                if(!j.backup.equals(j.finalBackup.join()))throw new IOException("Backup changed");
                checkSource(j);transition(j,NexusMigrationJournal.ready(j.snapshot,j.source.digest(),true,true));
                stop(s);notices.put(s,"GEOMETRY READY; INACTIVE, no admission or switch");return;
            }
            if(phase!=Phase.BUILDING&&phase!=Phase.VERIFYING)throw new IOException("Unexpected state");
            int i=j.sector();
            if(!renew(j,i)){
                if(++j.wait>600)throw new IOException("Ticket timeout");if(j.disk!=null){j.disk.cancel(false);j.disk=null;}
                j.pass=afterWait(j);j.scan=Nexus42GeometryAdapter.ScanCursor.start();j.cursor=0;return;
            }
            if(j.pass==Pass.PRE_SCAN||j.pass==Pass.POST_SCAN){
                boolean buildable=j.pass==Pass.PRE_SCAN;
                var check=j.plan.scan(j.level,i,j.scan,Nexus42GeometryAdapter.MAX_OPERATIONS,buildable);j.scan=check.cursor();
                switch(check.status()){
                    case WAIT->{if(++j.wait>600)throw new IOException("Load timeout");return;}
                    case FOREIGN->throw new IOException(check.detail());
                    case CONTINUE->{j.wait=0;return;}
                    case EXACT->{
                        if(buildable){reset(j,Pass.WRITE);return;}
                        var states=new HashMap<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>();
                        var signs=new HashMap<net.minecraft.core.BlockPos,CompoundTag>();
                        for(var cell:j.plan.sector(i).cells()){
                            states.put(cell.pos(),cell.state());
                            if(cell.signKey()!=null){
                                var be=j.level.getBlockEntity(cell.pos());if(be==null)throw new IOException("Missing sign");
                                signs.put(cell.pos(),be.saveWithFullMetadata(j.level.registryAccess()));
                            }
                        }
                        if(phase==Phase.BUILDING)j.level.getChunkSource().save(true);
                        var proof=new Nexus42RegionProof.Proof(j.plan.chunkAt(i),states,signs);Path dim=storage(j.level);
                        j.disk=CompletableFuture.supplyAsync(()->{try{return Nexus42RegionProof.verify(dim,proof);}catch(IOException e){throw new CompletionException(e);}},IO);
                        j.pass=Pass.DISK;return;
                    }
                }
            }
            if(j.pass==Pass.WRITE){
                var step=j.plan.apply(j.level,i,j.cursor,Nexus42GeometryAdapter.MAX_OPERATIONS,(sector,observation)->
                        idle(s)&&NexusWorldContract.nexusBuilderWrite(DIMENSION.location().toString(),j.snapshot,
                                evidence(j.backup,NexusWorldContract.StorageEvidence.RESERVED_BY_OUR_JOURNAL),j.plan.planIdentity(),
                                j.backup.consent().nonce(),j.source.digest(),sector,observation));
                switch(step.status()){
                    case WAIT->reset(j,Pass.PRE_SCAN);case FOREIGN->throw new IOException(step.detail());case CONTINUE->j.cursor=step.cursor();case EXACT->reset(j,Pass.POST_SCAN);
                }
                return;
            }
            if(j.pass==Pass.DISK){
                if(j.disk==null)throw new IOException("Missing disk proof");if(!j.disk.isDone())return;
                var retry=phase==Phase.BUILDING?j.buildRetry:j.verifyRetry;
                boolean exact;
                try{exact=j.disk.join();}
                catch(CompletionException e){
                    if(!retry.take(i,e))throw e; // corruption, unknown error or exhausted: HOLD
                    j.disk=null;j.sourceCheck=true;
                    com.mojang.logging.LogUtils.getLogger().warn("Nexus42 unstable persisted sector {} phase={} retry={}/{}; full strict rescan: {}",
                        i,phase,retry.attempts(i),Nexus42RegionExtent.MAX_DISK_RETRIES,e.getCause().getMessage());
                    reset(j,Pass.POST_SCAN);return; // no journal/verification cursor advance; no write
                }
                if(!exact)throw new IOException("Persisted sector mismatch "+i);j.disk=null;
                checkSource(j);var proof=new SectorEvidence(true,true,true,true);
                if(phase==Phase.BUILDING)transition(j,NexusMigrationJournal.commitSector(j.snapshot,i,proof));
                else{
                    // Always reverify from ZERO this JVM; retain verified cursor only to preserve CAS monotonicity.
                    if(i==j.snapshot.verified())transition(j,NexusMigrationJournal.verifySector(j.snapshot,i,proof));
                    else if(i>j.snapshot.verified())throw new IOException("Verification cursor skipped");
                    j.verifyCursor++;
                }
                retry.verified(i);release(j);reset(j,phase==Phase.BUILDING?Pass.PRE_SCAN:Pass.POST_SCAN);
            }
        }catch(Exception e){hold(s,j,e.getMessage());}
    }
}
