package br.com.mineflux.hub;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.NexusStations;
import br.com.mineflux.core.NexusDevices;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import br.com.mineflux.registry.ServiceBlock;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native tick witness. No fake timers, no journal/pointer/activation; login is the actual HubEvents callback, invoked separately. */
public final class MaintenanceSmoke {
    private static MinecraftServer server;
    private static ServerLevel hub;
    private static boolean freeze,armed,done;
    private static int ticks,afterArm,checks,layout;
    private static long serviceArm;
    private static BlockPos first,second;
    private static HubNpc guide;
    private static HiddenNexusData claimedBeforeFreeze;
    private static String nonce,mode;
    private static boolean reopen,passive;
    private static int replayTicks;
    private static long startTime;
    private static UUID historicalNonce;
    private static CompoundTag historicalMetadata;
    private static final UUID DIRECT=UUID.fromString("42fa0010-1234-5678-9000-000000000001");
    private static final UUID INGRESS=UUID.fromString("42fa0010-1234-5678-9000-000000000002");
    private static final UUID DISCOVER=UUID.fromString("42fa0010-1234-5678-9000-000000000003");
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    private static final NexusMaintenance.Anchor GUIDE=NexusMaintenance.ANCHORS.stream().filter(a->a.kind()==NexusMaintenance.Kind.NPC&&a.index()==HubLayout.Role.GUIDE.ordinal()).findFirst().orElseThrow();
    private static final TicketType<ChunkPos> TICKET=TicketType.create("mineflux_qa_maintenance",Comparator.comparingLong(ChunkPos::toLong));
    private static final Set<ChunkPos> TICKETS=new LinkedHashSet<>();
    private static final List<BlockPos> SITES=new ArrayList<>();
    private static void check(boolean pass,String what){
        if(!pass)throw new IllegalStateException("Maintenance fixture "+what);
        System.out.println("NEXUS42_MAINT_CHECK "+(++checks)+" "+what);
    }
    private static void pin(BlockPos p){
        var c=new ChunkPos(p);
        if(TICKETS.add(c))hub.getChunkSource().addRegionTicket(TICKET,c,2,c);
    }
    private static boolean ready(){
        for(var c:TICKETS)if(hub.getChunkSource().getChunkNow(c.x,c.z)==null||!hub.areEntitiesLoaded(c.toLong())||
            !hub.isPositionEntityTicking(new BlockPos(c.getMinBlockX()+8,65,c.getMinBlockZ()+8)))return false;
        return true;
    }
    public static void start(ServerStartedEvent event){try{startChecked(event);}catch(Exception x){throw new IllegalStateException("maintenance start",x);}}
    private static void startChecked(ServerStartedEvent event)throws Exception{
        server=event.getServer(); var cwd=Path.of(".").toRealPath();
        nonce=System.getenv("MINEFLUX_NEXUS42_MAINT_NONCE");UUID.fromString(nonce);
        mode=System.getenv("MINEFLUX_NEXUS42_MAINT_MODE");passive="passive".equals(mode);
        String phase=System.getenv("MINEFLUX_NEXUS42_MAINT_PHASE");
        if(!(passive?Set.of("idle-exercise","idle-reopen"):Set.of("exercise","reopen")).contains(phase))throw new IllegalStateException("invalid phase/mode");
        reopen=phase.endsWith("reopen");freeze="freeze".equals(mode);layout=Integer.parseInt(System.getenv("MINEFLUX_NEXUS42_MAINT_LAYOUT"));
        check(server.isDedicatedServer()&&server.isSameThread()&&cwd.getFileName().toString().equals("nexus42-maint-world")&&
              cwd.getParent().getFileName().toString().startsWith("nexus42-maint-")&&
              Files.readString(Path.of("maint.guard")).equals(nonce+"\n"+layout+"\n"+mode+"\n")&&Set.of("control","freeze","passive").contains(mode)&&
              Files.exists(Path.of("MAINT-PASS"))==reopen&&!Files.exists(Path.of("MAINT-REOPEN"))&&server.getPlayerList().getPlayers().isEmpty(),"disposable dedicated guarded");
        startTime=server.overworld().getGameTime();
        if(passive){
            var goal=Files.readAllLines(Path.of(reopen?"MAINT-GOAL-reopen":"MAINT-GOAL-exercise"));
            check(goal.size()==4&&goal.get(0).equals(nonce)&&goal.get(1).equals(reopen?"reopen":"exercise")&&
                    UUID.fromString(goal.get(2)).toString().equals(goal.get(2))&&!nonce.equals(goal.get(2)),"independent passive replay goal");
            replayTicks=Integer.parseInt(goal.get(3));check(replayTicks>0&&replayTicks<=1600,"bounded native replay window");
            if(reopen)check(Files.readString(Path.of("MAINT-PASS")).equals("NEXUS42_MAINT_PASS layout="+layout+" mode=passive nonce="+nonce+"\n"),"same passive exercise checkpoint");
            absentCandidate();return; // No pin, actor, engagement, command, interlock, candidate request or legacy setup.
        }
        hub=server.getLevel(HubManager.HUB);
        check(hub!=null&&HubData.get(hub).version()==layout&&HubManager.isCurrentHub(hub),"actual historical 40/41");
        historicalNonce=UUID.fromString(Files.readAllLines(Path.of("disposable.guard")).get(2));
        historicalMetadata=HubData.get(hub).save(new CompoundTag(),hub.registryAccess());
        absentCandidate(); // history can include unrequested registered empty dimension metadata; do not request any candidate chunk.
        MaintenanceFence.install(server);
        if(reopen)MaintenanceFence.freeze(server);
        pin(new BlockPos(GUIDE.x(),GUIDE.y(),GUIDE.z()));
        for(var pos:List.of(new BlockPos(0,64,0),new BlockPos(36,63,-9),new BlockPos(190,100,190)))pin(pos);
        for(var s:NexusStations.ALL){
            if(SITES.size()>=16)break;
            if(NexusDevices.at(s.x(),s.y(),s.z())==null)continue;
            var p=new BlockPos(s.x(),s.y(),s.z());
            if(!SITES.contains(p)){SITES.add(p);pin(p);}
        }
        check(SITES.size()>=2,"authored service candidates");
        if(reopen){
            check(Files.readString(Path.of("MAINT-PASS")).equals("NEXUS42_MAINT_PASS layout="+layout+" mode="+mode+" nonce="+nonce+"\n"),"same previous native checkpoint");
            var lines=Files.readAllLines(Path.of("MAINT-OBSERVED"));
            check(lines.size()==5&&lines.get(0).equals(nonce)&&lines.get(3).equals(GUIDE.uuid(HubData.get(hub).generation()).toString())&&lines.get(4).equals(metaIdentity()),"same expected actual target UUID");
            first=point(lines.get(1));second=point(lines.get(2));
            check(SITES.contains(first)&&SITES.contains(second)&&!first.equals(second),"reopen witness points remain authored");
        }
    }
    private static String metaIdentity(){
        return historicalMetadata.getInt("version")+" "+historicalMetadata.getInt("generation")+" "+
            historicalMetadata.getBoolean("gearDisplaysMounted")+" "+historicalMetadata.getBoolean("portalDisplaysMounted");
    }
    private static void historicWitness(){
        check(historicalMetadata.equals(HubData.get(hub).save(new CompoundTag(),hub.registryAccess())),"historical hub metadata unchanged in JVM");
        check(hub.getBlockState(new BlockPos(0,64,0)).is(net.minecraft.world.level.block.Blocks.EMERALD_BLOCK)&&
              hub.getBlockState(new BlockPos(36,63,-9)).is(net.minecraft.world.level.block.Blocks.LAPIS_BLOCK),"actual historical custom block witnesses");
        for(var pos:List.of(new BlockPos(1,64,0),new BlockPos(190,100,190))){
            check(hub.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,"historic chest present");
            var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)hub.getBlockEntity(pos);
            check(chest.getItem(0).is(net.minecraft.world.item.Items.DIAMOND)&&chest.getItem(0).getCount()==(pos.getX()==1?7:11)&&
                historicalNonce.equals(chest.getPersistentData().getUUID("qa_legacy42_opaque")),"historic chest inventory and opaque nonce intact");
        }
        var foreign=hub.getEntity(UUID.fromString("98414200-4b71-4a99-a259-000000000042"));
        check(foreign instanceof net.minecraft.world.entity.Display.ItemDisplay&&foreign.getTags().contains("qa_foreign_display")&&
            historicalNonce.equals(foreign.getPersistentData().getUUID("qa_legacy42_opaque")),"foreign entity identity and opaque data retained");
    }
    private static BlockPos point(String value){
        var a=value.split(" ",-1);
        if(a.length!=3)throw new IllegalStateException("invalid observed point");
        return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
    }
    private static String point(BlockPos p){return p.getX()+" "+p.getY()+" "+p.getZ();}
    private static void engage(BlockPos p){ServiceBlock.engage(hub,p.getX(),p.getY(),p.getZ());}
    private static boolean active(BlockPos p){return ServiceBlock.isEngaged(hub.getBlockState(p));}
    private static final class Probe extends FakePlayer{
        Probe(ServerLevel l,UUID id,String name){
            super(l,new GameProfile(id,name));
            var dummy=connection.getConnection();
            if(dummy.channel()==null){
                if(fixtureChannel!=null)throw new IllegalStateException("fixture dummy changed");
                fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
            }
            if(dummy.channel()!=fixtureChannel||!fixtureChannel.isActive())throw new IllegalStateException("fixture channel not active");
        }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component msg,boolean bar){}
        @Override public void teleportTo(ServerLevel dst,double x,double y,double z,float yaw,float pitch){
            super.teleportTo(dst,x,y,z,yaw,pitch);
            check(serverLevel()==dst,"actual actor dimension transition");
            moveTo(x,y,z,yaw,pitch);setOnGround(true);setDeltaMovement(Vec3.ZERO);
        }
    }
    private static void claimAndIngress()throws Exception{
        // Existing authoritative SavedData object held before freeze would otherwise be a bypass.
        var claims=claimedBeforeFreeze;check(claims==HiddenNexusData.get(hub),"same pre-freeze SavedData owner");var before=claims.save(new CompoundTag(),hub.registryAccess());
        check(!before.getCompound("claims").contains(DIRECT.toString())&&!before.getCompound("claims").contains(DISCOVER.toString()),"fresh synthetic QA identities");
        boolean got=claims.claim(DIRECT,0);
        check(got!=freeze&&MaintenanceFence.count("claim.commit",!freeze)>0,"direct real claim commit controlled");
        check(!claims.claim(DIRECT,0),"repeat or held claim denied");
        var discover=new Probe(hub,DISCOVER,"FluxMaintDiscover");
        var site=HubLayout.secretSites()[0];
        discover.moveTo(site[0]+.5,site[1],site[2]+.5,0,0);discover.setShiftKeyDown(true);discover.tickCount=10;
        var profile=Profile.of(discover);
        check(br.com.mineflux.core.HiddenNexusDiscovery.find(discover.getBlockX(),discover.getBlockY(),discover.getBlockZ(),discover.isShiftKeyDown(),HubLayout.secretSites())==0,"secret discovery real geometry precondition");
        var cb=HubEvents.class.getDeclaredMethod("discover",ServerPlayer.class);cb.setAccessible(true);cb.invoke(null,discover);
        check(Profile.of(discover).coins()==profile.coins()+(freeze?0:2500),"actual discovery payout controlled");
        cb.invoke(null,discover);
        check(Profile.of(discover).coins()==profile.coins()+(freeze?0:2500),"same discovery no repeat payout");
        var after=claims.save(new CompoundTag(),hub.registryAccess());
        if(freeze)check(before.equals(after),"claim SavedData unchanged in freeze");
        else check(after.getCompound("claims").getInt(DIRECT.toString())==1&&after.getCompound("claims").getInt(DISCOVER.toString())==1,"control stores exact claim masks");
        // Prove actual HubEvents login callback separately, not a real multiplayer handshake or all-bus mutation audit.
        var actor=new Probe(server.overworld(),INGRESS,"FluxMaintIngress");
        actor.moveTo(70.5,75,-90.5,0,0);actor.serverLevel().addNewPlayer(actor);
        var initial=Profile.of(actor);
        check(!initial.visited()&&!initial.round().exists(),"synthetic new actor, no old receipt touched");
        var login=HubEvents.class.getDeclaredMethod("onLogin",PlayerEvent.PlayerLoggedInEvent.class);login.setAccessible(true);
        login.invoke(null,new PlayerEvent.PlayerLoggedInEvent(actor));
        check((actor.serverLevel()==hub)!=freeze&&Profile.of(actor).visited()!=freeze,"actual HubEvents login route and profile visited gated");
        if(freeze){
            check(Profile.of(actor).equals(initial),"blocked login did not modify profile");
            HubManager.travel(actor,HubLayout.Sector.PLAZA);
            check(actor.serverLevel()==server.overworld()&&Profile.of(actor).equals(initial)&&MaintenanceFence.count("hub.travel",false)>0,"direct travel bypass blocked");
            check(HubManager.ensureBuilt(server)==null&&MaintenanceFence.count("hub.build",false)>0,"direct legacy builder blocked");
        }else check(actor.serverLevel()==hub,"control travelled to old map only");
        actor.remove(Entity.RemovalReason.DISCARDED);
        discover.remove(Entity.RemovalReason.DISCARDED);
        check(server.getPlayerList().getPlayers().isEmpty(),"no fixture actor added to real PlayerList");
    }
    private static void arm()throws Exception{
        var real=new ArrayList<BlockPos>();
        for(var p:SITES)if(hub.getBlockState(p).getBlock() instanceof ServiceBlock b&&!active(p)&&
            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString().equals("mineflux:"+NexusDevices.at(p.getX(),p.getY(),p.getZ())))real.add(p);
        historicWitness();
        check(real.size()>=2,"existing correctly authored inactive ServiceBlocks (no fixture block replacement)");
        first=real.get(0);second=real.get(1);
        var e=hub.getEntity(GUIDE.uuid(HubData.get(hub).generation()));
        check(e instanceof HubNpc&&!e.isRemoved(),"existing historical physical guide loaded");
        guide=(HubNpc)e;
        check(HubManager.validManaged(hub,guide)&&guide.belongsToGeneration(HubData.get(hub).generation()),"before test-only stale NPC injection");
        // Deliberate controlled defect injected in the disposable clone only; same in each arm.
        guide.configure(HubLayout.Role.GUIDE,HubData.get(hub).generation()+1);
        guide.tickCount=30;
        claimedBeforeFreeze=HiddenNexusData.get(hub);
        MaintenanceFence.watch(hub,first,guide.getUUID());
        engage(first);serviceArm=hub.getGameTime();
        check(active(first)&&MaintenanceFence.count("service.engage",true)>0,"real engage sets ACTIVE and schedules its own 12 tick callback");
        if(freeze){
            // Real place() starts authorized; callback closes the gate after queued cells were captured.
            boolean denied=false;
            try{HubManager.place(hub,sink->{
                sink.set(first.getX(),first.getY(),first.getZ(),"minecraft:stone");
                MaintenanceFence.freeze(server);
            });}
            catch(IllegalStateException expected){
                if(!"maintenance final block write".equals(expected.getMessage()))throw expected;denied=true;
            }
            check(denied&&MaintenanceFence.count("hub.place",true)>0&&MaintenanceFence.count("hub.place.write",false)==1&&active(first),
                "actual final layout write denied after authorized plan capture; target unchanged");
        }
        var visitor=new Probe(hub,UUID.fromString("42fa0010-1234-5678-9000-000000000004"),"FluxMaintVisitor");
        visitor.moveTo(guide.getX()+1,guide.getY(),guide.getZ(),0,0);
        check(HubManager.validManaged(hub,guide),"target keeps original UUID/tag/role after injected generation mismatch");
        var result=guide.interactAt(visitor,Vec3.ZERO,net.minecraft.world.InteractionHand.MAIN_HAND);
        check(result.consumesAction()!=freeze&&MaintenanceFence.count("hub.inHub",!freeze)>0,"actual NPC use controlled by inHub gate");
        if(freeze)check(result==net.minecraft.world.InteractionResult.PASS,"held NPC has no serving response");
        engage(second);
        check(active(second)!=freeze,"new service engagement after freeze boundary");
        visitor.moveTo(second.getX()+.5,second.getY(),second.getZ()+1.5,0,0);
        var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(second),net.minecraft.core.Direction.NORTH,second,false);
        var use=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(visitor,net.minecraft.world.InteractionHand.MAIN_HAND,second,hit);
        var callback=HubEvents.class.getDeclaredMethod("onUseBlock",net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class);
        callback.setAccessible(true);callback.invoke(null,use);
        check(use.isCanceled()&&MaintenanceFence.count("hub.blockUse",!freeze)>0,"real right-click station callback controlled");
        check((use.getCancellationResult()==net.minecraft.world.InteractionResult.SUCCESS)!=freeze,"held service has no success response");
        visitor.remove(Entity.RemovalReason.DISCARDED);
        // Separate load-event callback: gate must retain unfamiliar old entities, not drop them on join.
        var obsolete=ModContent.HUB_NPC.get().create(hub);
        check(obsolete!=null,"actual test entity");
        obsolete.configure(HubLayout.Role.GUIDE,HubData.get(hub).generation()+1);
        var join=new EntityJoinLevelEvent(obsolete,hub);
        NeoForge.EVENT_BUS.post(join);
        check(join.isCanceled()!=freeze,"actual event bus obsolete join cleanup gated; fixture did not spawn extra NPC");
        armed=true;
        System.out.println("NEXUS42_MAINT_ARM clock="+serviceArm+" first="+first+" second="+second);
    }
    public static void tick(ServerTickEvent.Post event){try{tickChecked(event);}catch(Exception x){throw new IllegalStateException("maintenance tick",x);}}
    private static void tickChecked(ServerTickEvent.Post event)throws Exception{
        if(server==null||done||event.getServer()!=server)return;
        if(++ticks>1600)throw new IllegalStateException("Maintenance runtime timeout");
        if(!server.getPlayerList().getPlayers().isEmpty())throw new IllegalStateException("unexpected real player");
        if(passive){
            if(ticks==replayTicks)finish(reopen?"MAINT-REOPEN":"MAINT-PASS",reopen?"NEXUS42_MAINT_REOPEN":"NEXUS42_MAINT_PASS");
            return;
        }
        if(reopen){
            if(!ready())return;
            if(++afterArm<16)return;
            historicWitness();
            check(active(first)==freeze&&!active(second),"new JVM sees exact durable block outcomes");
            var loaded=hub.getEntity(GUIDE.uuid(HubData.get(hub).generation()));
            check(freeze?(loaded instanceof HubNpc n&&!n.isRemoved()&&n.belongsToGeneration(HubData.get(hub).generation()+1)&&historicalNonce.equals(n.getPersistentData().getUUID("qa_legacy42_opaque"))):loaded==null,
                "new JVM reads preserved stale NPC vs discarded baseline UUID");
            var c=HiddenNexusData.get(hub).save(new CompoundTag(),hub.registryAccess()).getCompound("claims");
            check(c.getInt(DIRECT.toString())==(freeze?0:1)&&c.getInt(DISCOVER.toString())==(freeze?0:1),"new JVM reads exact durable claim masks");
            var claimant=new Probe(hub,DISCOVER,"FluxMaintDiscover");
            var actor=new Probe(server.overworld(),INGRESS,"FluxMaintIngress");
            check(Profile.of(claimant).coins()==(freeze?0:2500)&&Profile.of(actor).visited()!=freeze,"new JVM reads actual stored claimant and ingress profiles");
            claimant.remove(Entity.RemovalReason.DISCARDED);actor.remove(Entity.RemovalReason.DISCARDED);
            absentCandidate();
            finish("MAINT-REOPEN","NEXUS42_MAINT_REOPEN");
            return;
        }
        if(!armed){if(ready())arm();return;}
        if(!ready())throw new IllegalStateException("lost FULL/entity residency");
        afterArm++;
        if(afterArm<16)return;
        if(afterArm==16){
            check(hub.getGameTime()>=serviceArm+12,"native scheduler passed actual deadline");
            check(MaintenanceFence.lastServiceTick()>=serviceArm+12&&MaintenanceFence.count("service.tick.target",!freeze)==1,
                "actual callback reached guard (not a missed/unloaded timer)");
            check(active(first)==freeze&&(!active(second)),"scheduled ACTIVE=false write blocked or performed as appropriate");
            check(guide.isRemoved()!=freeze&&MaintenanceFence.count("npc.tick.target",!freeze)>0,"actual native entity tick stale guide side effect controlled");
            if(!freeze)check(MaintenanceFence.count("npc.discard.target",true)==1,"real self-cleanup path executed");
            else check(MaintenanceFence.count("npc.discard.target",true)==0,"no stale-NPC discard after gate");
            claimAndIngress();
        }
        if(afterArm<24)return;
        historicWitness();
        check(active(first)==freeze,"delayed service result persists in memory through final checkpoint");
        absentCandidate();
        Files.writeString(Path.of("MAINT-OBSERVED"),nonce+"\n"+point(first)+"\n"+point(second)+"\n"+guide.getUUID()+"\n"+metaIdentity()+"\n",StandardOpenOption.CREATE_NEW);
        System.out.println("NEXUS42_MAINT_COUNTS checks="+checks+" tickPermit="+MaintenanceFence.count("service.tick.target",true)+" tickDeny="+MaintenanceFence.count("service.tick.target",false)+" npcDiscard="+MaintenanceFence.count("npc.discard.target",true));
        finish("MAINT-PASS","NEXUS42_MAINT_PASS");
    }
    private static boolean stagingMarker(String name){
        return name.startsWith("mineflux_nexus42")||name.startsWith("mineflux_nexus_v2")||
            name.startsWith("mineflux-pilot-")||name.startsWith("mineflux_pilot")||
            name.startsWith("mineflux_active_generation")||name.equals("nexus42-backup.manifest");
    }
    private static void absentCandidate()throws Exception{
        var world=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        // CI 51822109057 inherited real empty nexus_v2 metadata from historical verify.
        // Merely registering the dimension isn't serving; never load or request a candidate chunk.
        for(String id:List.of("nexus_v2","mines_v2")){
            var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,br.com.mineflux.MineFlux.id(id));
            var dir=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(key,world);
            check(br.com.mineflux.core.HubStorageProtection.virginStorage(dir),"candidate virgin region/entity/poi storage "+id);
            if(Files.exists(dir,LinkOption.NOFOLLOW_LINKS)){
                try(var paths=Files.walk(dir)){
                    for(var path:paths.toList()){
                        String rel=dir.relativize(path).toString().replace(java.io.File.separatorChar,'/');
                        check(!Files.isSymbolicLink(path),"candidate no symbolic link "+id+"/"+rel);
                        if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)){
                            check(Set.of("","data","region","poi","entities").contains(rel),"candidate known empty/metadata directory "+id+"/"+rel);
                        }else{
                            check(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&
                                Set.of("data/neoforge_data_attachments.dat","data/raids.dat").contains(rel),"candidate only known engine metadata "+id+"/"+rel);
                        }
                    }
                }
            }
            var level=server.getLevel(key);
            if(level!=null){
                check(level.players().isEmpty()&&!level.getAllEntities().iterator().hasNext(),"candidate no live players or entities "+id);
                check(level.getChunkSource().getLoadedChunksCount()==0,"candidate no loaded chunks "+id);
            }
        }
        try(var all=Files.walk(world)){
            check(all.noneMatch(p->stagingMarker(p.getFileName().toString())),"no opt-in journal, lock, owner, pointer or reservation marker");
        }
    }
    private static void finish(String marker,String label)throws Exception{
        for(var c:TICKETS)hub.getChunkSource().removeRegionTicket(TICKET,c,2,c);
        TICKETS.clear();
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            fixtureChannel.finishAndReleaseAll();
            check(!fixtureChannel.isOpen(),"test connection closed");
        }
        check(server.saveEverything(false,true,true),"native durable checkpoint; vanilla writes not claimed absent");
        absentCandidate(); // Verify actual checkpoint too; closed-world Python oracle verifies exact metadata bytes.
        String phase=reopen?"reopen":"exercise";
        long endTime=server.overworld().getGameTime();
        check(ticks>0&&endTime-startTime==ticks,"native time window equals observed ServerTick.Post count");
        Files.writeString(Path.of("MAINT-CLOCK-"+phase),String.join("\n",nonce,Integer.toString(layout),mode,phase,Integer.toString(ticks),
            Long.toString(startTime),Long.toString(endTime))+"\n",StandardOpenOption.CREATE_NEW);
        Files.writeString(Path.of(marker),label+" layout="+layout+" mode="+mode+" nonce="+nonce+"\n",StandardOpenOption.CREATE_NEW);
        done=true;server.halt(false);
    }
    private MaintenanceSmoke(){}
}
