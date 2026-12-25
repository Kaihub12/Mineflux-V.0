package br.com.mineflux.hub;
// QA OVERLAY ONLY. Never include in a release or copy into a player save.
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import br.com.mineflux.core.*;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ServiceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
public final class MaintenanceNativeProbe {
    private static MinecraftServer server;
    private static ServerLevel hub;
    private static UUID nonce;
    private static String mode,side,phase;
    private static boolean passive,reopen;
    private static long beginning;
    private static int goalTicks=-1,goalArm=-1,armAt=-1,generation;
    // Native peer scheduling jitter was observed at ticks 19/20 in CI 51833268955.
    // The predeclared fence is identical across independently booted probes: never slip/retime.
    private static final int FULL_BY=120, PRIME_AT=160, CALLBACK_END=180, REOPEN_END=160;
    private static String guideId,target="-",deviceId="-";
    private static net.minecraft.nbt.CompoundTag originalMeta,originalClaims;
    private static final List<BlockPos> sites=new ArrayList<>();
    private static int layout,ticks,count;
    private static long startTicks;
    private static HubNpc guide;
    private static BlockPos device;
    private static Block deviceType;
    private static HubData metadata;
    private static HiddenNexusData claims;
    private static boolean armed,done;
    private static final Set<ChunkPos> chunks=new LinkedHashSet<>();
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_qa_real_maintenance",Comparator.comparingLong(ChunkPos::toLong));
    private static final NexusMaintenance.Anchor GUIDE=NexusMaintenance.ANCHORS.stream().filter(a->a.kind()==NexusMaintenance.Kind.NPC&&a.index()==HubLayout.Role.GUIDE.ordinal()).findFirst().orElseThrow();
    public static void register(IEventBus bus){
        bus.addListener(MaintenanceNativeProbe::start);
        bus.addListener(MaintenanceNativeProbe::tick);
    }
    private static void check(boolean ok,String what){
        if(!ok)throw new IllegalStateException("REAL-MAINT "+what);
        System.out.println("NEXUS42_REAL_MAINT_CHECK "+(++count)+" "+what);
    }
    private static void start(ServerStartedEvent e){
        try{
            server=e.getServer();mode=System.getenv("MINEFLUX_REAL_MAINT_MODE");
            side=System.getenv("MINEFLUX_REAL_MAINT_ROLE");phase=System.getenv("MINEFLUX_REAL_MAINT_PHASE");
            passive="passive".equals(side);reopen="reopen".equals(phase);
            beginning=server.overworld().getGameTime();
            check(Set.of("probe","passive").contains(side)&&Set.of("exercise","reopen").contains(phase),"side/phase");
            nonce=UUID.fromString(System.getenv("MINEFLUX_REAL_MAINT_NONCE"));
            layout=Integer.parseInt(System.getenv("MINEFLUX_REAL_MAINT_LAYOUT"));
            var cwd=Path.of(".").toRealPath();
            check(server.isDedicatedServer()&&server.isSameThread()&&cwd.getFileName().toString().equals("nexus42-maint-world")
                &&cwd.getParent().getFileName().toString().startsWith("nexus42-maint-")
                &&Files.readString(Path.of("real-maint.guard")).equals(nonce+"\n"+layout+"\n"+mode+"\n"+side+"\n")
                &&!Files.exists(Path.of("REAL-MAINT-PASS-"+phase))&&Files.exists(Path.of("REAL-MAINT-PASS-exercise"))==reopen&&(layout==40||layout==41)
                &&Set.of("admission-before","busy","plan","control","hold").contains(mode)
                &&server.getPlayerList().getPlayers().isEmpty(),"exact disposable real-probe guard");
            var h=Files.readAllLines(Path.of("disposable.guard"));
            check(h.size()==3&&h.get(0).equals("2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29")&&h.get(1).equals(Integer.toString(layout))
                &&UUID.fromString(h.get(2)).toString().equals(h.get(2))&&Files.readString(Path.of("legacy-service-mode")).equals("ACTIVE"),"verified historical source identity");
            for(String phase:List.of("seed","verify","reopen"))
                check(Files.readString(Path.of("PASSED-"+phase)).equals("NEXUS42_LEGACY_OK layout="+layout+" phase="+phase+" old="+h.get(0)+" nonce="+h.get(2)+"\n"),"exact historical source phase "+phase);
            virginCandidates();
            hub=server.getLevel(HubManager.HUB);
            check(hub!=null&&HubManager.isCurrentHub(hub)&&HubData.get(hub).version()==layout,"actual historical layout");
            metadata=HubData.get(hub);claims=HiddenNexusData.get(hub);generation=metadata.generation();guideId=GUIDE.uuid(generation).toString();
            originalMeta=metadata.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess());
            originalClaims=claims.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess());
            var denied=new java.util.concurrent.atomic.AtomicReference<LegacyMaintenanceFence.Lease>();
            var failure=new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var t=new Thread(()->{try{denied.set(LegacyMaintenanceFence.tryArm(server,nonce));}catch(Throwable ex){failure.set(ex);}});
            t.start();t.join(2000);check(!t.isAlive()&&failure.get()==null&&denied.get()==null&&LegacyMaintenanceFence.allows(server),"foreign thread cannot arm");
            if(reopen){
                check(Files.readString(Path.of("REAL-MAINT-PASS-exercise")).equals(marker("exercise")),"prior native phase identity");
                var w=Files.readAllLines(Path.of("REAL-MAINT-WITNESS"));check(w.size()==7&&w.subList(0,5).equals(List.of(nonce.toString(),mode,side,Integer.toString(generation),guideId)),"prior target identity");
                target=w.get(5);deviceId=w.get(6);check(LegacyMaintenanceFence.allows(server),"fresh JVM not auto-armed");
                explicitArm();armAt=0;
            }
            if(passive){
                var g=Files.readAllLines(Path.of("REAL-MAINT-GOAL-"+phase));check(g.size()==9&&g.subList(0,4).equals(List.of(nonce.toString(),mode,phase,Integer.toString(layout)))&&UUID.fromString(g.get(4)).toString().equals(g.get(4))&&!nonce.toString().equals(g.get(4)),"matched sibling clock goal");
                goalTicks=Integer.parseInt(g.get(5));goalArm=Integer.parseInt(g.get(6));
                int wantTicks=reopen?REOPEN_END:Set.of("admission-before","busy").contains(mode)?0:mode.equals("plan")?PRIME_AT:CALLBACK_END;
                int wantArm=reopen?0:Set.of("hold","plan").contains(mode)?PRIME_AT:-1;
                check(goalTicks==wantTicks&&goalArm==wantArm,"predeclared exact sibling boundary");
                if(reopen)check(target.equals(g.get(7))&&deviceId.equals(g.get(8)),"same peer service witness");else{target=g.get(7);deviceId=g.get(8);}
                if(!reopen&&goalTicks==0){check(goalArm==-1,"startup-only no-command peer");finish();return;}
            }
            if(!passive&&!reopen&&mode.equals("admission-before")){
                check(login()==null,"native login would admit under unchanged defaults");
                check(LegacyMaintenanceFence.tryArm(server,nonce)==null&&LegacyMaintenanceFence.allows(server),"pre-admitted process cannot arm even with zero players");
                finish();return;
            }
            if(!passive&&!reopen&&mode.equals("busy")){
                check(br.com.mineflux.sanctuary.SanctuaryWorld.ensureScheduled(server),"actual pending generator created in disposable world");
                check(br.com.mineflux.sanctuary.SanctuaryWorld.maintenanceBusy(server),"native generator job exists");
                check(LegacyMaintenanceFence.tryArm(server,nonce)==null&&LegacyMaintenanceFence.allows(server),"busy denied without arming");
                check(br.com.mineflux.sanctuary.SanctuaryWorld.maintenanceBusy(server),"refusal did not cancel pending job");
                finish();return;
            }
            pin(new BlockPos(GUIDE.x(),GUIDE.y(),GUIDE.z()));pin(new BlockPos(0,64,0));pin(new BlockPos(36,63,-9));pin(new BlockPos(190,100,190));
            for(var s:NexusStations.ALL){if(sites.size()>=16)break;var pos=new BlockPos(s.x(),s.y(),s.z());if(NexusDevices.at(s.x(),s.y(),s.z())!=null&&!sites.contains(pos)){sites.add(pos);pin(pos);}}
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static void virginCandidates()throws Exception{
        var world=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        for(String id:List.of("nexus_v2","mines_v2")){
            var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,br.com.mineflux.MineFlux.id(id));
            var dir=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(key,world);
            check(br.com.mineflux.core.HubStorageProtection.virginStorage(dir),"candidate storage virgin "+id);
            if(Files.exists(dir,LinkOption.NOFOLLOW_LINKS))try(var paths=Files.walk(dir)){
                for(var path:paths.toList()){
                    String rel=dir.relativize(path).toString().replace(java.io.File.separatorChar,'/');
                    check(!Files.isSymbolicLink(path),"no candidate symbolic link "+id+"/"+rel);
                    check(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)?Set.of("","data","region","poi","entities").contains(rel):
                        Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Set.of("data/neoforge_data_attachments.dat","data/raids.dat").contains(rel),"only known virgin candidate directories/metadata");
                }
            }
            var level=server.getLevel(key);
            if(level!=null)check(level.players().isEmpty()&&!level.getAllEntities().iterator().hasNext()&&level.getChunkSource().getLoadedChunksCount()==0,"no resident candidate entities/players/chunks "+id);
        }
        try(var all=Files.walk(world)){
            check(all.noneMatch(p->{String name=p.getFileName().toString();return name.startsWith("mineflux_nexus42")||name.startsWith("mineflux_nexus_v2")||name.startsWith("mineflux-pilot-")||name.startsWith("mineflux_pilot")||name.startsWith("mineflux_active_generation")||name.equals("nexus42-backup.manifest");}),"no opt-in markers");
        }
    }
    private static String marker(String ph){return "NEXUS42_REAL_MAINT_PASS "+layout+" "+mode+" "+side+" "+ph+" "+nonce+"\n";}
    private static void explicitArm(){
        var l=LegacyMaintenanceFence.tryArm(server,nonce);
        check(l!=null&&l.matches(server,nonce)&&!l.matches(null,nonce)&&!l.matches(server,UUID.randomUUID()),"explicit owner/nonce lease");
    }
    private static void historic()throws Exception{
        check(originalMeta.equals(metadata.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess()))&&originalClaims.equals(claims.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess())),"complete metadata and claims unchanged in JVM");
        check(hub.getBlockState(new BlockPos(0,64,0)).is(net.minecraft.world.level.block.Blocks.EMERALD_BLOCK)&&hub.getBlockState(new BlockPos(36,63,-9)).is(net.minecraft.world.level.block.Blocks.LAPIS_BLOCK),"historical custom blocks intact");
        var old=UUID.fromString(Files.readAllLines(Path.of("disposable.guard")).get(2));
        for(var pos:List.of(new BlockPos(1,64,0),new BlockPos(190,100,190))){
            check(hub.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,"historical chest exists");
            var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)hub.getBlockEntity(pos);
            check(chest.getItem(0).is(Items.DIAMOND)&&chest.getItem(0).getCount()==(pos.getX()==1?7:11)&&old.equals(chest.getPersistentData().getUUID("qa_legacy42_opaque")),"chest items and opaque data intact");
        }
        var foreign=hub.getEntity(UUID.fromString("98414200-4b71-4a99-a259-000000000042"));
        check(foreign instanceof net.minecraft.world.entity.Display.ItemDisplay&&foreign.getTags().contains("qa_foreign_display")&&old.equals(foreign.getPersistentData().getUUID("qa_legacy42_opaque")),"same foreign physical entity retained");
    }
    private static void readbackWitness()throws Exception{
        historic();var n=hub.getEntity(UUID.fromString(guideId));
        if(!passive&&mode.equals("control"))check(n==null,"second JVM sees discarded default guide");
        else check(n instanceof HubNpc g&&!g.isRemoved()&&g.belongsToGeneration(generation+(!passive&&mode.equals("hold")?1:0)),"second JVM reads guide UUID and exact generation");
        if(!target.equals("-")){
            var a=target.split(" ");check(a.length==3,"exact target");var pos=new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
            var state=hub.getBlockState(pos);check(sites.contains(pos)&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(deviceId),"same actual persisted service block");
            check(ServiceBlock.isEngaged(state)==(!passive&&mode.equals("hold"))&&!hub.getBlockTicks().hasScheduledTick(pos,state.getBlock()),"new JVM sees callback outcome and no duplicated scheduled tick");
        }
    }
    private static net.minecraft.network.chat.Component login(){
        return server.getPlayerList().canPlayerLogin(new InetSocketAddress("127.0.0.1",12345),new GameProfile(UUID.randomUUID(),"FluxFenceProbe"));
    }
    private static void pin(BlockPos p){
        var c=new ChunkPos(p);
        if(chunks.add(c))hub.getChunkSource().addRegionTicket(TICKET,c,2,c);
    }
    private static String residencyProblem(){
        for(var c:chunks){
            boolean full=hub.getChunkSource().getChunkNow(c.x,c.z)!=null;
            boolean entities=hub.areEntitiesLoaded(c.toLong());
            boolean ticking=hub.isPositionEntityTicking(new BlockPos(c.getMinBlockX()+8,65,c.getMinBlockZ()+8));
            if(!full||!entities||!ticking)return "chunk="+c.x+","+c.z+" full="+full+" entities="+entities+" ticking="+ticking;
        }
        return null;
    }
    private static void heldChecks()throws Exception{
        var answer=login();
        check(answer!=null&&answer.equals(LegacyMaintenanceFence.deniedLogin()),"actual PlayerList.canPlayerLogin veto");
        check(server.getPlayerList().getPlayers().isEmpty(),"actor never admitted");
        check(LegacyMaintenanceFence.tryArm(server,nonce)==null,"one-shot no second arm");
        var beforeMeta=metadata.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess());
        try{metadata.markBuilt(layout+1);throw new AssertionError("retained metadata writer accepted");}
        catch(IllegalStateException expected){check(expected.getMessage().equals("MineFlux exclusive maintenance: writer refused"),"exact HubData refusal");check(beforeMeta.equals(metadata.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess())),"retained HubData unchanged");}
        var beforeClaims=claims.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess());
        check(!claims.claim(UUID.randomUUID(),0)&&beforeClaims.equals(claims.save(new net.minecraft.nbt.CompoundTag(),hub.registryAccess())),"retained claim rejected without replacement");
        var fake=new FakePlayer(hub,new GameProfile(UUID.randomUUID(),"FluxFenceFake"));
        var before=Profile.of(fake);
        var path=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(fake.getUUID()+".dat");
        check(!Files.exists(path),"synthetic actor no existing profile");
        try{Profile.save(fake,before.withCoins(999));throw new AssertionError("profile write accepted");}
        catch(IllegalStateException expected){check(expected.getMessage().equals("MineFlux exclusive maintenance: profile write refused"),"exact profile refusal");check(!Files.exists(path)&&Profile.of(fake).equals(before),"persistent profile write failed before IO");}
        check(!LegacyMaintenanceFence.actor(fake),"direct actor rejected");
        fake.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        check(HubManager.ensureBuilt(server)==null,"legacy build entry denied");
    }
    private static void tick(ServerTickEvent.Post e){
        try{
            if(done||e.getServer()!=server)return;
            if(++ticks>1600)throw new IllegalStateException("REAL-MAINT timeout");
            String problem=residencyProblem();
            if(problem!=null){if(ticks>=FULL_BY)throw new IllegalStateException("missed continuous FULL/entity residency at fixed tick "+ticks+" "+problem);return;}
            if(ticks==FULL_BY)check(true,"FULL/entity residency achieved by fixed tick "+FULL_BY+" ("+chunks.size()+" chunks), required continuously");
            if(reopen){
                if(ticks<REOPEN_END)return;
                check(ticks==REOPEN_END&&(!passive||ticks==goalTicks),"exact predeclared reopen boundary");
                readbackWitness();finish();return;
            }
            if(ticks<PRIME_AT)return;
            if(passive){
                if(goalArm>=0&&ticks==goalArm){explicitArm();armAt=ticks;}
                if(goalArm>=0&&ticks>goalArm)check(armAt==goalArm,"matched arm boundary");
                if(ticks==goalTicks){historic();finish();}else check(ticks<goalTicks,"exact passive tick window");
                return;
            }
            if(!armed){
                check(ticks==PRIME_AT,"predeclared native setup tick");
                if(mode.equals("plan")){
                    var pos=new BlockPos(0,64,0);var before=hub.getBlockState(pos);
                    check(!before.isAir(),"non-empty historical witness");
                    var leaseMatched=new java.util.concurrent.atomic.AtomicBoolean();
                    try{
                        HubManager.place(hub,sink->{
                            sink.set(pos.getX(),pos.getY(),pos.getZ(),"minecraft:air");
                            var lease=LegacyMaintenanceFence.tryArm(server,nonce);
                            check(lease!=null&&lease.matches(server,nonce),"arm inside precommit plan consumer");leaseMatched.set(true);armAt=ticks;
                        });
                        throw new AssertionError("writer accepted after arm");
                    }catch(IllegalStateException expected){check(leaseMatched.get()&&"MineFlux exclusive maintenance: writer refused".equals(expected.getMessage()),"exact final writer veto");check(!LegacyMaintenanceFence.allows(server)&&hub.getBlockState(pos).equals(before),"final write veto before any change");}
                    heldChecks();historic();finish();return;
                }
                guide=(HubNpc)hub.getEntity(GUIDE.uuid(metadata.generation()));
                check(guide!=null&&!guide.isRemoved(),"stable historical guide loaded");
                for(var p:sites){
                    var state=hub.getBlockState(p);
                    if(state.getBlock() instanceof ServiceBlock&&!ServiceBlock.isEngaged(state)&&NexusDevices.at(p.getX(),p.getY(),p.getZ())!=null){device=p;deviceType=state.getBlock();break;}
                }
                check(device!=null,"real authored inactive service");
                target=device.getX()+" "+device.getY()+" "+device.getZ();deviceId=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(deviceType).toString();
                check(guide.belongsToGeneration(generation)&&HubManager.validManaged(hub,guide),"established actual guide before fixture preparation");
                ServiceBlock.engage(hub,device.getX(),device.getY(),device.getZ());
                check(ServiceBlock.isEngaged(hub.getBlockState(device))&&hub.getBlockTicks().hasScheduledTick(device,deviceType),"native delayed callback queued");
                guide.configure(HubLayout.Role.GUIDE,metadata.generation()+1);guide.tickCount=39;
                startTicks=hub.getGameTime();
                if(mode.equals("hold")){
                    var lease=LegacyMaintenanceFence.tryArm(server,nonce);
                    check(lease!=null&&lease.matches(server,nonce),"explicit held lease");armAt=ticks;
                    heldChecks();
                }
                armed=true;return;
            }
            if(ticks<CALLBACK_END)return;
            check(ticks==CALLBACK_END&&hub.getGameTime()==startTicks+20,"fixed native callback observation window");
            check(!hub.getBlockTicks().hasScheduledTick(device,deviceType),"actual native scheduled tick consumed");
            check(ServiceBlock.isEngaged(hub.getBlockState(device))==mode.equals("hold"),"real scheduled block mutation refused vs default");
            check(guide.isRemoved()!=mode.equals("hold"),"real native stale guide cleanup refused vs default");
            if(mode.equals("hold"))check(hub.getEntity(GUIDE.uuid(metadata.generation()))==guide&&guide.belongsToGeneration(metadata.generation()+1),"same stale entity identity retained");
            historic();finish();
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static void finish()throws Exception{
        done=true;
        for(var c:chunks)hub.getChunkSource().removeRegionTicket(TICKET,c,2,c);
        check(server.saveEverything(false,true,true),"disk checkpoint only in disposable fixture");
        virginCandidates();
        long end=server.overworld().getGameTime();
        int wantTicks=reopen?REOPEN_END:Set.of("admission-before","busy").contains(mode)?0:mode.equals("plan")?PRIME_AT:CALLBACK_END;
        int wantArm=reopen?0:Set.of("hold","plan").contains(mode)?PRIME_AT:-1;
        check(end-beginning==ticks&&ticks==wantTicks&&armAt==wantArm,"complete predeclared native clock");
        if(passive)check(ticks==goalTicks&&armAt==goalArm,"exact replicated elapsed and arm");
        if(!reopen)Files.writeString(Path.of("REAL-MAINT-WITNESS"),String.join("\n",nonce.toString(),mode,side,Integer.toString(generation),guideId,target,deviceId)+"\n",StandardOpenOption.CREATE_NEW);
        Files.writeString(Path.of("REAL-MAINT-CLOCK-"+phase),String.join("\n",nonce.toString(),mode,side,phase,Integer.toString(layout),Integer.toString(ticks),Long.toString(beginning),Long.toString(end),Integer.toString(armAt))+"\n",StandardOpenOption.CREATE_NEW);
        Files.writeString(Path.of("REAL-MAINT-PASS-"+phase),marker(phase),StandardOpenOption.CREATE_NEW);
        server.halt(false);
    }
}
