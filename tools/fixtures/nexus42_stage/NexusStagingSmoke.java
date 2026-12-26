package br.com.mineflux.hub;

import br.com.mineflux.MineFlux;
import br.com.mineflux.core.HubStorageProtection;
import br.com.mineflux.core.world.*;
import br.com.mineflux.core.world.NexusMigrationJournal.*;
import br.com.mineflux.hub.rebuild.Nexus42GeometryAdapter;
import br.com.mineflux.hub.rebuild.Nexus42StagingRuntime;
import br.com.mineflux.hub.rebuild.Nexus42RegionProof;
import br.com.mineflux.hub.rebuild.Nexus42RegionExtent;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** End-to-end QA of the actual QA-gated staging job and actual console command.
 * No fake write permit, no synthetic backup, no activation claim. Registered only
 * through a disposable Gradle overlay of candidate source. */
public final class NexusStagingSmoke {
    private static final ResourceKey<Level> HUB=ResourceKey.create(Registries.DIMENSION,MineFlux.id("hub")), STAGE=ResourceKey.create(Registries.DIMENSION,MineFlux.id("nexus_v2"));
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_qa_stage42",Comparator.comparingLong(ChunkPos::toLong));
    private static final ChunkPos PARTIAL=new ChunkPos(-7,-2); // manifest sector 1, 325 cells
    private static final BlockPos FOREIGN=new BlockPos(PARTIAL.getMinBlockX(),250,PARTIAL.getMinBlockZ());
    private static String phase,nonce;private static MinecraftServer server;private static ServerLevel hub,stage;private static NexusJournalStore journal;
    private static Nexus42GeometryAdapter.PlanData plan;private static Snapshot original;private static Nexus42Backup.Verified backup;
    private static boolean started,done,fixtureTicket,sawVerifying;private static int ticks,checks;private static final int LIMIT=100_000;
    private static void check(boolean ok,String label){if(!ok)throw new IllegalStateException("Nexus42 stage fixture: "+label);System.out.println("NEXUS42_STAGE_CHECK_OK "+(++checks)+" "+label);}
    private static Path root(){return server.getWorldPath(LevelResource.ROOT);}
    private static Path storage(){return DimensionType.getStorageFolder(STAGE,root());}
    private static String marker(String p){return "NEXUS42_STAGE_OK phase="+p+" nonce="+nonce;}
    private static void requirePhase(String p)throws Exception{check(Files.readString(Path.of("STAGE-"+p)).equals(marker(p)+"\n"),"actual prior phase "+p);}
    private static void startCommand(){check(!started&&server.getPlayerList().getPlayers().isEmpty(),"one actual console command in empty server");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"mf_nexus42 stage");started=true;}
    private static boolean loaded(){return stage.getChunkSource().getChunkNow(PARTIAL.x,PARTIAL.z)!=null&&stage.areEntitiesLoaded(PARTIAL.toLong());}
    private static void ticket(){stage.getChunkSource().addRegionTicket(TICKET,PARTIAL,2,PARTIAL);fixtureTicket=true;}
    private static void unpin(){if(fixtureTicket){stage.getChunkSource().removeRegionTicket(TICKET,PARTIAL,2,PARTIAL);fixtureTicket=false;}}
    private static int partialCount(){int n=0;for(var c:plan.sector(1).cells())if(stage.getBlockState(c.pos()).equals(c.state()))n++;return n;}
    private static void identity(Snapshot s){check(s!=null&&s.origin()==Origin.EXISTING_AUTHORIZED&&s.world().equals(backup.consent().worldId())&&s.nonce().equals(backup.consent().nonce())
            &&s.backupDigest().equals(backup.digest())&&s.plan().equals(plan.planIdentity()),"real journal binds original backup, nonce, world and authored plan");}
    private static void inactive(){check(HubManager.isCurrentHub(hub)&&!HubManager.isCurrentHub(stage),"stage inactive; verified legacy still service-compatible");}
    @SuppressWarnings("unchecked") private static void busyCommand()throws Exception{
        // Exercise actual server PlayerList online predicate for exactly this command,
        // not the job's write logic. The fixture actor is never logged into gameplay.
        var p=new FakePlayer(server.overworld(),new GameProfile(UUID.fromString("42fa0000-1234-5678-9000-000000000001"),"FluxStageQA"));
        var l=net.minecraft.server.players.PlayerList.class.getDeclaredField("players");l.setAccessible(true);
        var online=(List<ServerPlayer>)l.get(server.getPlayerList());check(online.isEmpty(),"no real clients");
        online.add(p);try{check(!server.getPlayerList().getPlayers().isEmpty(),"actual vanilla PlayerList busy");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"mf_nexus42 stage");
            check(!Nexus42StagingRuntime.qaBusy(server),"busy request neither queues backup nor staging work");
        }finally{online.remove(p);}
        // A successful stage call would enqueue a job. The next real console start
        // will refuse or log duplicate; independent journal no-reservation check follows.
    }
    /** Independent native 1.21.1 writer reproduction outside the Minecraft save. */
    private static void nativeExtentWitness()throws Exception{
        var root=Files.createTempDirectory(Path.of(".").toRealPath(),"qa-native-extent-");
        var dir=Files.createDirectory(root.resolve("region"));var file=dir.resolve("r.0.0.mca");var p=new ChunkPos(0,0);
        var tag=new net.minecraft.nbt.CompoundTag();tag.putInt("DataVersion",3955);tag.putInt("xPos",0);tag.putInt("zPos",0);tag.putString("Status","minecraft:full");
        var palette=new net.minecraft.nbt.ListTag();var air=new net.minecraft.nbt.CompoundTag();air.putString("Name","minecraft:air");palette.add(air);
        var states=new net.minecraft.nbt.CompoundTag();states.put("palette",palette);
        var section=new net.minecraft.nbt.CompoundTag();section.putByte("Y",(byte)0);section.put("block_states",states);
        var sections=new net.minecraft.nbt.ListTag();sections.add(section);tag.put("sections",sections);tag.put("block_entities",new net.minecraft.nbt.ListTag());
        var proof=new Nexus42RegionProof.Proof(p,Map.of(BlockPos.ZERO,Blocks.AIR.defaultBlockState()),Map.of());
        var wrong=new Nexus42RegionProof.Proof(p,Map.of(BlockPos.ZERO,Blocks.STONE.defaultBlockState()),Map.of());
        var info=new net.minecraft.world.level.chunk.storage.RegionStorageInfo("MineFlux disposable native proof",STAGE,"chunk");
        long padded;
        try(var nativeRegion=new net.minecraft.world.level.chunk.storage.RegionFile(info,file,dir,false)){
            try(var out=nativeRegion.getChunkDataOutputStream(p)){net.minecraft.nbt.NbtIo.write(tag,out);}
            nativeRegion.flush();
            try(var in=java.nio.channels.FileChannel.open(file,StandardOpenOption.READ)){
                var actual=Nexus42RegionExtent.read(in,file,0);padded=(actual.offset()+actual.sectors())*4096L;
                check(actual.unpaddedTail()&&actual.fileSize()<padded&&actual.fileSize()==actual.offset()*4096L+4+actual.length(),"actual native open RegionFile flush leaves padding-only tail: "+actual.fileSize()+" / "+padded);
            }
            check(Nexus42RegionProof.verify(root,proof)&&!Nexus42RegionProof.verify(root,wrong),"native flush exact proof accepted; wrong block witness rejected");
        }
        check(Files.size(file)==padded&&Nexus42RegionProof.verify(root,proof),"native close pads sector without changing semantic proof");
        tag.putInt("DataVersion",3954);
        try(var nativeRegion=new net.minecraft.world.level.chunk.storage.RegionFile(info,file,dir,false)){
            try(var out=nativeRegion.getChunkDataOutputStream(p)){net.minecraft.nbt.NbtIo.write(tag,out);}
            nativeRegion.flush();
            check(!Nexus42RegionProof.verify(root,proof),"wrong saved DataVersion rejected even after a complete native flush");
        }
    }
    public static void start(ServerStartedEvent e){try{
        server=e.getServer();phase=System.getenv("MINEFLUX_NEXUS42_STAGE_PHASE");nonce=System.getenv("MINEFLUX_NEXUS42_STAGE_NONCE");UUID.fromString(nonce);
        var cwd=Path.of(".").toRealPath();check(server.isDedicatedServer()&&Boolean.getBoolean("mineflux.nexus42.staging.qa")&&cwd.getFileName().toString().equals("nexus42-stage-world")
                &&cwd.getParent().getFileName().toString().startsWith("nexus42-stage-")&&Files.readString(Path.of("stage.guard")).equals(nonce+"\n")
                &&Set.of("control","denied","tampered","partial","resume","reopen","foreign").contains(phase)&&!Files.exists(Path.of("STAGE-"+phase)),"guarded disposable clone with explicit QA flag");
        hub=server.getLevel(HUB);stage=server.getLevel(STAGE);check(hub!=null&&stage!=null&&Set.of(40,41).contains(HubData.get(hub).version()),"actual existing legacy and new stage dimensions");inactive();
        journal=new NexusJournalStore(root().resolve("data"));original=journal.read().orElse(null);
        var cmd=server.getCommands().getDispatcher().getRoot().getChild("mf_nexus42");var console=server.createCommandSourceStack();
        var p=new FakePlayer(server.overworld(),new GameProfile(UUID.fromString("42fa0000-1234-5678-9000-000000000002"),"FluxStagePermissionQA"));
        check(cmd!=null&&cmd.canUse(console)&&!cmd.canUse(console.withPermission(0))&&!cmd.canUse(p.createCommandSourceStack().withPermission(4)),"actual Brigadier console-only level-four permission; even OP player cannot invoke");
        if(phase.equals("control")){check(original==null&&!Nexus42StagingRuntime.qaBusy(server)&&HubStorageProtection.virginStorage(storage()),"matched no-command control starts virgin");return;}
        if(phase.equals("denied")||phase.equals("tampered")){
            check(original==null&&HubStorageProtection.virginStorage(storage()),"unrequested stage still virgin");
            boolean absent=false;try{Nexus42Backup.verify(root());}catch(java.io.IOException x){absent=true;}check(absent,"real backup absent or tampered, as intended");startCommand();return;
        }
        requirePhase("denied");backup=Nexus42Backup.verify(root());
        check(backup.digest().equals(System.getenv("MINEFLUX_NEXUS42_STAGE_BACKUP")),"offline CLI backup exact hash verified again in candidate JVM");
        plan=Nexus42GeometryAdapter.prepare();check(plan.chunkAt(1).equals(PARTIAL)&&plan.sector(1).cells().size()>32,"actual partial fixture sector");
        if(phase.equals("partial")){
            nativeExtentWitness();
            check(original==null&&HubStorageProtection.virginStorage(storage()),"valid backup, no reservation yet");busyCommand();return;
        }
        requirePhase("partial");identity(original);
        if(phase.equals("resume")||phase.equals("foreign")){
            check(original.phase()==Phase.BUILDING&&original.committed()==1&&original.verified()==0,"real incomplete journal after abrupt prior process");ticket();
        }else{requirePhase("resume");check(original.phase()==Phase.READY&&original.committed()==plan.sectorCount()&&original.verified()==plan.sectorCount(),"GEOMETRY READY durable before read-only reopen");startCommand();}
    }catch(Exception ex){throw new IllegalStateException("Nexus42 stage start",ex);}}
    private static void finish(boolean abrupt)throws Exception{
        inactive();unpin();check(server.saveEverything(false,true,true),"forced real durable world checkpoint");
        Files.writeString(Path.of("STAGE-TICKS-"+phase),Integer.toString(ticks),StandardOpenOption.CREATE_NEW);
        Files.writeString(Path.of("STAGE-"+phase),marker(phase)+"\n",StandardOpenOption.CREATE_NEW);
        System.out.println(marker(phase));System.out.flush();done=true;
        if(abrupt)Runtime.getRuntime().halt(0);server.halt(false);
    }
    public static void tick(ServerTickEvent.Post event){if(server==null||event.getServer()!=server||done)return;try{
        if(++ticks>LIMIT)throw new IllegalStateException("actual staging job timeout");
        Snapshot s=journal.read().orElse(null);
        if(phase.equals("control")){check(s==null&&!Nexus42StagingRuntime.qaBusy(server),"control no command or job");int target=Integer.parseInt(Files.readString(Path.of("CONTROL_TARGET_TICKS")));check(target>=2&&target<=3000,"bounded matched denial ticks");if(ticks>=target){check(HubStorageProtection.virginStorage(storage()),"control remained staging-virgin");finish(false);}return;}
        if(phase.equals("denied")||phase.equals("tampered")){check(s==null,"invalid backup cannot reserve");if(ticks>=2&&!Nexus42StagingRuntime.qaBusy(server)){check(HubStorageProtection.virginStorage(storage()),"completed real invalid-backup rejection cannot generate staging");finish(false);}else if(ticks>=3000)throw new IllegalStateException("invalid-backup worker did not resolve");return;}
        if(phase.equals("partial")&&!started){check(s==null,"busy-player request cannot reserve");if(ticks>=40)startCommand();return;}
        if((phase.equals("resume")||phase.equals("foreign"))&&!started){
            if(!loaded())return;
            check(s.equals(original)&&partialCount()==Integer.parseInt(Files.readString(Path.of("stage-partial-count"))),"same actual partial native cells persisted; journal unchanged before new consent command");
            if(phase.equals("foreign")){
                check(stage.getBlockState(FOREIGN).isAir()&&plan.expectedAt(FOREIGN).isAir(),"foreign fixture lies outside authored cells");
                stage.setBlock(FOREIGN,Blocks.CHEST.defaultBlockState(),3);check(stage.getBlockEntity(FOREIGN) instanceof ChestBlockEntity,"foreign fixture BE placed");
                var chest=(ChestBlockEntity)stage.getBlockEntity(FOREIGN);chest.setItem(0,new ItemStack(Items.DIAMOND,19));chest.getPersistentData().putString("qa_stage42",nonce);chest.setChanged();
            }else unpin();
            startCommand();return;
        }
        if(s==null){if(ticks>3000)throw new IllegalStateException("actual staging command failed to reserve");return;}
        if(phase.equals("foreign")){
            if(s.phase()==Phase.HOLD){identity(s);check(s.committed()==1&&s.verified()==0&&stage.getBlockEntity(FOREIGN) instanceof ChestBlockEntity,"foreign full preflight holds before cursor advance");
                var c=(ChestBlockEntity)stage.getBlockEntity(FOREIGN);check(c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==19&&c.getPersistentData().getString("qa_stage42").equals(nonce),"foreign chest and opaque data not overwritten");finish(false);}
            else check(s.phase()==Phase.BUILDING&&s.committed()==1,"foreign stage may not advance");return;
        }
        if(s.phase()==Phase.HOLD)throw new IllegalStateException("unexpected real runtime HOLD "+s.reason()+" at "+s.committed());
        if(phase.equals("partial")&&s.phase()==Phase.BUILDING&&s.committed()==1&&loaded()){
            int count=partialCount(),full=plan.sector(1).cells().size();
            if(count>0&&count<full){identity(s);check(s.verified()==0,"cursor before partial-sector commit");
                Files.writeString(Path.of("stage-partial-count"),Integer.toString(count),StandardOpenOption.CREATE_NEW);finish(true);return;}
        }
        if(phase.equals("partial")&&s.committed()>1)throw new IllegalStateException("partial interruption witness missed; no simulated proof");
        if(phase.equals("reopen")&&s.phase()==Phase.VERIFYING&&!sawVerifying){check(s.verification()==Verification.REOPEN&&s.committed()==plan.sectorCount(),"READY reopened verification-only");sawVerifying=true;}
        if(s.phase()==Phase.READY){
            identity(s);check(s.committed()==plan.sectorCount()&&s.verified()==plan.sectorCount(),"actual complete runtime sector/disk proof");
            if(phase.equals("resume")){check(s.verification()==Verification.INITIAL,"original stage completed after crash");finish(false);}
            else if(phase.equals("reopen")&&sawVerifying){check(s.verification()==Verification.REOPEN,"new JVM full read-only proof complete");finish(false);}
        }
    }catch(Exception ex){throw new IllegalStateException("Nexus42 stage gate",ex);}}
    private NexusStagingSmoke(){}
}
