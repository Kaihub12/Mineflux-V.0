package br.com.mineflux.mine;

import br.com.mineflux.core.Gear;
import br.com.mineflux.core.qa.AdminPolicy;
import br.com.mineflux.core.qa.AdminPolicy.Intent;
import br.com.mineflux.core.qa.AdminPolicy.Op;
import br.com.mineflux.net.AdminNet;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The admin panel uses the same typed command executor, OP-only and with one-use confirmation. */
public final class AdminService {
    private record Pending(ServerPlayer target,Intent intent,String token,long since){}
    private record Wire(long since,int count){}
    private static final Map<ServerPlayer,Pending> PENDING=new HashMap<>();
    private static final Map<ServerPlayer,Wire> WIRE=new WeakHashMap<>();
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return PENDING.keySet().stream().anyMatch(p->p.server==server);}
    private static boolean online(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&!p.hasDisconnected()&&!p.isRemoved()
                &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p;
    }
    private static boolean op(ServerPlayer actor){return online(actor)&&actor.hasPermissions(2);}
    private static ServerPlayer target(ServerPlayer actor,String name){
        if(!AdminPolicy.validName(name))return null;
        var p=name.isEmpty()?actor:actor.server.getPlayerList().getPlayerByName(name);
        return online(p)&&(name.isEmpty()||name.equals(p.getGameProfile().getName()))?p:null;
    }
    private static String name(ServerPlayer p){return p.getGameProfile().getName();}
    private static AdminNet.View empty(boolean allowed,String reason,String operation){
        return new AdminNet.View(allowed,reason,operation,"",0,0,0,0,0,"");
    }
    private static AdminNet.View view(String feedback,Op op,ServerPlayer p,String token){
        var profile=Profile.of(p);var progress=profile.progression();
        return new AdminNet.View(true,feedback,op.id,name(p),profile.coins(),progress.level(),progress.experience(),
                progress.skillPoints(),profile.tier(),token);
    }
    public static void request(ServerPlayer p,AdminNet.Request req){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!online(p))return;
        long now=p.server.overworld().getGameTime();
        Wire prior=WIRE.get(p);boolean window=prior!=null&&now>=prior.since&&now-prior.since<2;
        int count=window?Math.min(5,prior.count+1):1;
        if(count>4){
            if(req!=null&&"cancel".equals(req.operation())){
                var pending=PENDING.get(p);
                if(pending!=null&&pending.token.equals(req.token()))PENDING.remove(p);
            }
            return;
        }
        WIRE.put(p,new Wire(window?prior.since:now,count));
        if(!p.hasDisconnected())PacketDistributor.sendToPlayer(p,execute(p,req));
    }
    public static AdminNet.View execute(ServerPlayer actor,AdminNet.Request req){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(actor))return empty(false,"denied","").correlate(req==null?"":req.requestId());
        String id=req==null?"":req.requestId();
        if(!br.com.mineflux.core.qa.AdminRequestIdentity.canonical(id)){
            boolean allowed=op(actor);
            return empty(allowed,allowed?"invalid":"denied","").correlate("");
        }
        return executeCore(actor,req).correlate(id);
    }
    private static AdminNet.View executeCore(ServerPlayer actor,AdminNet.Request req){
        if(!op(actor)){
            if(actor!=null&&actor.server.isSameThread())PENDING.remove(actor);
            return empty(false,"denied","");
        }
        if(req==null||req.token()==null||req.token().length()>36)return empty(true,"invalid","");
        var existing=PENDING.get(actor);
        if("cancel".equals(req.operation())){
            if(existing!=null&&existing.token.equals(req.token()))PENDING.remove(actor);
            return empty(true,"expired","");
        }
        Op operation=Op.find(req.operation());
        if(operation==null||!operation.valid(req.value(),req.gear(),MiningConfig.MAX_TIER))
            return empty(true,"invalid","");
        if(!req.confirmed()&&!req.token().isEmpty())return empty(true,"invalid",operation.id);
        if(req.confirmed()&&(existing==null||!existing.token.equals(req.token())))
            return empty(true,"expired",operation.id);
        // Confirm against the original real connection/player instance, not merely a name or UUID.
        var p=target(actor,req.target());
        if(p==null){
            if(req.confirmed())PENDING.remove(actor);
            return empty(true,"unavailable",operation.id);
        }
        if(operation==Op.STATUS){
            if(req.confirmed())return empty(true,"invalid",operation.id);
            try{return view("status",operation,p,"");}
            catch(RuntimeException ex){return empty(true,"unavailable",operation.id);}
        }
        var intent=new Intent(operation,p.getUUID(),req.value(),req.gear());
        long now=actor.server.overworld().getGameTime();
        if(!req.confirmed()){
            PENDING.remove(actor);
            try{
                if(Profile.of(p).round().active())return view("active",operation,p,"");
                var token=UUID.randomUUID().toString();
                var preview=view("confirm",operation,p,token);
                PENDING.put(actor,new Pending(p,intent,token,now));return preview;
            }catch(RuntimeException ex){return empty(true,"unavailable",operation.id);}
        }
        // Consume before mutation, even if an OP retries a packet or a foreign hook fails.
        PENDING.remove(actor);
        if(existing==null||existing.target!=p||
                !AdminPolicy.tokenMatches(existing.token,req.token(),existing.intent,intent,existing.since,now))
            return empty(true,"expired",operation.id);
        if(!op(actor)||target(actor,req.target())!=p)return empty(false,"denied","");
        try{
            Gear g=operation==Op.GEAR?Gear.values()[req.gear()]:null;
            var result=MineCommands.applyTyped(actor.createCommandSourceStack(),p,operation,g,req.value());
            if(result==MineCommands.Result.DENIED)return empty(false,"denied","");
            return view(result.name().toLowerCase(Locale.ROOT),operation,p,"");
        }catch(RuntimeException ex){
            com.mojang.logging.LogUtils.getLogger().warn("MineFlux admin panel failed {}",operation.id,ex);
            // The command may already have persisted. Do not advise a blind retry.
            return empty(true,"unknown",operation.id);
        }
    }
    private static void clear(ServerPlayer p){
        PENDING.remove(p);PENDING.entrySet().removeIf(e->e.getValue().target==p);WIRE.remove(p);
    }
    private static void tick(MinecraftServer server){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return;
        long now=server.overworld().getGameTime();
        PENDING.entrySet().removeIf(e->e.getKey().server==server&&(!op(e.getKey())||!online(e.getValue().target)
                ||now<e.getValue().since||now-e.getValue().since>=AdminPolicy.CONFIRM_TICKS));
    }
    public static void register(IEventBus bus){
        bus.addListener((ServerTickEvent.Post e)->tick(e.getServer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{if(e.getEntity() instanceof ServerPlayer p)clear(p);});
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{if(e.getEntity() instanceof ServerPlayer p)clear(p);});
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p)clear(p);});
        bus.addListener((ServerStoppingEvent e)->PENDING.keySet().removeIf(p->p.server==e.getServer()));
    }
    private AdminService(){}
}
