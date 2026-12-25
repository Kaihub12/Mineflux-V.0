package br.com.mineflux.trial.world;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubStorageProtection;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A private, immutable, on-demand dimension, never built into existing HUB or Sanctuary chunks. */
public final class TrialWorld {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,MineFlux.id("infinity_trial"));
    public static final int BUDGET=128,MAX_WRITES=32;
    private enum Phase {CHECKING,WAITING_RESERVATION,BUILDING,VERIFYING,WAITING_COMPLETE,READY,HELD}
    private static final Map<ServerLevel,Job> JOBS=new WeakHashMap<>();
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_trial",Comparator.comparingLong(ChunkPos::toLong),100);
    private static final class Job {
        Phase phase=Phase.CHECKING;
        int sector,cell,cursor,operations,writes,matched,waitTicks;
        boolean preclaim;
        ChunkPos ticket;
        void advance(){sector++;cell=matched=0;}
        void switchTo(Phase next){phase=next;sector=cell=matched=cursor=0;}
    }
    private TrialWorld(){}
    private static boolean sanctuaryBusy(MinecraftServer server){
        var level=server.getLevel(SanctuaryWorld.LEVEL);
        if(level==null)return false;
        return switch(SanctuaryWorld.status(level)){case "EMPTY","READY","HELD"->false;default->true;};
    }
    public static boolean isReady(MinecraftServer server){
        var level=server.getLevel(DIMENSION);return level!=null&&isReady(level);
    }
    public static boolean isReady(ServerLevel level){
        var j=JOBS.get(level);return level.dimension().equals(DIMENSION)&&j!=null&&j.phase==Phase.READY;
    }
    public static String status(MinecraftServer server){
        var level=server.getLevel(DIMENSION);return level==null?"HELD":status(level);
    }
    public static String status(ServerLevel level){
        if(!level.dimension().equals(DIMENSION))return "HELD";
        var j=JOBS.get(level);
        if(j!=null)return j.phase.name();
        return TrialJournal.get(level).state()==TrialJournal.Persisted.HELD?"HELD":"EMPTY";
    }
    public static String digest(){return TrialPlan.get().digest();}
    public static int cursor(ServerLevel level){var j=JOBS.get(level);return j==null?0:j.cursor;}
    public static int lastOperations(ServerLevel level){var j=JOBS.get(level);return j==null?0:j.operations;}
    public static int lastWrites(ServerLevel level){var j=JOBS.get(level);return j==null?0:j.writes;}

    private static Path storage(ServerLevel level){
        return DimensionType.getStorageFolder(DIMENSION,level.getServer().getWorldPath(LevelResource.ROOT));
    }
    private static Path marker(Path dir){return dir.resolve("data/mineflux_trial.owner");}
    private static Path metadata(Path dir){return dir.resolve("data/"+TrialJournal.NAME+".dat");}
    private static String markerText(TrialPlan p){return "mineflux-trial-reservation-1\n"+p.digest()+"\n";}
    private static boolean present(Path p)throws IOException{
        try{Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);return true;}
        catch(NoSuchFileException x){return false;}
    }
    private static boolean regular(Path p)throws IOException{
        return present(p)&&Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).isRegularFile();
    }
    private static boolean ownerValid(Path dir,TrialPlan p)throws IOException{
        return Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)&&Files.isDirectory(dir.resolve("data"),LinkOption.NOFOLLOW_LINKS)&&
                regular(marker(dir))&&Files.size(marker(dir))<=128&&Files.readString(marker(dir),StandardCharsets.UTF_8).equals(markerText(p));
    }
    private static void claim(Path dir,TrialPlan p)throws IOException{
        Files.createDirectories(dir.resolve("data"));
        byte[] bytes=markerText(p).getBytes(StandardCharsets.UTF_8);
        try(FileChannel ch=FileChannel.open(marker(dir),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            var buffer=ByteBuffer.wrap(bytes);while(buffer.hasRemaining())ch.write(buffer);ch.force(true);
        }
    }
    private static TrialJournal.Record persisted(ServerLevel level,TrialPlan p)throws IOException{
        var dir=storage(level);if(!ownerValid(dir,p))throw new IOException("trial owner missing/changed");
        var data=metadata(dir);
        if(!present(data))return null;
        if(!regular(data)||Files.size(data)>32768)throw new IOException("trial journal unreadable");
        var root=net.minecraft.nbt.NbtIo.readCompressed(data,net.minecraft.nbt.NbtAccounter.create(65536));
        if(!root.contains("data",net.minecraft.nbt.Tag.TAG_COMPOUND))throw new IOException("trial journal data missing");
        var record=TrialJournal.validate(root.getCompound("data"));
        if(record==null||!record.digest().equals(p.digest()))throw new IOException("unknown trial journal/digest");
        return record;
    }
    private static boolean virginDisk(Path d)throws IOException{
        return !present(marker(d))&&!present(metadata(d))&&HubStorageProtection.virginStorage(d);
    }
    private static boolean entitiesEmpty(ServerLevel level){return !level.getAllEntities().iterator().hasNext();}
    private static boolean completedEntitiesSafe(ServerLevel level){
        // COMPLETE is verified read-only. Ordinary player-tossed vanilla items are not terrain
        // corruption. Preserve them and their normal pickup/despawn behavior; never delete,
        // restore to inventory or award items here. A reconnecting player must not deadlock
        // verification while TrialService independently resolves their safe return.
        for(var entity:level.getAllEntities()){
            if(!(entity instanceof ServerPlayer)&&!(entity instanceof ItemEntity))return false;
        }
        return true;
    }
    private static void ready(Job j,TrialPlan p){
        j.phase=Phase.READY;
        com.mojang.logging.LogUtils.getLogger().info("MineFlux trial ready: {} blocks, asset {}",p.blocks().size(),p.digest());
    }
    private static void hold(ServerLevel level,Job j,String reason){
        release(level,j);j.phase=Phase.HELD;
        // Do not replace unknown metadata or rebuild a modified COMPLETE map.
        com.mojang.logging.LogUtils.getLogger().warn("MineFlux trial HELD: {}. No automatic replacement.",reason);
    }
    /** Schedules only, never blocks for chunks. First boot and restart both validate before entry. */
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return JOBS.entrySet().stream().anyMatch(e->e.getKey().getServer()==server&&e.getValue().phase!=Phase.READY&&e.getValue().phase!=Phase.HELD);}
    public static boolean ensureScheduled(MinecraftServer server){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return false;
        var level=server.getLevel(DIMENSION);
        if(level==null||!server.isSameThread()||sanctuaryBusy(server))return false;
        var old=JOBS.get(level);if(old!=null)return old.phase!=Phase.HELD;
        var j=new Job();JOBS.put(level,j);
        try{
            var p=TrialPlan.get();var data=TrialJournal.get(level);var dir=storage(level);
            if(data.state()==TrialJournal.Persisted.EMPTY){
                if(!virginDisk(dir)||!entitiesEmpty(level)){hold(level,j,"existing/unknown terrain or metadata");return false;}
                j.preclaim=true;
            }else {
                var disk=persisted(level,p);
                if(data.state()==TrialJournal.Persisted.HELD||disk==null||!data.digest().equals(p.digest())||
                        disk.state()!=data.state()||disk.cursor()!=data.cursor()){
                    hold(level,j,"unknown owner or journal");return false;
                }
                if(data.state()==TrialJournal.Persisted.COMPLETE)j.phase=Phase.VERIFYING;
            }
            return true;
        }catch(Exception|LinkageError e){hold(level,j,"reservation "+e.getClass().getSimpleName());return false;}
    }
    private static void release(ServerLevel level,Job j){
        if(j.ticket!=null){level.getChunkSource().removeRegionTicket(TICKET,j.ticket,0,j.ticket);j.ticket=null;}
    }
    private static LevelChunk loaded(ServerLevel level,Job j,ChunkPos c){
        if(!c.equals(j.ticket)){release(level,j);j.ticket=c;}
        level.getChunkSource().addRegionTicket(TICKET,c,0,c);
        // No synchronous getChunk() in construction. Minecraft schedules/loads the ticket.
        return level.getChunkSource().getChunkNow(c.x,c.z);
    }
    private static boolean loadedBlank(ServerLevel level,TrialPlan.Sector sector,Job j){
        var c=level.getChunkSource().getChunkNow(sector.chunk().x,sector.chunk().z);j.operations=1;
        if(c==null)return true;
        if(!c.getBlockEntitiesPos().isEmpty())return false;
        for(var s:c.getSections()){j.operations++;if(!s.hasOnlyAir())return false;}
        return true;
    }
    private static boolean matches(TrialPlan.Cell cell,LevelChunk c){
        return c.getBlockState(cell.pos()).equals(cell.state())&&c.getBlockEntity(cell.pos())==null;
    }
    private static void writeCell(ServerLevel level,TrialPlan.Cell cell,LevelChunk c){
        if(!c.getBlockState(cell.pos()).isAir()||c.getBlockEntity(cell.pos())!=null)
            throw new IllegalStateException("nonempty target "+cell.pos());
        if(!level.setBlock(cell.pos(),cell.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)||!matches(cell,c))
            throw new IllegalStateException("placement/verification failed "+cell.pos());
    }
    /** Reject any non-plan material in target chunks, including off-floor blocks and block entities. */
    private static boolean exactChunk(ServerLevel level,LevelChunk c,int matched){
        if(!c.getBlockEntitiesPos().isEmpty())return false;
        int[] n={0};var sections=c.getSections();
        int lo=level.getSectionIndex(TrialPlan.MIN_Y),hi=level.getSectionIndex(TrialPlan.MAX_Y);
        for(int i=0;i<sections.length;i++){
            var s=sections[i];if(s.hasOnlyAir())continue;
            if(i<lo||i>hi)return false;
            s.getStates().count((state,count)->{if(!state.isAir())n[0]+=count;});
        }
        return n[0]==matched;
    }
    public static void tick(ServerLevel level){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(level.getServer()))return;
        var j=JOBS.get(level);if(j==null||!level.dimension().equals(DIMENSION))return;
        j.operations=j.writes=0;
        if(j.phase==Phase.HELD||j.phase==Phase.READY)return;
        // Sanctuary has priority, and no trial ticket is retained while waiting.
        if(sanctuaryBusy(level.getServer())){release(level,j);return;}
        var p=TrialPlan.get();var data=TrialJournal.get(level);
        try{
            if(j.preclaim){
                if(!entitiesEmpty(level)){hold(level,j,"foreign entity before reservation");return;}
                if(j.sector<p.sectors().size()){
                    if(!loadedBlank(level,p.sectors().get(j.sector),j)){hold(level,j,"occupied loaded chunk before claim");return;}
                    j.sector++;return;
                }
                var dir=storage(level);
                if(!virginDisk(dir)){hold(level,j,"dimension changed during reservation");return;}
                claim(dir,p);data.begin(p.digest());level.getDataStorage().save();
                j.preclaim=false;j.waitTicks=0;j.switchTo(Phase.WAITING_RESERVATION);return;
            }
            // NeoForge 1.21.1 saves SavedData on an IO worker. No writes before verified reservation.
            if(j.phase==Phase.WAITING_RESERVATION||j.phase==Phase.WAITING_COMPLETE){
                if(++j.waitTicks>600){hold(level,j,"journal save timed out");return;}
                if(j.waitTicks%5!=0)return;
                var disk=persisted(level,p);if(disk==null)return;
                if(j.phase==Phase.WAITING_RESERVATION){
                    if(disk.state()!=TrialJournal.Persisted.INCOMPLETE||disk.cursor()!=0)throw new IOException("unexpected initial reservation");
                    j.switchTo(Phase.CHECKING);
                }else {
                    if(disk.state()==TrialJournal.Persisted.INCOMPLETE)return;
                    if(disk.state()!=TrialJournal.Persisted.COMPLETE||disk.cursor()!=p.blocks().size())throw new IOException("unexpected completion");
                    ready(j,p);
                }
                return;
            }
            if(j.sector>=p.sectors().size()){
                release(level,j);
                if(j.phase==Phase.CHECKING)j.switchTo(Phase.BUILDING);
                else if(j.phase==Phase.BUILDING)j.switchTo(Phase.VERIFYING);
                else if(data.state()==TrialJournal.Persisted.COMPLETE){
                    var disk=persisted(level,p);
                    if(disk==null||disk.state()!=TrialJournal.Persisted.COMPLETE||disk.cursor()!=p.blocks().size()){
                        hold(level,j,"complete journal changed");return;
                    }
                    ready(j,p);
                }else {
                    data.complete();level.getDataStorage().save();j.waitTicks=0;j.phase=Phase.WAITING_COMPLETE;
                }
                return;
            }
            var sector=p.sectors().get(j.sector);
            if(j.ticket==null&&!ownerValid(storage(level),p)){hold(level,j,"owner lost");return;}
            var c=loaded(level,j,sector.chunk());if(c==null)return;
            if(data.state()==TrialJournal.Persisted.COMPLETE){
                if(!completedEntitiesSafe(level)){hold(level,j,"unexpected entity in completed trial");return;}
            }else {
                // Never build under a visitor; TrialService owns its safe return.
                if(!level.players().isEmpty())return;
                if(!entitiesEmpty(level)){hold(level,j,"foreign entity during generation");return;}
            }
            var cells=sector.blocks();
            if(j.phase==Phase.BUILDING){
                while(j.cell<cells.size()&&j.operations+4<=BUDGET&&j.writes<MAX_WRITES){
                    var cell=cells.get(j.cell);j.operations+=4;
                    if(!matches(cell,c)){writeCell(level,cell,c);j.writes++;}
                    j.cell++;j.cursor++;data.progress(j.cursor);
                }
                if(j.cell==cells.size()){release(level,j);j.advance();}
                return;
            }
            while(j.cell<cells.size()&&j.operations<BUDGET){
                var cell=cells.get(j.cell);j.operations++;
                if(j.phase==Phase.CHECKING&&c.getBlockState(cell.pos()).isAir()&&c.getBlockEntity(cell.pos())==null){/* virgin */}
                else if(matches(cell,c))j.matched++;
                else {hold(level,j,"foreign/missing cell "+cell.pos());return;}
                j.cell++;j.cursor++;
            }
            int inspection=c.getSections().length+1;
            if(j.cell==cells.size()&&j.operations+inspection<=BUDGET){
                j.operations+=inspection;
                if(!exactChunk(level,c,j.matched)){hold(level,j,"foreign terrain/airspace "+sector.chunk());return;}
                release(level,j);j.advance();
            }
        }catch(RuntimeException|IOException e){hold(level,j,e.getMessage());}
    }

    /** Loaded-only safe point; callers own temporary entry/return tickets and teleport lifecycle. */
    public static boolean safeLanding(ServerLevel level,ServerPlayer p,BlockPos feet){
        if(!isReady(level)||feet.getY()!=TrialPlan.BASE_Y+1||!TrialPlan.inside(feet)||
                !level.isInWorldBounds(feet)||!level.getWorldBorder().isWithinBounds(feet))return false;
        var c=level.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if(c==null)return false;
        var base=feet.below();var expected=TrialPlan.get().blocks().get(base);
        if(expected==null||!matches(expected,c)||!c.getBlockState(base).isFaceSturdy(level,base,Direction.UP)||
                !c.getBlockState(feet).isAir()||!c.getBlockState(feet.above()).isAir())return false;
        var box=new AABB(feet.getX()+.2,feet.getY(),feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        return level.noCollision(box)&&level.getEntitiesOfClass(ServerPlayer.class,box,q->q!=p).isEmpty();
    }
    public static void register(IEventBus bus){
        bus.addListener((ServerTickEvent.Post e)->{var l=e.getServer().getLevel(DIMENSION);if(l!=null)tick(l);});
        bus.addListener((BlockEvent.BreakEvent e)->{if(e.getPlayer().level().dimension().equals(DIMENSION))e.setCanceled(true);});
        bus.addListener((BlockEvent.EntityPlaceEvent e)->{if(e.getLevel() instanceof ServerLevel l&&l.dimension().equals(DIMENSION))e.setCanceled(true);});
        bus.addListener((ExplosionEvent.Detonate e)->{if(e.getLevel().dimension().equals(DIMENSION)){e.getAffectedBlocks().clear();e.getAffectedEntities().clear();}});
        bus.addListener((LivingIncomingDamageEvent e)->{if(e.getEntity() instanceof ServerPlayer p&&p.level().dimension().equals(DIMENSION)&&!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL))e.setCanceled(true);});
        // Non-cancelled event lets the server-owned trial service read the action. Vanilla usage denied.
        bus.addListener((PlayerInteractEvent.RightClickBlock e)->{if(e.getLevel().dimension().equals(DIMENSION)){e.setUseItem(TriState.FALSE);e.setUseBlock(TriState.FALSE);}});
        bus.addListener((PlayerInteractEvent.RightClickItem e)->{if(e.getLevel().dimension().equals(DIMENSION))e.setCanceled(true);});
        // Player login/dimension exit/eviction are owned exclusively by TrialService.
    }
}
