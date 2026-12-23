package br.com.mineflux.hub;

import br.com.mineflux.core.NexusLayoutPolicy;
import br.com.mineflux.core.HubStorageProtection;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/** Never guess a lost layout from its current blocks. Only blank, private void dimensions may be initialized. */
final class HubRecovery {
    private static final Map<ServerLevel, String> held = new WeakHashMap<>();
    static boolean current(ServerLevel level) {
        if(level.dimension()!=HubManager.HUB)return false;
        var data=HubData.get(level);
        return NexusLayoutPolicy.usable(data.version()) && data.generation()>0 && data.generation()<Integer.MAX_VALUE;
    }
    static boolean mayBuild(ServerLevel level, HubData data) {
        if(held.containsKey(level)) return false;
        int v=data.version();
        if(NexusLayoutPolicy.known(v) && data.generation()>0 && data.generation()<Integer.MAX_VALUE) return true;
        if(v==0 && data.generation()==0){
            try {
                Path dir=DimensionType.getStorageFolder(HubManager.HUB,level.getServer().getWorldPath(LevelResource.ROOT));
                if(HubStorageProtection.virginStorage(dir) && !liveContent(level)) return true;
            } catch(IOException|SecurityException ignored){ /* unknown is not new */ }
        }
        String reason=v==0?"missing/unknown layout metadata":"unsupported layout "+v;
        held.put(level,reason);
        com.mojang.logging.LogUtils.getLogger().warn("MineFlux: Nexus held read-only ({}). No automatic rebuild. Back up the world before offline recovery.",reason);
        return false;
    }
    private static boolean liveContent(ServerLevel level){
        for(var e:level.getAllEntities()) if(!(e instanceof net.minecraft.world.entity.player.Player)) return true;
        // Same signed 257×257 mask used by NexusSnapshots. Never load or generate chunks to inspect.
        for(int cx=-8;cx<=8;cx++)for(int cz=-8;cz<=8;cz++){
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null) continue;
            if(!chunk.getBlockEntitiesPos().isEmpty()) return true;
            for(var section:chunk.getSections()) if(!section.hasOnlyAir()) return true;
        }
        return false;
    }
    private HubRecovery(){}
}
