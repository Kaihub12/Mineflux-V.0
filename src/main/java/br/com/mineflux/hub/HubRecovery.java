package br.com.mineflux.hub;

import br.com.mineflux.core.HubLayout;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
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
        return data.version()==HubLayout.VERSION && data.generation()>0 && data.generation()<Integer.MAX_VALUE;
    }
    static boolean mayBuild(ServerLevel level, HubData data) {
        if(held.containsKey(level)) return false;
        int v=data.version();
        if(v>=29 && v<=HubLayout.VERSION && data.generation()>0 && data.generation()<Integer.MAX_VALUE) return true;
        if(v==0 && data.generation()==0){
            try {
                Path dir=DimensionType.getStorageFolder(HubManager.HUB,level.getServer().getWorldPath(LevelResource.ROOT));
                if(virginStorage(dir) && !liveContent(level)) return true;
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
    static boolean virginStorage(Path dir) throws IOException {
        // NOFOLLOW and readAttributes distinguish missing from unreadable; never treat an I/O error as empty.
        if(!directoryOrAbsent(dir) || !directoryOrAbsent(dir.resolve("data")))return false;
        // A zero-valued/malformed state file is not evidence of a new map.
        if(exists(dir.resolve("data").resolve("mineflux_hub.dat")))return false;
        for(String sub:new String[]{"region","entities","poi"}){
            Path d=dir.resolve(sub);
            if(!directoryOrAbsent(d))return false;
            try(var files=Files.newDirectoryStream(d)){ if(files.iterator().hasNext())return false; }
            catch(NoSuchFileException missing){ /* genuinely absent */ }
            catch(DirectoryIteratorException e){throw e.getCause();}
        }
        return true;
    }
    private static boolean directoryOrAbsent(Path p)throws IOException{
        try{return Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).isDirectory();}
        catch(NoSuchFileException absent){return true;}
    }
    private static boolean exists(Path p)throws IOException{
        try{Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);return true;}
        catch(NoSuchFileException absent){return false;}
    }
    private HubRecovery(){}
}
