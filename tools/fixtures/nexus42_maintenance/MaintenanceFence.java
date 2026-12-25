package br.com.mineflux.hub;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** QA-only monotone test interlock; no durable authority, no serving state, no registration in shipped code. */
public final class MaintenanceFence {
    private static MinecraftServer owner;
    private static boolean frozen;
    private record Hit(boolean permit,String hook){}
    private static final Map<Hit,Integer> counts=new HashMap<>();
    private static long lastServiceTick=-1;
    private static ServerLevel watchLevel;
    private static net.minecraft.core.BlockPos serviceWatch;
    private static java.util.UUID npcWatch;
    static void watch(ServerLevel l,net.minecraft.core.BlockPos p,java.util.UUID npc){watchLevel=l;serviceWatch=p.immutable();npcWatch=npc;}
    public static boolean serviceTick(ServerLevel l,net.minecraft.core.BlockPos pos){
        boolean allowed=allow(l,"service.tick");
        if(l==watchLevel&&pos.equals(serviceWatch)){lastServiceTick=l.getGameTime();counts.merge(new Hit(allowed,"service.tick.target"),1,Integer::sum);}
        return allowed;
    }
    public static boolean npc(ServerLevel l,net.minecraft.world.entity.Entity e,String hook){
        boolean allowed=allow(l,hook);
        if(l==watchLevel&&e.getUUID().equals(npcWatch))counts.merge(new Hit(allowed,hook+".target"),1,Integer::sum);
        return allowed;
    }
    static void install(MinecraftServer s){
        if(owner!=null||!s.isSameThread()||!s.isDedicatedServer())throw new IllegalStateException("new fixture JVM on tick thread required");
        owner=s;
    }
    static void freeze(MinecraftServer s){
        if(owner!=s||!s.isSameThread()||frozen)throw new IllegalStateException("invalid fixture freeze");
        frozen=true;
    }
    public static boolean allow(ServerLevel l,String hook){
        // Before the test explicitly arms the interlock the server must boot normally.
        if(owner==null)return !"reopen".equals(System.getenv("MINEFLUX_NEXUS42_MAINT_PHASE"));
        if(l==null||l.getServer()!=owner||!owner.isSameThread())return false;
        boolean permit=!frozen;
        counts.merge(new Hit(permit,hook),1,Integer::sum);
        return permit;
    }
    static int count(String hook,boolean permit){return counts.getOrDefault(new Hit(permit,hook),0);}
    static long lastServiceTick(){return lastServiceTick;}
    private MaintenanceFence(){}
}
