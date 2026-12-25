package br.com.mineflux.qa;

import br.com.mineflux.core.qa.QaViews;
import br.com.mineflux.core.qa.TestPolicy;
import br.com.mineflux.core.qa.AdminRequestIdentity;
import br.com.mineflux.guardian.GuardianService;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.TestNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import br.com.mineflux.trial.TrialService;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned photographer's waypoints. No profile writes, chamber generation or quest transactions. */
public final class TestService {
    // Bounded vanilla loading only in dimensions already validated by their existing journals.
    private static final TicketType<UUID> TICKET=TicketType.create("mineflux_test_view",Comparator.<UUID>naturalOrder(),100);
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private record Wire(long since,int count){}
    private static final Map<ServerPlayer,Wire> WIRE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Job> JOBS=new HashMap<>();
    private record Completed(String point,TestNet.View reply){}
    // Bounded recent terminal replies, local to the exact actor connection. Duplicates
    // cannot move twice. No save writes and no retained ServerPlayer strong references.
    private static final Map<ServerPlayer,LinkedHashMap<String,Completed>> TERMINALS=new WeakHashMap<>();
    private record Job(QaViews.View view,ServerLevel origin,Vec3 start,ServerLevel target,ChunkPos chunk,long since,UUID actor,String requestId){
        void release(){target.getChunkSource().removeRegionTicket(TICKET,chunk,1,actor);}
    }
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return JOBS.keySet().stream().anyMatch(p->p.server==server);}
    public static boolean allowed(ServerPlayer p){
        if(p==null||!br.com.mineflux.hub.LegacyMaintenanceFence.allows(p.server))return false;
        return p.server.isSameThread()&&TestPolicy.permitted(p.hasPermissions(2),p.server.isDedicatedServer(),p.server.isPublished(),
                p.server.isSingleplayerOwner(p.getGameProfile()),p.server.getPlayerList().getPlayerCount());
    }
    private static TestNet.View response(String code){return new TestNet.View(true,code,"");}
    private static TestNet.View loading(Job job){return new TestNet.View(true,"loading",job.view.id(),job.requestId);}
    private static TestNet.View terminal(ServerPlayer p,String point,String id,TestNet.View reply){
        var correlated=reply.correlate(id);
        var cache=TERMINALS.computeIfAbsent(p,k->new LinkedHashMap<>());
        cache.put(id,new Completed(point,correlated));
        while(cache.size()>32)cache.remove(cache.keySet().iterator().next());
        return correlated;
    }
    private static TestNet.View denied(){return new TestNet.View(false,"denied","");}
    private static boolean connected(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&!p.hasDisconnected()&&!p.isRemoved()
                &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p;
    }
    public static void open(ServerPlayer p){
        if(connected(p)&&allowed(p))send(p,response("open"));
    }
    public static void request(ServerPlayer p,TestNet.Request request){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!connected(p)||request==null)return;
        long now=p.server.overworld().getGameTime();
        Wire prev=WIRE.get(p);
        boolean window=prev!=null&&now>=prev.since&&now-prev.since<2;
        int count=window?Math.min(4,prev.count+1):1;
        // Query and one quick click must both get replies, even within two ticks.
        // A real pending job may always be cancelled once, not a generic rate-limit bypass.
        Job job=JOBS.get(p);
        if(count>3&&(!"__cancel".equals(request.id())||job==null||!AdminRequestIdentity.matches(job.requestId,request.requestId())))return;
        WIRE.put(p,new Wire(window?prev.since:now,count));send(p,execute(p,request));
    }
    private static boolean ready(ServerLevel l){
        if(l==null)return false;
        if(l.dimension().equals(HubManager.HUB))return HubManager.isCurrentHub(l);
        return l.dimension().equals(SanctuaryWorld.LEVEL)&&SanctuaryWorld.isReady(l);
    }
    private static ServerLevel resolve(ServerPlayer p,QaViews.View view){
        return switch(view.zone()){
            case HUB -> p.server.getLevel(HubManager.HUB);
            case SANCTUARY -> p.server.getLevel(SanctuaryWorld.LEVEL);
            default -> null; // Private mines and Trial require active legitimate sessions; never admit here.
        };
    }
    private static String blocked(ServerPlayer p,ServerLevel target){
        if(!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isVehicle()||p.isSleeping()||p.isSwimming()
                ||p.isFallFlying()||p.isShiftKeyDown())return "busy";
        // Profile reads are authoritative. Unknown/corrupt state never becomes an empty round.
        try{
            var r=Profile.of(p).round();
            if(r.active()||r.pending()||MineManager.qaHasChamber(p)||TrialService.engaged(p)||TrialService.inTrial(p)
                    ||GuardianService.engaged(p))return "busy";
        }catch(RuntimeException ex){return "busy";}
        if(!p.level().dimension().equals(HubManager.HUB)&&!p.level().dimension().equals(SanctuaryWorld.LEVEL))
            return "outside";
        if(GuardianService.qaArenaReserved(p.server.getLevel(SanctuaryWorld.LEVEL))
                &&(p.level().dimension().equals(SanctuaryWorld.LEVEL)||target.dimension().equals(SanctuaryWorld.LEVEL)))return "busy";
        // Both dimensions must already be usable. Do not call ensureBuilt/ensureScheduled.
        if(!ready(p.serverLevel())||!ready(target))return "unsafe";
        return null;
    }
    private static boolean allowedPose(QaViews.View v){
        if(!TestPolicy.validPose(v.x(),v.y(),v.z(),v.yaw(),v.pitch()))return false;
        var b=BlockPos.containing(v.x(),v.y(),v.z());
        if(v.zone()==QaViews.Zone.HUB)return TestPolicy.safeHubCell(b.getX(),b.getY(),b.getZ());
        if(v.zone()==QaViews.Zone.SANCTUARY){
            return SanctuaryPlan.inside(b)&&!(b.getY()==65&&b.getZ()>=52&&b.getZ()<=54&&Math.abs(b.getX())<=2);
        }
        return false;
    }
    public static TestNet.View execute(ServerPlayer p,TestNet.Request req){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return denied().correlate(req==null?"":req.requestId());
        String id=req==null?null:req.id(),rid=req==null?"":req.requestId();
        if(!AdminRequestIdentity.canonical(rid))return new TestNet.View(false,"invalid","","");
        if(!connected(p)||!allowed(p)){if(p!=null&&p.server.isSameThread())cancel(p);return denied().correlate(rid);}
        if(!TestPolicy.validId(id))return response("invalid").correlate(rid);
        Job previous=JOBS.get(p);
        var recent=TERMINALS.get(p);Completed cached=recent==null?null:recent.get(rid);
        if("__cancel".equals(id)){
            if(previous!=null&&AdminRequestIdentity.matches(previous.requestId,rid)){
                cancel(p);
                return terminal(p,previous.view.id(),rid,new TestNet.View(true,"expired",previous.view.id()));
            }
            // Stale cancel cannot cancel another (newer) job, even within the same actor.
            return cached==null?response("expired").correlate(rid):cached.reply();
        }
        // Query is its own correlation; a loading snapshot cannot settle a travel request.
        if(id.isEmpty())return (previous==null?response("ready"):loading(previous)).correlate(rid);
        if(cached!=null)return cached.point().equals(id)?cached.reply():response("invalid").correlate(rid);
        if(previous!=null){
            // A conflicting duplicate ID never changes the immutable original target,
            // nor returns a false terminal while that original job is still live.
            if(AdminRequestIdentity.matches(previous.requestId,rid))return loading(previous);
            return terminal(p,id,rid,new TestNet.View(true,"busy",id));
        }
        var result=executePoint(p,id,rid);
        return "loading".equals(result.feedback())?result.correlate(rid):terminal(p,id,rid,result);
    }
    private static TestNet.View executePoint(ServerPlayer p,String id,String rid){
        var opt=QaViews.find(id);if(opt.isEmpty())return response("invalid");
        var view=opt.get();
        if(view.manual())return new TestNet.View(true,"manual",id);
        var target=resolve(p,view);
        if(target==null||!allowedPose(view))return new TestNet.View(true,"unsafe",id);
        String reason=blocked(p,target);if(reason!=null)return new TestNet.View(true,reason,id);
        long now=p.server.overworld().getGameTime();
        Long last=LAST.get(p);if(last!=null&&!TestPolicy.retry(now,last))return new TestNet.View(true,"wait",id);
        LAST.put(p,now);
        if(!insideBorder(target,box(p,view)))return new TestNet.View(true,"unsafe",id);
        if(loaded(target,view,p))return move(p,target,view);
        if(JOBS.keySet().stream().filter(q->q.server==p.server).count()>=TestPolicy.MAX_PENDING)return new TestNet.View(true,"wait",id);
        var chunk=new ChunkPos(BlockPos.containing(view.x(),view.y(),view.z()));
        var job=new Job(view,p.serverLevel(),p.position(),target,chunk,now,p.getUUID(),rid);
        target.getChunkSource().addRegionTicket(TICKET,chunk,1,p.getUUID());JOBS.put(p,job);
        return loading(job);
    }
    private static AABB box(ServerPlayer p,QaViews.View v){
        double r=Math.max(.30,p.getBbWidth()/2.0);
        double h=Math.max(1.8,p.getBbHeight());
        return new AABB(v.x()-r,v.y(),v.z()-r,v.x()+r,v.y()+h,v.z()+r);
    }
    private static int first(double v){return (int)Math.floor(v);}
    private static int last(double v){return first(Math.nextDown(v));}
    private static boolean insideBorder(ServerLevel l,AABB b){
        var border=l.getWorldBorder();
        return b.minX>=border.getMinX()&&b.maxX<=border.getMaxX()&&b.minZ>=border.getMinZ()&&b.maxZ<=border.getMaxZ()
                &&b.minY-1>=l.getMinBuildHeight()&&b.maxY<l.getMaxBuildHeight();
    }
    private static boolean loaded(ServerLevel l,QaViews.View v,ServerPlayer p){
        var bounds=box(p,v);
        for(int cx=first(bounds.minX-1)>>4;cx<=last(bounds.maxX+1)>>4;cx++)
            for(int cz=first(bounds.minZ-1)>>4;cz<=last(bounds.maxZ+1)>>4;cz++){
                if(l.getChunkSource().getChunkNow(cx,cz)==null||!l.areEntitiesLoaded(ChunkPos.asLong(cx,cz)))return false;
            }
        return true;
    }
    private static boolean hazardous(BlockState s){
        return !s.getFluidState().isEmpty()||s.is(Blocks.CACTUS)||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.FIRE)
                ||s.is(Blocks.SOUL_FIRE)||s.is(Blocks.POWDER_SNOW)||s.is(Blocks.CAMPFIRE)||s.is(Blocks.SOUL_CAMPFIRE)
                ||s.is(Blocks.POINTED_DRIPSTONE)||s.is(Blocks.WITHER_ROSE)||s.is(Blocks.SWEET_BERRY_BUSH)
                ||s.is(Blocks.NETHER_PORTAL)||s.is(Blocks.END_PORTAL)||s.is(Blocks.END_GATEWAY);
    }
    private static boolean clear(ServerPlayer p,ServerLevel l,QaViews.View v){
        AABB b=box(p,v);
        if(!insideBorder(l,b)||!loaded(l,v,p))return false;
        for(int x=first(b.minX);x<=last(b.maxX);x++)for(int z=first(b.minZ);z<=last(b.maxZ);z++){
            var floor=new BlockPos(x,first(b.minY)-1,z);var s=l.getBlockState(floor);
            if(hazardous(s)||!s.isFaceSturdy(l,floor,Direction.UP))return false;
            for(int y=first(b.minY);y<=last(b.maxY);y++){
                if(!l.getBlockState(new BlockPos(x,y,z)).isAir())return false;
            }
        }
        Entity except=p.level()==l?p:null;
        return l.noCollision(except,b)&&l.getEntities(except,b,e->!e.isRemoved()).isEmpty();
    }
    private static TestNet.View move(ServerPlayer p,ServerLevel l,QaViews.View v){
        try{return moveChecked(p,l,v);}
        catch(RuntimeException ex){
            // A foreign mod/hook may reject the move. Never retry or report success.
            com.mojang.logging.LogUtils.getLogger().warn("MineFlux QA transport rejected for point {}",v.id(),ex);
            return new TestNet.View(true,"unsafe",v.id());
        }
    }
    private static TestNet.View moveChecked(ServerPlayer p,ServerLevel l,QaViews.View v){
        if(!connected(p)||!allowed(p))return denied();
        String reason=blocked(p,l);
        if(reason!=null)return new TestNet.View(true,reason,v.id());
        if(!allowedPose(v)||!clear(p,l,v))return new TestNet.View(true,"unsafe",v.id());
        p.teleportTo(l,v.x(),v.y(),v.z(),v.yaw(),v.pitch());
        if(p.serverLevel()!=l||p.position().distanceToSqr(v.x(),v.y(),v.z())>1.0e-4)return new TestNet.View(true,"unsafe",v.id());
        p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
        if(Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot()-v.yaw()))>.1F||Math.abs(p.getXRot()-v.pitch())>.1F)
            return new TestNet.View(true,"unsafe",v.id()); // A mod rejected or changed the intended angle; never claim success.
        return new TestNet.View(true,"moved",v.id());
    }
    private static void send(ServerPlayer p,TestNet.View v){if(!p.hasDisconnected())PacketDistributor.sendToPlayer(p,v);}
    public static void cancel(ServerPlayer p){var j=JOBS.remove(p);if(j!=null)j.release();}
    private static void tick(MinecraftServer server){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return;
        long now=server.overworld().getGameTime();
        for(var p:new ArrayList<>(JOBS.keySet())){
            if(p.server!=server)continue;
            var j=JOBS.get(p);if(j==null)continue;
            if(!connected(p)){cancel(p);continue;}
            String reason=!allowed(p)?"denied":blocked(p,j.target);
            if(reason==null&&(p.serverLevel()!=j.origin||p.position().distanceToSqr(j.start)>4))reason="expired";
            if(reason==null&&TestPolicy.due(now,j.since))reason="expired";
            if(reason!=null){cancel(p);send(p,terminal(p,j.view.id(),j.requestId,reason.equals("denied")?denied():new TestNet.View(true,reason,j.view.id())));continue;}
            if(!loaded(j.target,j.view,p))continue;
            JOBS.remove(p); // dimension-change callback must not cancel/release this job twice.
            TestNet.View result;
            try{result=move(p,j.target,j.view);}finally{j.release();}
            send(p,terminal(p,j.view.id(),j.requestId,result));
        }
    }
    public static void register(IEventBus bus){
        bus.addListener((ServerTickEvent.Post e)->tick(e.getServer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{if(e.getEntity() instanceof ServerPlayer p){cancel(p);LAST.remove(p);WIRE.remove(p);TERMINALS.remove(p);}});
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{if(e.getEntity() instanceof ServerPlayer p){cancel(p);}});
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p){
            var j=JOBS.get(p);if(j!=null){cancel(p);send(p,terminal(p,j.view.id(),j.requestId,allowed(p)?new TestNet.View(true,"expired",j.view.id()):denied()));}
        }});
        bus.addListener((ServerStoppingEvent e)->{for(var p:new ArrayList<>(JOBS.keySet()))if(p.server==e.getServer())cancel(p);});
    }
    private TestService(){}
}
