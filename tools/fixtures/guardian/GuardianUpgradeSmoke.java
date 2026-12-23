package br.com.mineflux.sanctuary;

import br.com.mineflux.hub.HubManager;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Same fixture compiled separately against 0.51 and the new candidate. No production classpath changes. */
public final class GuardianUpgradeSmoke {
    private static final String DIGEST="65b090fd343e420056871e9d5b33be36796864f2a4bd918d7ad63135944ce078";
    private static final BlockPos SENTINEL=new BlockPos(7,85,7);
    private static MinecraftServer server;
    private static ServerLevel level;
    private static String phase;private static UUID nonce;private static int ticks;
    private static void check(boolean yes,String reason){if(!yes)throw new IllegalStateException("Guardian upgrade: "+reason);}
    private static void checkChest(){
        var be=server.overworld().getBlockEntity(SENTINEL);
        check(be instanceof ChestBlockEntity,"old overworld sentinel missing");
        var c=(ChestBlockEntity)be;
        check(c.getPersistentData().hasUUID("qa_guardian_nonce")&&c.getPersistentData().getUUID("qa_guardian_nonce").equals(nonce)
                &&c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"historical world was not preserved");
    }
    public static void start(ServerStartedEvent e){
        try{
            server=e.getServer();phase=System.getenv("MINEFLUX_GUARDIAN_UPGRADE_PHASE");
            Path cwd=Path.of(".").toRealPath();String path=System.getenv("MINEFLUX_GUARDIAN_UPGRADE_WORLD");
            check(server.isDedicatedServer()&&path!=null&&cwd.equals(Path.of(path).toRealPath())
                    &&cwd.getFileName().toString().equals("guardian-upgrade-world")
                    &&Files.readString(cwd.resolve("disposable.guard")).equals("MINEFLUX_GUARDIAN_051_TO_052")
                    &&("seed".equals(phase)||"upgrade".equals(phase))&&!Files.exists(cwd.resolve("passed-"+phase)),"fixture only in controlled world");
            var hub=HubManager.ensureBuilt(server);check(hub!=null&&HubManager.isCurrentHub(hub),"Nexus missing");
            level=server.getLevel(SanctuaryWorld.LEVEL);check(level!=null&&!SanctuaryWorld.isReady(level),"unexpected initial state");
            check(SanctuaryPlan.get().digest().equals(DIGEST),"not the 0.51 layout; cannot claim pre-existing district");
            if(phase.equals("seed")){
                nonce=UUID.randomUUID();
                server.overworld().setBlock(SENTINEL,Blocks.CHEST.defaultBlockState(),3);
                var c=(ChestBlockEntity)server.overworld().getBlockEntity(SENTINEL);
                c.getPersistentData().putUUID("qa_guardian_nonce",nonce);c.setItem(0,new ItemStack(Items.DIAMOND,7));c.setChanged();
                Files.writeString(cwd.resolve("world-nonce"),nonce.toString(),StandardOpenOption.CREATE_NEW);
            }else{
                check(Files.readString(cwd.resolve("passed-seed")).contains("GUARDIAN_UPGRADE_OK seed "),"missing genuine previous-server step");
                nonce=UUID.fromString(Files.readString(cwd.resolve("world-nonce")));checkChest();
            }
            check(SanctuaryWorld.ensureScheduled(server),"failed to schedule");
            if(phase.equals("upgrade"))check(SanctuaryWorld.status(level).equals("VERIFYING"),"did not use completed 0.51 journal");
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(server==null||server!=e.getServer())return;
        try{
            check(++ticks<=6000,"READY timeout");String state=SanctuaryWorld.status(level);
            check(!state.equals("HELD"),"prior district held: "+state);
            if(phase.equals("upgrade"))check(state.equals("VERIFYING")||state.equals("READY"),"silently regenerating the 0.51 world: "+state);
            if(!SanctuaryWorld.isReady(level))return;
            // 0.51's independent fixture reads every actual block + waxed signs, traverses
            // the floor graph and fires 26 raycasts. Do not compare an asset to itself.
            SanctuaryRuntimeSmoke.verifyActual(level,SanctuaryRuntimeSmoke.loadPlan());
            checkChest();check(server.saveEverything(false,true,true),"save failed");
            String ok="GUARDIAN_UPGRADE_OK "+phase+" nonce="+nonce+" owner="+DIGEST;
            Files.writeString(Path.of("passed-"+phase),ok+"\n",StandardOpenOption.CREATE_NEW);
            System.out.println(ok);var s=server;server=null;s.halt(false);
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    private GuardianUpgradeSmoke(){}
}

