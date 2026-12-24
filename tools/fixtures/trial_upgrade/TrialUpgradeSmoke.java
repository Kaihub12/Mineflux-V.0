package br.com.mineflux.sanctuary;

import br.com.mineflux.guardian.GuardianSave;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Same historical oracle compiled on both source revisions. Real dedicated world, never a personal save. */
public final class TrialUpgradeSmoke {
    static final String DIGEST="65b090fd343e420056871e9d5b33be36796864f2a4bd918d7ad63135944ce078";
    static final BlockPos HUB_CHEST=new BlockPos(190,100,190), OVER_CHEST=new BlockPos(7,85,7);
    static final String NONCE="qa_trial_053_nonce";
    static MinecraftServer server;
    static ServerLevel sanctuary,hub;
    static BlockPos sign;
    static UUID nonce;
    static String phase;
    static int ticks,readyTicks;
    private static boolean checkedSanctuary;
    private static List<SanctuaryRuntimeSmoke.Expected> plan;
    static void check(boolean condition,String reason){if(!condition)throw new IllegalStateException("Trial upgrade QA: "+reason);}
    static void chest(ServerLevel world,BlockPos pos,boolean write){
        if(write){
            check(world.setBlock(pos,Blocks.CHEST.defaultBlockState(),3),"could not seed isolated chest "+pos);
            var c=(ChestBlockEntity)world.getBlockEntity(pos);c.getPersistentData().putUUID(NONCE,nonce);
            c.setItem(0,new ItemStack(Items.DIAMOND,7));c.setChanged();
        }
        check(world.getBlockEntity(pos) instanceof ChestBlockEntity,"world chest missing "+world.dimension()+" "+pos);
        var c=(ChestBlockEntity)world.getBlockEntity(pos);
        check(c.getPersistentData().hasUUID(NONCE)&&c.getPersistentData().getUUID(NONCE).equals(nonce)
                &&c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"nonce/item loss "+world.dimension()+" "+pos);
    }
    static void sign(boolean write){
        check(sanctuary.getBlockEntity(sign) instanceof SignBlockEntity,"historic sign missing");
        var s=(SignBlockEntity)sanctuary.getBlockEntity(sign);check(s.isWaxed(),"historical sign wax changed");
        if(write){s.getPersistentData().putUUID(NONCE,nonce);s.setChanged();}
        check(s.getPersistentData().hasUUID(NONCE)&&s.getPersistentData().getUUID(NONCE).equals(nonce),"existing sign opaque NBT overwritten");
    }
    // FakePlayer shares an unconnected dummy Connection. NeoForge's real dimension
    // transfer consults channel attributes; attach one real in-process Netty channel
    // to this synthetic fixture only. No socket, login, client or negotiated payloads.
    private static io.netty.channel.embedded.EmbeddedChannel fixtureChannel;
    private static void closeFixtureChannel(){
        if(fixtureChannel!=null&&fixtureChannel.isOpen()){
            boolean pending=fixtureChannel.finishAndReleaseAll();
            if(pending||fixtureChannel.isOpen())throw new IllegalStateException("fixture transport did not close empty");
        }
    }
    private static void attachFixtureChannel(FakePlayer p){
        var dummy=p.connection.getConnection();
        if(dummy.channel()==null){
            if(fixtureChannel!=null)throw new IllegalStateException("synthetic shared connection changed");
            fixtureChannel=new io.netty.channel.embedded.EmbeddedChannel(dummy);
        }
        if(dummy.channel()!=fixtureChannel || !fixtureChannel.isActive())
            throw new IllegalStateException("synthetic connection not attached to fixture channel");
    }
    static final class Probe extends FakePlayer {
        ServerLevel destination;BlockPos feet;int attempts;
        Probe(ServerLevel level){super(level,new GameProfile(UUID.fromString("a3115a11-51c0-49db-8f00-000000000053"),"TrialUpgradeQA"));attachFixtureChannel(this);}
        @Override public void displayClientMessage(Component message,boolean actionBar){}
        @Override public void teleportTo(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            // Execute real server-side transfer, then accommodate FakePlayer not acking network movement.
            super.teleportTo(l,x,y,z,yaw,pitch);
            check(serverLevel()==l,"server-side synthetic transfer did not reach selected dimension");
            moveTo(x,y,z,yaw,pitch);setOnGround(true);
            destination=l;feet=BlockPos.containing(x,y,z);attempts++;
        }
    }
    private static void seedPlayer()throws Exception{
        var p=new Probe(sanctuary);p.setGameMode(GameType.ADVENTURE);
        Profile.save(p,Profile.EMPTY.withCoins(12345).withVisited().withPreviousMode(GameType.SURVIVAL.getId()));
        var keep=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var infinity=new CompoundTag();infinity.putIntArray("manual",new int[]{120,120,120,120,120,120});
        infinity.putInt("prestige",3);infinity.putInt("path",2);infinity.putInt("mask",3);
        infinity.putString("activeRound","historic-completed-round");infinity.putInt("trial",0);infinity.putLong("deadline",1L);
        infinity.putUUID(NONCE,nonce);keep.put("mineflux_infinity_v1",infinity);
        var styles=new CompoundTag();styles.putInt("version",1);styles.putInt("recorded",63);styles.putInt("witnessed",63);
        var equipped=new CompoundTag();for(var gem:br.com.mineflux.core.SanctuaryTrial.Gem.values()){
            var style=Arrays.stream(br.com.mineflux.core.SanctuaryTrial.Style.values()).filter(a->a.gem==gem).findFirst().orElseThrow();
            equipped.putString(gem.name(),style.id());
        }
        styles.put("equipped",equipped);styles.putUUID(NONCE,nonce);keep.put("mineflux_sanctuary_v1",styles);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,keep);
        check(GuardianSave.award(p.getPersistentData(),1)&&GuardianSave.award(p.getPersistentData(),16),"seed authentic old seal codec");
        NbtIo.writeCompressed(p.getPersistentData().copy(),Path.of("qa-historical-player.nbt"));
        // The file is a synthetic-player persistence fixture, not real account playerdata.
    }
    static Probe oldPlayer(ServerLevel level)throws Exception{
        var p=new Probe(level);p.setGameMode(GameType.ADVENTURE);
        p.getPersistentData().merge(NbtIo.readCompressed(Path.of("qa-historical-player.nbt"),NbtAccounter.create(1024L*1024)));
        check(Profile.of(p).coins()==12345&&GuardianSave.seals(p.getPersistentData())==17,"historical profile codec changed");
        check(br.com.mineflux.mine.InfinityService.sanctuaryUnlocks(p)==63,"old collected Joias changed");
        return p;
    }
    static void checkHistory(Probe p)throws Exception{
        var old=NbtIo.readCompressed(Path.of("qa-historical-player.nbt"),NbtAccounter.create(1024L*1024)).getCompound(Player.PERSISTED_NBT_TAG);
        var current=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        for(var key:old.getAllKeys())check(Objects.equals(old.get(key),current.get(key)),"historical player field changed: "+key);
        check(Profile.of(p).coins()==12345&&GuardianSave.seals(p.getPersistentData())==17,"old rewards changed");
    }
    public static void start(ServerStartedEvent e){try{
        server=e.getServer();phase=System.getenv("MINEFLUX_TRIAL_UPGRADE_PHASE");
        Path cwd=Path.of(".").toRealPath();String dir=System.getenv("MINEFLUX_TRIAL_UPGRADE_WORLD");
        check(server.isDedicatedServer()&&dir!=null&&cwd.equals(Path.of(dir).toRealPath())&&cwd.getFileName().toString().equals("trial-upgrade-world")
                &&Files.readString(cwd.resolve("disposable.guard")).equals("MINEFLUX_TRIAL_052_053")
                &&Set.of("seed","upgrade","reopen").contains(phase)&&!Files.exists(cwd.resolve("passed-"+phase)),"isolated fixture guard");
        hub=HubManager.ensureBuilt(server);check(hub!=null&&HubManager.isCurrentHub(hub),"historic Nexus unavailable");
        sanctuary=server.getLevel(SanctuaryWorld.LEVEL);check(sanctuary!=null&&!SanctuaryWorld.isReady(sanctuary),"initial historical sanctuary state");
        check(SanctuaryPlan.get().digest().equals(DIGEST),"approved old geometry changed");
        plan=SanctuaryRuntimeSmoke.loadPlan();sign=plan.stream().filter(x->x.name().contains("wall_sign")).findFirst().orElseThrow().pos();
        boolean seed=phase.equals("seed");
        if(seed){nonce=UUID.randomUUID();Files.writeString(cwd.resolve("world-nonce"),nonce.toString(),StandardOpenOption.CREATE_NEW);}
        else{
            nonce=UUID.fromString(Files.readString(cwd.resolve("world-nonce")));
            check(Files.readString(cwd.resolve("passed-seed")).contains("TRIAL_UPGRADE_OK seed nonce="+nonce),"historical world not seeded");
            if(phase.equals("reopen"))check(Files.readString(cwd.resolve("passed-upgrade")).contains("TRIAL_UPGRADE_OK upgrade nonce="+nonce),"missing genuine first 0.53 run");
        }
        chest(server.overworld(),OVER_CHEST,seed);chest(hub,HUB_CHEST,seed);
        check(SanctuaryWorld.ensureScheduled(server),"cannot schedule historical Sanctuary");
        if(!seed)check(SanctuaryWorld.status(sanctuary).equals("VERIFYING"),"historic COMPLETE not reopened read-only");
    }catch(Exception x){try{closeFixtureChannel();}catch(RuntimeException cleanup){x.addSuppressed(cleanup);}throw new IllegalStateException(x);}}
    public static void tick(ServerTickEvent.Post e){if(server==null||server!=e.getServer())return;try{
        check(++ticks<=8500,"historical/Prova READY timeout");
        var state=SanctuaryWorld.status(sanctuary);
        check(!state.equals("HELD"),"previous legitimate district held");
        if(!phase.equals("seed"))check(state.equals("VERIFYING")||state.equals("READY"),"old Santuário rebuilding: "+state);
        if(!SanctuaryWorld.isReady(sanctuary))return;
        if(!checkedSanctuary){
            checkedSanctuary=true;SanctuaryRuntimeSmoke.verifyActual(sanctuary,plan);
            sign(phase.equals("seed"));chest(server.overworld(),OVER_CHEST,false);chest(hub,HUB_CHEST,false);
            if(phase.equals("seed")){seedPlayer();finish();return;}
            checkHistory(oldPlayer(sanctuary));
            // Candidate-only hook is not linked against historical 0.52.
            Class.forName("br.com.mineflux.sanctuary.TrialUpgradeHooks").getMethod("begin").invoke(null);
        }
        if(++readyTicks>7500)throw new IllegalStateException("new arena readiness timeout");
        var done=(Boolean)Class.forName("br.com.mineflux.sanctuary.TrialUpgradeHooks").getMethod("step").invoke(null);
        if(done){sign(false);chest(server.overworld(),OVER_CHEST,false);chest(hub,HUB_CHEST,false);finish();}
    }catch(Exception x){throw new IllegalStateException(x);}}
    private static void finish()throws Exception{
        check(server.saveEverything(false,true,true),"disk save failed");
        closeFixtureChannel();
        var line="TRIAL_UPGRADE_OK "+phase+" nonce="+nonce+" sanctuary="+DIGEST;
        Files.writeString(Path.of("passed-"+phase),line+"\n",StandardOpenOption.CREATE_NEW);System.out.println(line);
        var s=server;server=null;s.halt(false);
    }
}
