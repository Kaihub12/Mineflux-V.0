package br.com.mineflux.sanctuary;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.HubStorageProtection;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.common.util.TriState;

/** District linked to Nexus but never written into its chunks. Built only in the new empty dimension. */
public final class SanctuaryWorld {
    public static final ResourceKey<Level> LEVEL=ResourceKey.create(Registries.DIMENSION,MineFlux.id("sanctuary"));
    public static final int BUDGET=128;
    private enum Phase {CHECKING,WAITING_RESERVATION,BUILDING,VERIFYING,WAITING_COMPLETE,READY,HELD}
    private static final Map<ServerLevel,Job> JOBS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> RETRY_EVICTION=new WeakHashMap<>();
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_sanctuary",Comparator.comparingLong(ChunkPos::toLong),100);
    private static final class Job {
        Phase phase;
        int sector,cell,cursor,operations,matched,waitTicks;
        boolean preclaim;
        ChunkPos ticket;
        final Set<BlockPos> signPositions=new HashSet<>();
        Job(Phase phase){this.phase=phase;}
        void nextSector(){sector++;cell=matched=0;signPositions.clear();}
        void switchTo(Phase next){phase=next;sector=cell=matched=cursor=0;signPositions.clear();}
    }
    private SanctuaryWorld(){}
    public static boolean inSanctuary(Player player){return player.level().dimension().equals(LEVEL);}
    public static boolean isReady(ServerLevel level){
        Job j=JOBS.get(level);return level.dimension().equals(LEVEL)&&j!=null&&j.phase==Phase.READY;
    }
    public static String status(ServerLevel level){
        if(!level.dimension().equals(LEVEL))return "HELD";
        Job j=JOBS.get(level);
        if(j!=null)return j.phase.name();
        return SanctuaryJournal.get(level).state()==SanctuaryJournal.Persisted.HELD?"HELD":"EMPTY";
    }
    public static int cursor(ServerLevel level){var j=JOBS.get(level);return j==null?0:j.cursor;}
    public static int lastOperations(ServerLevel level){var j=JOBS.get(level);return j==null?0:j.operations;}
    private static Path storage(ServerLevel level){
        return DimensionType.getStorageFolder(LEVEL,level.getServer().getWorldPath(LevelResource.ROOT));
    }
    private static Path marker(Path dir){return dir.resolve("data/mineflux_sanctuary.owner");}
    private static Path metadata(Path dir){return dir.resolve("data/"+SanctuaryJournal.NAME+".dat");}
    private static String markerText(SanctuaryPlan p){return "mineflux-sanctuary-reservation-1\n"+p.digest()+"\n";}
    private static boolean present(Path p)throws IOException{
        try{Files.readAttributes(p,java.nio.file.attribute.BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);return true;}
        catch(NoSuchFileException absent){return false;}
    }
    private static boolean regular(Path p)throws IOException{
        return present(p)&&Files.readAttributes(p,java.nio.file.attribute.BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).isRegularFile();
    }
    private static void claim(Path dir,SanctuaryPlan p)throws IOException{
        Files.createDirectories(dir.resolve("data"));
        byte[] v=markerText(p).getBytes(StandardCharsets.UTF_8);
        try(FileChannel ch=FileChannel.open(marker(dir),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            var b=ByteBuffer.wrap(v);while(b.hasRemaining())ch.write(b);ch.force(true);
        }
    }
    /** NeoForge 1.21.1 writes SavedData on its IO worker, via a flushed temporary file.
     * Do not assume save() has completed on the calling tick, and do not block on the global worker.
     * A missing journal remains fail-closed; a successful reservation/completion must be read back. */
    private static boolean persisted(ServerLevel level,SanctuaryPlan plan,SanctuaryJournal.Persisted expected)throws IOException{
        var dir=storage(level);var owner=marker(dir);var path=metadata(dir);
        if(!regular(owner)||Files.size(owner)>128||!Files.readString(owner,StandardCharsets.UTF_8).equals(markerText(plan)))
            throw new IOException("sanctuary owner changed while waiting for save");
        if(!present(path))return false;
        if(!regular(path)||Files.size(path)>32768)throw new IOException("invalid sanctuary journal file");
        var nbt=net.minecraft.nbt.NbtIo.readCompressed(path,net.minecraft.nbt.NbtAccounter.create(65536));
        if(!nbt.contains("data",net.minecraft.nbt.Tag.TAG_COMPOUND))throw new IOException("missing sanctuary journal data");
        var tag=nbt.getCompound("data");
        if(!tag.contains("format",net.minecraft.nbt.Tag.TAG_INT)||tag.getInt("format")!=SanctuaryJournal.FORMAT
                ||!tag.contains("state",net.minecraft.nbt.Tag.TAG_STRING)
                ||!tag.contains("digest",net.minecraft.nbt.Tag.TAG_STRING)||!tag.getString("digest").equals(plan.digest())
                ||!tag.contains("cursor",net.minecraft.nbt.Tag.TAG_INT)||tag.getInt("cursor")<0||tag.getInt("cursor")>plan.blocks().size())
            throw new IOException("invalid sanctuary persisted journal");
        String state=tag.getString("state");
        if(expected==SanctuaryJournal.Persisted.COMPLETE&&state.equals("INCOMPLETE"))return false;
        if(!state.equals(expected.name())||tag.getInt("cursor")!=(expected==SanctuaryJournal.Persisted.COMPLETE?plan.blocks().size():0))
            throw new IOException("unexpected sanctuary journal state");
        return true;
    }
    private static void ready(ServerLevel level,Job j,SanctuaryPlan plan){
        j.phase=Phase.READY;
        com.mojang.logging.LogUtils.getLogger().info("MineFlux sanctuary ready: {} blocks, asset {}",plan.blocks().size(),plan.digest());
    }
    private static boolean loadedBlank(ServerLevel level,SanctuaryPlan.Sector sector,Job j){
        var c=level.getChunkSource().getChunkNow(sector.chunk().x,sector.chunk().z);
        j.operations=1;
        if(c==null)return true;
        if(!c.getBlockEntitiesPos().isEmpty())return false;
        for(var section:c.getSections()){
            j.operations++;
            if(!section.hasOnlyAir())return false;
        }
        return true;
    }
    private static boolean entitiesEmpty(ServerLevel level){return !level.getAllEntities().iterator().hasNext();}
    private static boolean virginDisk(Path dir)throws IOException{
        return !present(marker(dir))&&!present(metadata(dir))&&HubStorageProtection.virginStorage(dir);
    }
    private static void hold(ServerLevel level,Job j,String reason){
        release(level,j);j.phase=Phase.HELD;
        // Do not create/overwrite an unknown owner journal. Existing non-empty metadata likewise
        // remains evidence. A restart rechecks it and fails closed again.
        com.mojang.logging.LogUtils.getLogger().warn("MineFlux Sanctuary HELD: {}. No automatic replacement.",reason);
    }
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return JOBS.entrySet().stream().anyMatch(e->e.getKey().getServer()==server&&e.getValue().phase!=Phase.READY&&e.getValue().phase!=Phase.HELD);}
    public static boolean ensureScheduled(MinecraftServer server){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return false;
        var level=server.getLevel(LEVEL);if(level==null)return false;
        if(!server.isSameThread())return false;
        var existing=JOBS.get(level);if(existing!=null)return existing.phase!=Phase.HELD;
        Job j=new Job(Phase.CHECKING);JOBS.put(level,j);
        try{
            var plan=SanctuaryPlan.get();var data=SanctuaryJournal.get(level);var dir=storage(level);
            if(data.state()==SanctuaryJournal.Persisted.EMPTY){
                if(!virginDisk(dir)||!entitiesEmpty(level)){
                    hold(level,j,"area/file/metadata preexisting or not verified");return false;
                }
                // Inspect one already-loaded chunk per tick before claiming the directory. No ticket
                // or terrain generation prior to a durable, explicit reservation.
                j.preclaim=true;
            }else if(data.state()==SanctuaryJournal.Persisted.HELD||!data.digest().equals(plan.digest())
                    ||!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||!Files.isDirectory(dir.resolve("data"),LinkOption.NOFOLLOW_LINKS)
                    ||!regular(marker(dir))||!regular(metadata(dir))
                    ||Files.size(marker(dir))>128||!Files.readString(marker(dir),StandardCharsets.UTF_8).equals(markerText(plan))){
                hold(level,j,"unknown owner, version or plan digest");return false;
            }
            // A completed district is read-only. Missing blocks after restart must NOT trigger rebuild.
            if(data.state()==SanctuaryJournal.Persisted.COMPLETE)j.phase=Phase.VERIFYING;
            return true;
        }catch(Exception|LinkageError e){hold(level,j,"reservation "+e.getClass().getSimpleName());return false;}
    }
    private static void release(ServerLevel level,Job job){
        if(job.ticket!=null){
            level.getChunkSource().removeRegionTicket(TICKET,job.ticket,0,job.ticket);job.ticket=null;
        }
    }
    private static LevelChunk loaded(ServerLevel l,Job j,ChunkPos c){
        if(!c.equals(j.ticket)){release(l,j);j.ticket=c;}
        l.getChunkSource().addRegionTicket(TICKET,c,0,c);
        // Request only this target; chunk population/lighting is scheduled by Minecraft.
        // Never call synchronous getChunk() in the generation budget.
        return l.getChunkSource().getChunkNow(c.x,c.z);
    }
    private static boolean matchingSign(SanctuaryPlan.Cell cell,LevelChunk chunk){
        if(!(chunk.getBlockEntity(cell.pos()) instanceof SignBlockEntity sign)||!sign.isWaxed())return false;
        var text=sign.getFrontText();
        if(text.getColor()!=DyeColor.WHITE||!text.hasGlowingText())return false;
        for(int i=0;i<4;i++){
            if(!Component.literal(cell.sign().lines().get(i)).equals(text.getMessage(i,false)))return false;
            if(!Component.empty().equals(sign.getBackText().getMessage(i,false)))return false;
        }
        return true;
    }
    private static boolean matches(SanctuaryPlan.Cell cell,LevelChunk chunk){
        if(!chunk.getBlockState(cell.pos()).equals(cell.state()))return false;
        return cell.sign()==null?chunk.getBlockEntity(cell.pos())==null:matchingSign(cell,chunk);
    }
    private static void writeCell(ServerLevel l,SanctuaryPlan.Cell cell,LevelChunk chunk){
        if(!chunk.getBlockState(cell.pos()).isAir()||chunk.getBlockEntity(cell.pos())!=null)
            throw new IllegalStateException("cell no longer empty "+cell.pos());
        if(!l.setBlock(cell.pos(),cell.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))
            throw new IllegalStateException("setBlock declined "+cell.pos());
        if(cell.sign()!=null){
            if(!(l.getBlockEntity(cell.pos()) instanceof SignBlockEntity sign))
                throw new IllegalStateException("new sign missing");
            var text=sign.getFrontText().setColor(DyeColor.WHITE).setHasGlowingText(true);
            for(int i=0;i<4;i++)text=text.setMessage(i,Component.literal(cell.sign().lines().get(i)));
            sign.setText(text,true);sign.setWaxed(true);sign.setChanged();
        }
        if(!matches(cell,chunk))throw new IllegalStateException("state changed "+cell.pos());
    }
    private static boolean exactChunk(ServerLevel level,LevelChunk c,Job j){
        // Proof against opaque/non-listed space: compare total non-air in BOTH containing
        // vertical sections to exact positions matched. Other nonempty sections forbidden.
        // This also rejects extra blocks in another Y or in route air. Includes all BEs.
        int[] n={0};var sections=c.getSections();
        int low=level.getSectionIndex(SanctuaryPlan.MIN_Y), high=level.getSectionIndex(SanctuaryPlan.MAX_Y);
        for(int i=0;i<sections.length;i++){
            if(sections[i].hasOnlyAir())continue;
            if(i<low||i>high)return false;
            sections[i].getStates().count((state,count)->{if(!state.isAir())n[0]+=count;});
        }
        return n[0]==j.matched&&c.getBlockEntitiesPos().equals(j.signPositions);
    }
    public static void tick(ServerLevel level){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(level.getServer()))return;
        var j=JOBS.get(level);if(j==null||!level.dimension().equals(LEVEL))return;
        j.operations=0;if(j.phase==Phase.HELD||j.phase==Phase.READY)return;
        var plan=SanctuaryPlan.get();var data=SanctuaryJournal.get(level);
        try{
            if(j.preclaim){
                if(!entitiesEmpty(level)){hold(level,j,"entity arrived before reservation");return;}
                if(j.sector<plan.sectors().size()){
                    if(!loadedBlank(level,plan.sectors().get(j.sector),j)){hold(level,j,"loaded occupied section before claim");return;}
                    j.sector++;return;
                }
                var dir=storage(level);
                if(!virginDisk(dir)){hold(level,j,"dimension changed during reservation");return;}
                claim(dir,plan);data.begin(plan.digest());level.getDataStorage().save();
                j.preclaim=false;j.waitTicks=0;j.switchTo(Phase.WAITING_RESERVATION);return;
            }
            if(j.phase==Phase.WAITING_RESERVATION||j.phase==Phase.WAITING_COMPLETE){
                // Bounded retry with no chunk loads or terrain writes; the worker may be busy with another save.
                if(++j.waitTicks>600){hold(level,j,"sanctuary journal save timed out");return;}
                if(j.waitTicks%5!=0)return;
                boolean completing=j.phase==Phase.WAITING_COMPLETE;
                if(!persisted(level,plan,completing?SanctuaryJournal.Persisted.COMPLETE:SanctuaryJournal.Persisted.INCOMPLETE))return;
                if(completing)ready(level,j,plan);else j.switchTo(Phase.CHECKING);
                return;
            }
            if(j.sector>=plan.sectors().size()){
                release(level,j);
                if(j.phase==Phase.CHECKING)j.switchTo(Phase.BUILDING);
                else if(j.phase==Phase.BUILDING)j.switchTo(Phase.VERIFYING);
                else {
                    if(data.state()==SanctuaryJournal.Persisted.COMPLETE){
                        if(!persisted(level,plan,SanctuaryJournal.Persisted.COMPLETE)){hold(level,j,"complete journal changed");return;}
                        ready(level,j,plan);
                    }else {
                        data.complete();level.getDataStorage().save();j.waitTicks=0;j.phase=Phase.WAITING_COMPLETE;
                    }
                }
                return; // never spend remaining budget from an earlier phase
            }
            var area=plan.sectors().get(j.sector);var c=loaded(level,j,area.chunk());if(c==null)return;
            // Rooted claim must remain valid. No player may remain while preparing a region.
            if(!level.players().isEmpty())return;
            if(!entitiesEmpty(level)){hold(level,j,"foreign entity during generation");return;}
            var cells=area.blocks();
            if(j.phase==Phase.BUILDING){
                // Worst case four position operations: read + BE check + write + postcheck.
                // This conservatively caps block placement at 32 per tick. No second chunk this tick.
                while(j.cell<cells.size()&&j.operations+4<=BUDGET){
                    var cell=cells.get(j.cell);
                    j.operations+=4;
                    if(!matches(cell,c))writeCell(level,cell,c);
                    j.cell++;j.cursor++;data.progress(j.cursor);
                }
                if(j.cell==cells.size()){release(level,j);j.nextSector();}
                return;
            }
            while(j.cell<cells.size()&&j.operations<BUDGET){
                var cell=cells.get(j.cell);j.operations++;
                var actual=c.getBlockState(cell.pos());
                if(j.phase==Phase.CHECKING&&actual.isAir()&&c.getBlockEntity(cell.pos())==null){/* allowed virgin cell */}
                else if(matches(cell,c)){j.matched++;if(cell.sign()!=null)j.signPositions.add(cell.pos());}
                else {hold(level,j,"foreign/missing block or block entity at "+cell.pos());return;}
                j.cell++;j.cursor++;
            }
            // Each section summary is an inspection unit, and never scans two target chunks.
            int inspection=c.getSections().length+1;
            if(j.cell==cells.size()&&j.operations+inspection<=BUDGET){
                j.operations+=inspection;
                if(!exactChunk(level,c,j)){hold(level,j,"foreign block/empty route/block entity in chunk "+area.chunk());return;}
                release(level,j);j.nextSector();
            }
        }catch(RuntimeException|IOException e){hold(level,j,e.getMessage());}
    }
    public static boolean enter(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return false;
        if(!p.isAlive()||!HubManager.inHub(p)||Profile.of(p).round().active()||Profile.of(p).round().pending())return false;
        if(!ensureScheduled(p.server)){p.displayClientMessage(Component.translatable("msg.mineflux.sanctuary.held"),false);return false;}
        var level=p.server.getLevel(LEVEL);
        if(!isReady(level)){p.displayClientMessage(Component.translatable("msg.mineflux.sanctuary.preparing"),false);return false;}
        if(!land(p,level,SanctuaryPlan.ARRIVAL,180)){
            p.displayClientMessage(Component.translatable("msg.mineflux.sanctuary.arrival_busy"),false);return false;
        }
        return true;
    }
    private static boolean land(ServerPlayer p,ServerLevel l,BlockPos center,float yaw){
        return land(p,l,center,yaw,false);
    }
    private static boolean land(ServerPlayer p,ServerLevel l,BlockPos center,float yaw,boolean alreadyLoadedOnly){
        if(l==null)return false;
        for(int dx:new int[]{0,-2,2,-1,1})for(int dz:new int[]{0,-1,1}){
            var pos=center.offset(dx,0,dz);
            if(alreadyLoadedOnly&&l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)continue;
            if(safe(l,p,pos)){
                p.stopRiding();p.teleportTo(l,pos.getX()+.5,pos.getY(),pos.getZ()+.5,yaw,0);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;
            }
        }
        return false;
    }
    private static boolean unsafeMaterial(net.minecraft.world.level.block.state.BlockState b){
        return b.is(Blocks.CACTUS)||b.is(Blocks.MAGMA_BLOCK)||b.is(Blocks.FIRE)||b.is(Blocks.SOUL_FIRE)
                ||b.is(Blocks.POWDER_SNOW)||b.is(Blocks.CAMPFIRE)||b.is(Blocks.SOUL_CAMPFIRE)
                ||b.is(Blocks.POINTED_DRIPSTONE)||b.is(Blocks.WITHER_ROSE)||b.is(Blocks.SWEET_BERRY_BUSH);
    }
    private static boolean safe(ServerLevel level,ServerPlayer p,BlockPos feet){
        if(!level.isInWorldBounds(feet)||!level.getWorldBorder().isWithinBounds(feet))return false;
        for(BlockPos b:List.of(feet.below(),feet,feet.above())){
            var state=level.getBlockState(b);
            if(!state.getFluidState().isEmpty()||unsafeMaterial(state))return false;
        }
        var base=feet.below();
        if(!level.getBlockState(base).isFaceSturdy(level,base,Direction.UP))return false;
        var box=new AABB(feet.getX()+.2,feet.getY(),feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        return level.noCollision(box)&&level.getEntitiesOfClass(ServerPlayer.class,box,q->q!=p).isEmpty();
    }
    public static boolean leave(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return false;
        if(!inSanctuary(p))return false;
        var hub=p.server.getLevel(HubManager.HUB);
        if(hub!=null&&HubManager.isCurrentHub(hub)){
            var a=HubLayout.Sector.EVOLUTION.pos;
            if(land(p,hub,new BlockPos(a.x(),a.y(),a.z()),a.yaw()))return true;
            var b=HubLayout.SPAWN;
            if(land(p,hub,new BlockPos(b.x(),b.y(),b.z()),b.yaw()))return true;
        }
        // Never try to rebuild a protected HUB and never send a player back into this dimension.
        var profile=Profile.of(p);var id=ResourceLocation.tryParse(profile.returnDimension());
        if(id!=null&&Double.isFinite(profile.returnX())&&Double.isFinite(profile.returnY())&&Double.isFinite(profile.returnZ())
                &&(profile.returnX()!=0||profile.returnY()!=0||profile.returnZ()!=0)){
            var l=p.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(l!=null&&!br.com.mineflux.trial.TrialService.protectedActivity(l.dimension())&&!l.dimension().equals(HubManager.HUB)&&!l.dimension().equals(br.com.mineflux.mine.MineManager.MINES)){
                var pos=BlockPos.containing(profile.returnX(),profile.returnY(),profile.returnZ());
                if(land(p,l,pos,p.getYRot()))return true;
            }
        }
        ServerLevel over=p.server.overworld();BlockPos spawn=p.adjustSpawnLocation(over,over.getSharedSpawnPos());
        if(land(p,over,spawn,p.getYRot()))return true;
        // Exceptional custom-world fallback: look at the actual ground in a bounded set of
        // nearby already-loaded columns. Never manufacture a landing in a protected world.
        for(int dx:new int[]{0,-8,8,-16,16})for(int dz:new int[]{0,-8,8,-16,16}){
            int x=spawn.getX()+dx,z=spawn.getZ()+dz;
            if(over.getChunkSource().getChunkNow(x>>4,z>>4)==null)continue;
            int y=over.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(land(p,over,new BlockPos(x,y,z),p.getYRot(),true))return true;
        }
        // A world with absolutely no safe landing cannot be fixed by destroying or adding terrain.
        p.displayClientMessage(Component.translatable("msg.mineflux.sanctuary.return_held"),false);return false;
    }
    private static void checkVisitor(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!inSanctuary(p)){RETRY_EVICTION.remove(p);return;}
        if(!isReady(p.serverLevel())){
            // Login/admin teleport into partial or untrusted map never permits exploration.
            p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            if(p.tickCount>=RETRY_EVICTION.getOrDefault(p,0)&&!leave(p))RETRY_EVICTION.put(p,p.tickCount+100);
            return;
        }
        var b=p.blockPosition();
        if(b.getY()<SanctuaryPlan.MIN_Y-2||b.getY()>90||b.getX()<SanctuaryPlan.MIN_X-2||b.getX()>SanctuaryPlan.MAX_X+2
                ||b.getZ()<SanctuaryPlan.MIN_Z-2||b.getZ()>SanctuaryPlan.MAX_Z+2){
            p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            if(p.tickCount>=RETRY_EVICTION.getOrDefault(p,0)&&!land(p,p.serverLevel(),SanctuaryPlan.ARRIVAL,180)&&!leave(p))
                RETRY_EVICTION.put(p,p.tickCount+100);
            return;
        }
        if(b.getY()==65&&b.getZ()==53&&Math.abs(b.getX())<=1){leave(p);return;}
        if(p.tickCount%100==0)p.getFoodData().setFoodLevel(20);
    }
    public static void register(IEventBus bus){
        bus.addListener((ServerTickEvent.Post e)->{var l=e.getServer().getLevel(LEVEL);if(l!=null)tick(l);});
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->{if(e.getEntity() instanceof ServerPlayer p)checkVisitor(p);});
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p)checkVisitor(p);});
        bus.addListener((PlayerTickEvent.Post e)->{if(e.getEntity() instanceof ServerPlayer p)checkVisitor(p);});
        bus.addListener((BlockEvent.BreakEvent e)->{if(e.getPlayer().level().dimension().equals(LEVEL))e.setCanceled(true);});
        bus.addListener((BlockEvent.EntityPlaceEvent e)->{if(e.getLevel() instanceof ServerLevel l&&l.dimension().equals(LEVEL))e.setCanceled(true);});
        bus.addListener((ExplosionEvent.Detonate e)->{if(e.getLevel().dimension().equals(LEVEL)){e.getAffectedBlocks().clear();e.getAffectedEntities().clear();}});
        bus.addListener((LivingIncomingDamageEvent e)->{if(e.getEntity() instanceof ServerPlayer p&&inSanctuary(p)&&!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL))e.setCanceled(true);});
        // Dedicated station handlers can still read server-owned clicks; normal item usage is denied.
        bus.addListener((PlayerInteractEvent.RightClickBlock e)->{if(e.getLevel().dimension().equals(LEVEL))e.setUseItem(TriState.FALSE);});
        bus.addListener((PlayerInteractEvent.RightClickItem e)->{if(e.getLevel().dimension().equals(LEVEL))e.setCanceled(true);});
    }
}
