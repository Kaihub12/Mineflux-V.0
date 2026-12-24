package br.com.mineflux.mine;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SnapUpgradeSeed {
    private static ServerStartedEvent event;
    public static void start(ServerStartedEvent e){
        try{SnapUpgradeWorlds.start(e.getServer());
            SnapUpgradeWorlds.check(SnapUpgradeWorlds.seed(),"historical seed phase");event=e;
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(event==null||e.getServer()!=event.getServer())return;
        try{if(!SnapUpgradeWorlds.awaitReady())return;
            var start=event;event=null;SnapWaveSmoke.run(start);
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    static void capture(MinecraftServer server,ServerPlayer owner,ServerPlayer peer,BlockPos center,Set<BlockPos> placed)throws Exception{
        SnapUpgradeWitness.captureOld(owner,peer,center,placed);SnapUpgradeWorlds.finish();
    }
}
