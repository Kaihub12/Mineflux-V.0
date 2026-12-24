package br.com.mineflux.qa;

import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.HiddenNexusDiscovery;
import br.com.mineflux.core.qa.QaViews;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import br.com.mineflux.net.TestNet;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Disposable dedicated server; real OP lookup, TestService, player positions,
 * generated hub, collisions and protected-state revalidation. No graphical
 * rendering or human clients are claimed. The fixture edits its own test world only. */
public final class QaPrintSmoke {
    static final String MARKER="QA_PRINTS_OK generated hub; real permission, state, angles, collision, isolation";
    private static MinecraftServer server;
    private static ServerLevel hub;
    private static Probe owner,peer,outsider;
    private static List<ServerPlayer> fakeOnline;
    private static Map<UUID,ServerPlayer> fakeById;
    private static final List<Probe> ownProbes=new ArrayList<>();
    // NeoForge 21.1.244 FakePlayerNetHandler uses ONE static dummy Connection.
    // Registry entries trigger real synchronizeTime/hasChannel. Attach exactly one
    // in-process channel BEFORE exposing probes in PlayerList. No socket, login,
    // real client or negotiated mod payloads; test executors remain unchanged.
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    private static void attachFixtureChannel(FakePlayer probe){
        var dummy=probe.connection.getConnection();
        if(fixtureChannel==null){
            if(dummy.channel()!=null)throw new IllegalStateException("fixture does not own existing fake transport");
            fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
            net.neoforged.neoforge.network.registration.ChannelAttributes.setConnectionType(dummy,
                    net.neoforged.neoforge.network.connection.ConnectionType.OTHER);
            net.neoforged.neoforge.network.registration.ChannelAttributes.setPayloadSetup(dummy,
                    net.neoforged.neoforge.network.registration.NetworkPayloadSetup.empty());
        }
        if(dummy.channel()!=fixtureChannel||!fixtureChannel.isActive())
            throw new IllegalStateException("shared synthetic connection is not attached to owned active channel");
        var setup=net.neoforged.neoforge.network.registration.ChannelAttributes.getPayloadSetup(dummy);
        if(setup==null||!setup.channels().isEmpty())
            throw new IllegalStateException("synthetic transport must not advertise negotiated mod channels");
    }
    private static void closeFixtureChannel(){
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            boolean pending=fixtureChannel.finishAndReleaseAll();
            if(pending||fixtureChannel.isOpen())
                throw new IllegalStateException("fixture transport did not close empty");
        }
    }

    @SuppressWarnings("unchecked")
    private static void registry()throws Exception{
        // NeoForge returns an unmodifiable view. Use the actual lists only in this
        // guarded disposable test server, matching MfAdminSmoke.
        Field l=PlayerList.class.getDeclaredField("players"),m=PlayerList.class.getDeclaredField("playersByUUID");
        l.setAccessible(true);m.setAccessible(true);
        fakeOnline=(List<ServerPlayer>)l.get(server.getPlayerList());
        fakeById=(Map<UUID,ServerPlayer>)m.get(server.getPlayerList());
        check(fakeOnline.isEmpty()&&fakeById.isEmpty(),"no real clients in synthetic registry");
    }
    private static void cleanup(){
        RuntimeException failure=null;
        for(Probe p:ownProbes){
            // Remove global registry entries before closing the shared channel.
            if(fakeOnline!=null)fakeOnline.remove(p);
            if(fakeById!=null)fakeById.remove(p.getUUID(),p);
            try{
                TestService.cancel(p);
                if(p.serverLevel().getEntity(p.getUUID())==p)
                    p.serverLevel().removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }catch(RuntimeException ex){
                if(failure==null)failure=ex;else failure.addSuppressed(ex);
            }
        }
        ownProbes.clear();
        try{closeFixtureChannel();}catch(RuntimeException ex){
            if(failure==null)failure=ex;else failure.addSuppressed(ex);
        }
        if(failure!=null)throw failure;
    }
    public static void stopping(ServerStoppingEvent e){if(server==e.getServer())cleanup();}
    private static QaViews.View target,other;
    private static int ticks,checks,caseIndex,started,priorTransits;
    private static boolean waiting,checkingCancel,checkingRevocation;
    private static int coldDeadline;
    private static State before,peerBefore;
    private static BlockState original;
    private static BlockPos feet;
    private record State(Profile profile,CompoundTag persistent,ListTag inventory,int xp,int xpLevel,String disk){}
    private static final class Probe extends FakePlayer {
        int transits;
        Probe(ServerLevel l,int n){super(l,new GameProfile(UUID.fromString(String.format("a7c05400-276a-41da-9fc2-0000000000%02d",n)),"QaPrint"+n));attachFixtureChannel(this);}
        @Override public void displayClientMessage(net.minecraft.network.chat.Component msg,boolean bar){}
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            if(l!=serverLevel())throw new IllegalStateException("fixture only covers same-world transfers");
            super.teleportTo(l,x,y,z,yaw,pitch);
            moveTo(x,y,z,yaw,pitch);setOnGround(true);transits++;
        }
    }
    private static void check(boolean ok,String label){
        if(!ok)throw new IllegalStateException("QA print fixture: "+label);
        System.out.println("QA_PRINT_CHECK_OK "+(++checks)+" "+label);
    }
    private static State state(Probe p){
        try{
            var path=p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(p.getUUID()+".dat");
            String disk=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
            return new State(Profile.of(p),p.getPersistentData().copy(),p.getInventory().save(new ListTag()),p.totalExperience,p.experienceLevel,disk);
        }catch(Exception ex){throw new IllegalStateException("fixture profile snapshot",ex);}
    }
    private static void unchanged(Probe p,State old,String msg){check(state(p).equals(old),msg);}
    private static BlockPos at(QaViews.View v){return BlockPos.containing(v.x(),v.y(),v.z());}
    private static void place(Probe p,QaViews.View v){
        p.moveTo(v.x(),v.y(),v.z(),v.yaw(),v.pitch());
        p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);
    }
    private static Probe spawn(ServerLevel l,int id,QaViews.View v){
        var p=new Probe(l,id);ownProbes.add(p);p.setGameMode(GameType.ADVENTURE);
        if(v!=null)place(p,v);else {var b=l.getSharedSpawnPos();p.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);}
        l.addNewPlayer(p);
        // Actual command/payload code authenticates both the current level and global login identity.
        fakeOnline.add(p);fakeById.put(p.getUUID(),p);
        Profile.save(p,Profile.EMPTY.withCoins(49_123L+id).withVisited().withPreviousMode(GameType.SURVIVAL.getId()));
        var old=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        old.putString("fixture_other_mod","preserve");
        p.getInventory().setItem(8,new ItemStack(Items.DIAMOND,3));p.totalExperience=90+id;
        return p;
    }
    private static final java.util.Map<Probe,TestNet.Request> selections=new java.util.IdentityHashMap<>();
    private static TestNet.View wire(Probe p,TestNet.Request req){
        var v=TestService.execute(p,req);
        check(req.requestId().equals(v.requestId()),"every valid direct reply has exact correlation UUID");
        return v;
    }
    private static TestNet.View request(Probe p,String id){
        var req="__cancel".equals(id)&&selections.containsKey(p)
                ?new TestNet.Request(id,selections.get(p).requestId()):new TestNet.Request(id);
        if(!id.isEmpty()&&!"__cancel".equals(id))selections.put(p,req);
        return wire(p,req);
    }
    private static boolean moved(TestNet.View v){return "moved".equals(v.feedback());}
    private static boolean loading(TestNet.View v){return "loading".equals(v.feedback());}
    private static boolean samePose(Probe p,QaViews.View v){
        return p.serverLevel()==hub&&p.position().distanceToSqr(v.x(),v.y(),v.z())<.001
                &&Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot()-v.yaw()))<.01
                &&Math.abs(p.getXRot()-v.pitch())<.01;
    }
    private static void prep(){
        place(owner,other);
        // Only disposable fixture forces resident chunks. Production must use bounded tickets.
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            hub.getChunk((feet.getX()>>4)+x,(feet.getZ()>>4)+z);
        owner.tickCount+=16;peer.tickCount+=16;outsider.tickCount+=16;
        before=state(owner);peerBefore=state(peer);priorTransits=owner.transits;
    }
    private static void reject(TestNet.View v,String name){
        check(!moved(v)&&owner.transits==priorTransits,name+" no immediate move");
        if(loading(v)){waiting=true;started=ticks;return;}
        finishCase(false);
    }
    private static void finishCase(boolean success){
        check(success?owner.transits==priorTransits+1&&samePose(owner,target):owner.transits==priorTransits&&samePose(owner,other),
                success?"exact live destination and angle":"no delayed teleport");
        if(success){
            var prev=selections.get(owner);
            check(prev!=null&&wire(owner,prev).feedback().equals("moved")&&owner.transits==priorTransits+1,
                    "replayed completed UUID produces cached receipt, never a second teleport");
            var altered=wire(owner,new TestNet.Request(other.id(),prev.requestId()));
            check("invalid".equals(altered.feedback())&&owner.transits==priorTransits+1,
                    "same UUID with different point refused");
            // Exercise the SAME registered events that auto-admit a portal or award
            // secret coins. Check even when crouching in the screenshot position.
            for(int i=0;i<10;i++){owner.tickCount++;NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(owner));}
            owner.setShiftKeyDown(true);
            for(int i=0;i<10;i++){owner.tickCount++;NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(owner));}
            owner.setShiftKeyDown(false);
            check(owner.transits==priorTransits+1&&samePose(owner,target),"20 live player-tick handlers caused no implicit movement");
        }
        unchanged(owner,before,"owner profile, persisted NBT, inventory and XP unchanged");
        unchanged(peer,peerBefore,"other player progression, inventory and NBT unchanged");
        if(original!=null){hub.setBlock(feet,original,3);original=null;}
        if(caseIndex==3||caseIndex==4)Profile.save(owner,before.profile().withRound(MiningRound.EMPTY));
        if(caseIndex==6)owner.setShiftKeyDown(false);
        waiting=false;caseIndex++;
    }
    private static void codecs(){
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            var req=new TestNet.Request(target.id());
            TestNet.Request.CODEC.encode(buf,req);
            check(TestNet.Request.CODEC.decode(buf).equals(req)&&buf.readableBytes()==0,"actual request codec carries point and correlation UUID only");
            buf.clear();
            var result=new TestNet.View(true,"moved",target.id(),req.requestId());
            TestNet.View.CODEC.encode(buf,result);
            check(TestNet.View.CODEC.decode(buf).equals(result)&&buf.readableBytes()==0,"actual view codec exact consumption");
            buf.clear();
            try{buf.writeUtf("x".repeat(41));TestNet.Request.CODEC.decode(buf);throw new AssertionError("oversized request accepted");}
            catch(io.netty.handler.codec.DecoderException expected){check(true,"actual wire rejects >40 chars");}
        }finally{buf.release();}
    }
    private static QaViews.View cold(){
        // Candidate not present in any adjacent chunk; move only if service
        // explicitly returns loading, so an expired or canceled ticket is testable.
        for(var v:QaViews.all()){
            if(v.manual()||v.zone()!=QaViews.Zone.HUB||v==target||v==other)continue;
            if(v.x()*v.x()+v.z()*v.z()<1600||at(v).distSqr(at(other))<1024)continue;
            var b=at(v);
            if(hub.getChunkSource().getChunkNow(b.getX()>>4,b.getZ()>>4)==null
                    ||!hub.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(b.getX()>>4,b.getZ()>>4)))return v;
        }
        return null;
    }
    public static void run(ServerStartedEvent event){
        try{
            server=event.getServer();
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("qa-print-world")
                    &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_QA_PRINTS_ONLY")
                    &&!Files.exists(Path.of("PASSED")),"disposable world guard");
            hub=HubManager.ensureBuilt(server);
            check(hub!=null&&HubManager.isCurrentHub(hub),"generated supported production hub");
            var all=QaViews.all().stream().filter(v->v.zone()==QaViews.Zone.HUB&&!v.manual()).toList();
            check(all.size()>=2,"at least two actual hub views");
            for(var v:all){
                var b=at(v);check(MineLayout.hubPortal(b.getX(),b.getY(),b.getZ())==null
                        &&HiddenNexusDiscovery.find(b.getX(),b.getY(),b.getZ(),true,HubLayout.secretSites())<0,
                        "no automatic entry or hidden reward zone: "+v.id());
            }
            // Choose genuinely walkable targets, separate from each other's collision volumes.
            target=QaViews.find("nexus_arrival").orElseThrow();
            other=QaViews.find("nexus_tree").orElseThrow();
            for(var v:List.of(target,other)){
                var b=at(v);
                check(hub.isEmptyBlock(b)&&hub.isEmptyBlock(b.above())&&hub.getBlockState(b.below()).isFaceSturdy(hub,b.below(),Direction.UP),
                        "actual fixture floor "+v.id());
            }
            codecs();
            registry();
            feet=at(target);
            owner=spawn(hub,1,other);peer=spawn(hub,2,other);outsider=spawn(server.overworld(),3,null);
            peer.moveTo(other.x()+2,other.y(),other.z(),0,0); // peer never at owner except negative case below
            server.getPlayerList().op(owner.getGameProfile());
            server.getPlayerList().op(outsider.getGameProfile());
            check(owner.hasPermissions(2)&&outsider.hasPermissions(2)&&!peer.hasPermissions(2),"actual server operator permissions, not mocked");
        }catch(Exception e){failed(e);}
    }
    private static void failed(Exception e){try{cleanup();}catch(RuntimeException cleanup){e.addSuppressed(cleanup);}System.err.println("QA_PRINT_FAILED "+e);e.printStackTrace(System.err);throw new IllegalStateException("QA print server fixture",e);}
    public static void tick(ServerTickEvent.Post event){
        try{
            if(server==null||owner==null)return;
            if(++ticks>1800)throw new IllegalStateException("fixture deadline");
            if(checkingCancel||checkingRevocation){
                if(owner.transits!=priorTransits)throw new IllegalStateException("canceled/revoked transfer executed");
                if(ticks-started<95)return; // >80 tick lifetime, even after chunk becomes resident.
                if(checkingRevocation){
                    check(!request(owner,"").allowed(),"revoked OP remains denied");
                    server.getPlayerList().op(owner.getGameProfile());
                }
                var r=request(owner,"");check(r.allowed()&&!loading(r),"job gone after "+(checkingCancel?"cancel":"permission revocation"));
                checkingCancel=checkingRevocation=false;finishCase(false);coldDeadline=0;return;
            }
            if(waiting){
                owner.tickCount++;peer.tickCount++;outsider.tickCount++;
                if(owner.transits!=priorTransits){finishCase(caseIndex==9);return;}
                // A settled job's query is not a result receipt; denied job must never transfer.
                if(!loading(request(owner,""))&&ticks-started>=3){finishCase(caseIndex==9);return;}
                if(ticks-started>120)throw new IllegalStateException("unbounded pending task");
                return;
            }
            if(ticks%20!=0)return;
            if(caseIndex>=12){
                cleanup();Files.writeString(Path.of("PASSED"),MARKER+"\n");server.halt(false);return;
            }
            prep();
            switch(caseIndex){
                case 0 -> {
                    var s=state(peer);int n=peer.transits;
                    check(!request(peer,"").allowed(),"non-OP query refused");
                    check(!request(peer,target.id()).allowed()&&peer.transits==n,"forged request by non-OP refused");
                    unchanged(peer,s,"unauthorized requests not mutating profile");
                    check(request(owner,"").allowed()&&owner.transits==priorTransits,"authorized query is read only");
                    finishCase(false);
                }
                case 1 -> {
                    var s=state(outsider);int n=outsider.transits;
                    var r=request(outsider,target.id());check(!moved(r)&&!loading(r)&&outsider.transits==n,"no direct travel from external world");
                    unchanged(outsider,s,"external refusal has no side effects");finishCase(false);
                }
                case 2 -> {
                    for(String id:List.of("unknown_test_view","../../../mines/1","0,65,0")){
                        owner.tickCount+=20;
                        var r=request(owner,id);check(!moved(r)&&!loading(r),"unlisted coordinate/id refused");
                    }
                    for(var v:QaViews.all())if(v.manual()){
                        owner.tickCount+=20;
                        var r=request(owner,v.id());check("manual".equals(r.feedback())&&!moved(r)&&!loading(r),"manual-only point not traversable "+v.id());
                    }
                    finishCase(false);
                }
                case 3 -> {
                    long now=System.currentTimeMillis();
                    var active=new MiningRound(UUID.randomUUID().toString(),0,now,now+60_000,128,1,1,Map.of(),-1,0,false,"",0);
                    Profile.save(owner,before.profile().withRound(active));before=state(owner);
                    var r=request(owner,target.id());check(!loading(r)&&!moved(r),"active round held");finishCase(false);
                }
                case 4 -> {
                    long now=System.currentTimeMillis();
                    var pending=new MiningRound(UUID.randomUUID().toString(),0,now-20_000,now,128,1,1,Map.of("minecraft:coal",1),20,20,false,"",0);
                    Profile.save(owner,before.profile().withRound(pending));before=state(owner);
                    var r=request(owner,target.id());check(!loading(r)&&!moved(r),"pending receipt held");finishCase(false);
                }
                case 5 -> {
                    owner.setGameMode(GameType.SPECTATOR);before=state(owner);
                    var r=request(owner,target.id());check(!loading(r)&&!moved(r),"spectator held");
                    owner.setGameMode(GameType.ADVENTURE);finishCase(false);
                }
                case 6 -> {
                    owner.setShiftKeyDown(true);before=state(owner);
                    var r=request(owner,target.id());check(!loading(r)&&!moved(r),"crouching held");finishCase(false);
                }
                case 7 -> {
                    original=hub.getBlockState(feet);hub.setBlock(feet,Blocks.STONE.defaultBlockState(),3);
                    reject(request(owner,target.id()),"solid obstacle");
                }
                case 8 -> {
                    place(peer,target);peerBefore=state(peer);
                    reject(request(owner,target.id()),"peer standing at requested destination");
                }
                case 9 -> {
                    place(peer,other);peer.moveTo(other.x()+2,other.y(),other.z(),0,0);peerBefore=state(peer);
                    var r=request(owner,target.id());
                    if(moved(r))finishCase(true);
                    else {check(loading(r),"clear view accepted or loading, got "+r.feedback());started=ticks;waiting=true;}
                }
                case 10,11 -> {
                    // Optional physical cold-chunk scenario: never force-unload a
                    // live chunk. If all are continuously resident, report untested.
                    var v=cold();
                    if(v==null){
                        if(coldDeadline==0)coldDeadline=ticks+240;
                        if(ticks<coldDeadline)return;
                        System.out.println("QA_PRINT_PENDING_SCENARIO_NOT_EXECUTED all catalog chunks resident case="+caseIndex);
                        finishCase(false);coldDeadline=0;return;
                    }
                    var r=request(owner,v.id());check(loading(r)&&r.point().equals(v.id()),"real cold chunk queued ticket");
                    var stale=new TestNet.Request("__cancel");
                    check("expired".equals(wire(owner,stale).feedback()),"old cancel has its own terminal correlation");
                    check(loading(request(owner,"")),"old cancel cannot release newer queued job");
                    var duplicate=wire(owner,selections.get(owner));
                    check(loading(duplicate)&&duplicate.requestId().equals(r.requestId()),"duplicate pending UUID neither replaces nor adds ticket");
                    check(owner.transits==priorTransits,"no synchronous cold transfer");
                    if(caseIndex==10){
                        check(!loading(request(owner,"__cancel")),"cancel returns no loading");
                        checkingCancel=true;
                    }else{
                        server.getPlayerList().deop(owner.getGameProfile());
                        check(!owner.hasPermissions(2),"live OP permission revoked");
                        checkingRevocation=true;
                    }
                    started=ticks;
                }
                default -> throw new IllegalStateException("unknown case");
            }
        }catch(Exception e){failed(e);}
    }
    private QaPrintSmoke(){}
}
