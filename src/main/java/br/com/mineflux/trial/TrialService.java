package br.com.mineflux.trial;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.SanctuaryTrial;
import br.com.mineflux.core.trial.ConfluenceTrial;
import br.com.mineflux.core.trial.ConfluenceTrial.*;
import br.com.mineflux.guardian.GuardianService;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.mine.MineManager;
import br.com.mineflux.net.TrialNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.trial.world.TrialPlan;
import br.com.mineflux.trial.world.TrialWorld;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Server-only lease and physical puzzle inputs; no block, inventory or legacy Infinity writes. */
public final class TrialService {
    private static final int ENTRY_WAIT=100, RETURN_WAIT=40, FINAL_HOLD=40;
    private static final double REACH=4.5;
    private static final AtomicLong REVISIONS=new AtomicLong();
    private static final TicketType<UUID> TICKET=TicketType.create("mineflux_trial_transport",Comparator.<UUID>naturalOrder(),100);
    private enum Lifecycle {RESERVED,ENTERING,ACTIVE,RESOLVED,RETURNING}
    private static final Map<MinecraftServer,Lease> LEASES=new WeakHashMap<>();
    private static final Map<ServerPlayer,ReturnJob> RETURNS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> EXITS=new WeakHashMap<>();
    private static final class Lease {
        final ServerPlayer owner; final UUID ownerId; final String token=UUID.randomUUID().toString();
        final Style style; final long requested; final ConfluenceTrial trial;
        Lifecycle state=Lifecycle.RESERVED;
        long finalAt=-1; long lastInput=Long.MIN_VALUE; long nextSync;
        boolean victory=false; Transit ticket;
        Lease(ServerPlayer p,Style style,long now){owner=p;ownerId=p.getUUID();this.style=style;requested=now;trial=new ConfluenceTrial(style);}
    }
    private record Destination(ServerLevel level,BlockPos feet,float yaw,boolean ground){}
    private record Transit(ServerLevel level,ChunkPos chunk,UUID owner){
        static Transit request(ServerLevel l,BlockPos pos,UUID id){
            var c=new ChunkPos(pos);
            l.getChunkSource().addRegionTicket(TICKET,c,0,id);
            return new Transit(l,c,id);
        }
        void release(){level.getChunkSource().removeRegionTicket(TICKET,chunk,0,owner);}
    }
    private static final class ReturnJob {
        final String token; final List<Destination> choices;
        int index; long since; long retryAt; Transit ticket;
        ReturnJob(ServerPlayer p,String token,long now){this.token=token;choices=destinations(p);since=now;}
        void release(){if(ticket!=null){ticket.release();ticket=null;}}
    }

    public static boolean inTrial(Player p){return TrialWorld.DIMENSION.equals(p.level().dimension());}
    public static boolean protectedActivity(ResourceKey<Level> dimension){
        return SanctuaryWorld.LEVEL.equals(dimension)||TrialWorld.DIMENSION.equals(dimension);
    }
    public static boolean protectedActivity(Player p){return protectedActivity(p.level().dimension());}
    public static boolean engaged(ServerPlayer p){
        var s=LEASES.get(p.server);return s!=null&&s.owner==p;
    }
    public static Snapshot snapshot(ServerPlayer p){
        var s=LEASES.get(p.server);return s!=null&&s.owner==p&&s.state!=Lifecycle.RESERVED&&s.state!=Lifecycle.ENTERING?s.trial.snapshot():null;
    }
    public static Style fromSanctuary(String id){
        if("none".equals(id))return Style.NONE;
        var old=SanctuaryTrial.Style.parse(id);if(old==null)return null;
        return switch(old){
            case IMPACT -> Style.IMPACTO; case FRACTURE -> Style.FRATURA;
            case LEAP -> Style.SALTO; case ROUTE -> Style.TRAVESSIA;
            case VEIL -> Style.VEU; case STRUCTURE -> Style.ESTRUTURA;
            case RESCUE -> Style.RESGATE; case CHOIR -> Style.CONDUCAO;
            case SUSTAIN -> Style.SUSTENTACAO; case REWIND -> Style.RECOMPOSICAO;
            case FOCUS -> Style.FOCO; case SENSE -> Style.PERCEPCAO;
        };
    }
    private static boolean styleAllowed(ServerPlayer p,Style style){
        if(style==null)return false;
        if(style==Style.NONE)return true;
        for(var gem:SanctuaryTrial.Gem.values()){
            var equipped=SanctuaryService.specialization(p,gem.bit());
            if(equipped!=null&&style==fromSanctuary(equipped.id()))return true;
        }
        return false;
    }
    private static boolean legitimate(ServerPlayer p,Style style){
        if(!p.isAlive()||p.isRemoved()||p.hasDisconnected()||p.serverLevel().getEntity(p.getUUID())!=p
                ||p.isCreative()||p.isSpectator()||p.isPassenger()
                ||!InfinityTrialSave.supported(p.getPersistentData())
                ||InfinityService.sanctuaryUnlocks(p)!=63||GuardianService.engaged(p)
                ||!styleAllowed(p,style))return false;
        var r=Profile.of(p).round();
        return !r.active()&&!r.pending();
    }
    private static boolean atStation(ServerPlayer p){
        if(!SanctuaryWorld.inSanctuary(p)||!SanctuaryWorld.isReady(p.serverLevel()))return false;
        var pos=SanctuaryPlan.ARENA_STATION;var stand=SanctuaryPlan.stationStand(pos);
        if(stand==null||!loaded(p.serverLevel(),pos)||p.serverLevel().getBlockState(pos).isAir()
                ||p.blockPosition().distSqr(stand)>4||p.getEyePosition().distanceToSqr(pos.getCenter())>20.25)return false;
        return hit(p,pos,SanctuaryPlan.stationFace(pos));
    }
    private static boolean hit(ServerPlayer p,BlockPos pos,Direction face){
        return p.pick(Math.min(REACH,p.blockInteractionRange()),1,false) instanceof BlockHitResult h
                &&h.getType()==HitResult.Type.BLOCK&&h.getBlockPos().equals(pos)&&h.getDirection()==face;
    }
    private static void tell(ServerPlayer p,String message){
        if(!p.hasDisconnected())p.displayClientMessage(Component.translatable("trial.mineflux.feedback."+message),false);
    }

    /** UI preparation watcher only. This does not reserve, schedule, enter or grant. */
    public static boolean canPrepare(ServerPlayer p,Style style){
        return p.server.isSameThread()&&atStation(p)&&!LEASES.containsKey(p.server)&&legitimate(p,style);
    }

    /** Authenticated Sanctuary arena panel calls this only after token+revision validation. */
    public static boolean request(ServerPlayer p,Style style){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return false;
        if(!p.server.isSameThread()||!atStation(p))return false;
        if(LEASES.containsKey(p.server)){tell(p,"busy");return false;}
        if(InfinityService.sanctuaryUnlocks(p)!=63){tell(p,"need_gems");return false;}
        if(!InfinityTrialSave.supported(p.getPersistentData())){tell(p,"unsupported");return false;}
        if(!styleAllowed(p,style)){tell(p,"need_style");return false;}
        if(!legitimate(p,style))return false;
        if(!TrialWorld.ensureScheduled(p.server)){
            tell(p,"HELD".equals(TrialWorld.status(p.server))?"held":"preparing");return false;
        }
        if(!TrialWorld.isReady(p.server)){tell(p,"preparing");return false;}
        var target=p.server.getLevel(TrialWorld.DIMENSION);
        if(target==null||!target.players().isEmpty()){tell(p,"busy");return false;}
        var s=new Lease(p,style,p.server.overworld().getGameTime());
        s.ticket=Transit.request(target,TrialPlan.ENTRY,p.getUUID());
        LEASES.put(p.server,s); tell(p,"armed");return true;
    }

    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return LEASES.containsKey(server)||RETURNS.keySet().stream().anyMatch(p->p.server==server);}
    public static void register(IEventBus bus){
        bus.addListener((ServerTickEvent.Post e)->tick(e.getServer()));
        bus.addListener((PlayerInteractEvent.RightClickBlock e)->{
            if(!(e.getEntity() instanceof ServerPlayer p)||!inTrial(p))return;
            // Consume all normal block/item use in this private exercise dimension.
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
            if(e.getHand()==InteractionHand.MAIN_HAND)interact(p,e.getPos(),e.getFace());
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)changed(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&inTrial(p)&&!engaged(p))beginReturn(p,null);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)forget(p,false);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p){
                forget(p,true);if(inTrial(p))beginReturn(p,null);
            }
        });
        bus.addListener((ServerStoppingEvent e)->{
            var s=LEASES.remove(e.getServer());if(s!=null&&s.ticket!=null)s.ticket.release();
            for(var p:new ArrayList<>(RETURNS.keySet()))if(p.server==e.getServer())clearReturn(p);
        });
    }

    private static void changed(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        var s=LEASES.get(p.server);
        // teleportTo emits a dimension event synchronously. It grants no ACTIVE state itself.
        if(s!=null&&s.owner==p&&s.state==Lifecycle.ENTERING&&inTrial(p))return;
        if(!inTrial(p)){forget(p,true);return;}
        if(s==null||s.owner!=p)beginReturn(p,null);
    }
    private static void forget(ServerPlayer p,boolean clear){
        var s=LEASES.get(p.server);
        if(s!=null&&s.ownerId.equals(p.getUUID())&&(s.owner==p||!s.owner.isAlive()||s.owner.isRemoved()||s.owner.hasDisconnected()))end(s,clear);
        clearReturn(p);EXITS.remove(p);
    }
    private static void end(Lease s,boolean clear){
        if(!LEASES.remove(s.owner.server,s))return;
        if(s.ticket!=null){s.ticket.release();s.ticket=null;}
        if(clear&&!s.owner.hasDisconnected())PacketDistributor.sendToPlayer(s.owner,TrialNet.View.closed(s.token,REVISIONS.incrementAndGet(),
                InfinityTrialSave.routes(s.owner.getPersistentData())));
    }
    public static void cancel(ServerPlayer p){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!p.server.isSameThread())return;
        int last=EXITS.getOrDefault(p,-1000);
        if(p.tickCount>=last&&p.tickCount-last<4)return;
        EXITS.put(p,p.tickCount);
        var s=LEASES.get(p.server);
        if(s!=null&&s.owner==p&&s.state==Lifecycle.RESERVED){end(s,false);tell(p,"cancelled");return;}
        if(!inTrial(p)||!p.isAlive()||p.hasDisconnected())return;
        if(s!=null&&s.owner==p){
            if(s.state==Lifecycle.ENTERING||s.state==Lifecycle.RETURNING)return;
            if(s.state!=Lifecycle.RESOLVED)s.trial.cancel();
            s.state=Lifecycle.RETURNING;send(s);
        }
        beginReturn(p,s!=null&&s.owner==p?s.token:null);
    }
    private static void beginReturn(ServerPlayer p,String token){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!inTrial(p)||RETURNS.containsKey(p)||!p.isAlive()||p.hasDisconnected())return;
        long now=p.server.overworld().getGameTime();
        RETURNS.put(p,new ReturnJob(p,token==null?UUID.randomUUID().toString():token,now));
        tell(p,"returning");
    }

    private static Action action(BlockPos where){
        if(where.getY()!=64)return null;
        for(Action a:Action.values()){
            var q=ConfluenceTrial.target(a);
            if(q!=null&&where.getX()==q.x()&&where.getZ()==q.z()&&a!=Action.STYLE)return a;
        }
        return null;
    }
    /** Only caller is physical block event; repeated ray, hand and coordinate validation. */
    public static void interact(ServerPlayer p,BlockPos target,Direction face){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!p.server.isSameThread())return;
        var s=LEASES.get(p.server);
        if(s==null||s.owner!=p||s.state!=Lifecycle.ACTIVE||!inTrial(p)||!legitimate(p,s.style)
                ||!TrialWorld.isReady(p.server)||face!=Direction.UP||!loaded(p.serverLevel(),target)
                ||!TrialPlan.isAction(target,face)||!matchesPlan(p.serverLevel(),target)||!hit(p,target,face)
                ||!onFloor(p))return;
        Action a=action(target);if(a==null||a==Action.EXIT)return;
        long now=p.server.overworld().getGameTime();
        if(s.lastInput!=Long.MIN_VALUE&&now-s.lastInput<4)return;
        s.lastInput=now;
        var result=p.isShiftKeyDown()?s.trial.actStyle(a,p.getBlockX(),p.getBlockZ()):s.trial.act(a,p.getBlockX(),p.getBlockZ());
        resolve(s,result,now);
        if(LEASES.get(p.server)==s)send(s);
    }
    private static void resolve(Lease s,Result result,long now){
        if(s.state!=Lifecycle.ACTIVE)return;
        var p=s.owner;
        if(result==Result.RESET){
            var c=s.trial.snapshot().checkpoint();var feet=c==null?TrialPlan.ENTRY:new BlockPos(c.x(),65,c.z());
            if(!TrialWorld.safeLanding(p.serverLevel(),p,feet)){s.trial.cancel();s.state=Lifecycle.RETURNING;beginReturn(p,s.token);return;}
            teleport(p,p.serverLevel(),feet,p.getYRot());
            send(s);return;
        }
        if(result==Result.COMPLETE){
            var route=s.trial.snapshot().route();
            int bit=route==Route.A?1:route==Route.B?2:0;
            // Atomically grant only the route medal; never change the legacy prize or player resources.
            boolean legal=bit!=0&&legitimate(p,s.style)&&inTrial(p)&&TrialWorld.isReady(p.server);
            boolean granted=legal&&InfinityTrialSave.award(p.getPersistentData(),bit);
            s.victory=legal;s.state=Lifecycle.RESOLVED;s.finalAt=now;
            tell(p,!legal?"failed":granted?"complete":"already");send(s);
        }else if(result==Result.FAIL){
            s.state=Lifecycle.RESOLVED;s.finalAt=now;tell(p,"failed");send(s);
        }
    }
    private static void tick(MinecraftServer server){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(server))return;
        long now=server.overworld().getGameTime();
        var s=LEASES.get(server);var level=server.getLevel(TrialWorld.DIMENSION);
        if(s!=null){
            var p=s.owner;
            if(!p.isAlive()||p.isRemoved()||p.hasDisconnected()){end(s,false);clearReturn(p);}
            else if(s.state==Lifecycle.RESERVED){
                if(level==null||!atStation(p)||!legitimate(p,s.style)||!TrialWorld.isReady(server)
                        ||!level.players().isEmpty()||now-s.requested>ENTRY_WAIT){end(s,false);tell(p,"cancelled");}
                else if(TrialWorld.safeLanding(level,p,TrialPlan.ENTRY)){
                    s.state=Lifecycle.ENTERING;
                    teleport(p,level,TrialPlan.ENTRY,0);
                    if(s.ticket!=null){s.ticket.release();s.ticket=null;}
                    if(LEASES.get(server)==s&&p.serverLevel()==level&&legitimate(p,s.style)&&safe(level,p,p.blockPosition())){
                        s.state=Lifecycle.ACTIVE;s.nextSync=now;tell(p,"entered");send(s);
                    }else {end(s,true);if(inTrial(p))beginReturn(p,s.token);}
                }
            }else if(!inTrial(p)){
                // Unexpected external teleport must never pull an owner back.
                end(s,true);clearReturn(p);
            }else if(s.state==Lifecycle.ACTIVE){
                if(!legitimate(p,s.style)||!TrialWorld.isReady(server)||p.getBlockX()<0||p.getBlockX()>31
                        ||p.getBlockZ()<0||p.getBlockZ()>63||p.getY()<64.5||p.getY()>69){
                    s.trial.cancel();s.state=Lifecycle.RETURNING;beginReturn(p,s.token);send(s);
                }else{
                    // Only grounded/near-ground walking counts toward objectives. Jumping cannot occupy a plate or shelter.
                    boolean grounded=onFloor(p);
                    resolve(s,s.trial.tick(p.getBlockX(),p.getBlockZ(),grounded),now);
                    if(LEASES.get(server)==s&&now>=s.nextSync){s.nextSync=now+4;send(s);}
                }
            }else if(s.state==Lifecycle.RESOLVED&&now-s.finalAt>=FINAL_HOLD){
                s.state=Lifecycle.RETURNING;beginReturn(p,s.token);send(s);
            }
        }
        // After a crash, command entry or stale persisted dimension, no lease means no objective/award.
        if(level!=null)for(var p:new ArrayList<>(level.players())){
            var owner=LEASES.get(server);
            if(p.isAlive()&&(owner==null||owner.owner!=p))beginReturn(p,null);
            if(RETURNS.containsKey(p))tickReturn(p,now);
        }
    }
    /** Read-only owner view, same exact builder as the wire send (revision is transport-only). */
    public static TrialNet.View view(ServerPlayer owner){
        if(!owner.server.isSameThread())return null;
        var s=LEASES.get(owner.server);
        if(s==null||s.owner!=owner||s.state==Lifecycle.RESERVED||s.state==Lifecycle.ENTERING)return null;
        var v=s.trial.snapshot();var board=v.preview();
        var echo=v.echo();var cp=v.checkpoint();
        return new TrialNet.View(s.token,REVISIONS.incrementAndGet(),true,s.state==Lifecycle.RETURNING,
                v.phase().name(),v.route().name(),v.shelter().name(),v.style().name(),v.styleUsed(),v.plates(),
                v.style()==Style.FOCO&&v.styleUsed()?board.poweredMask():0,
                board.destinations(),board.dissipator(),board.availableShelter().name(),board.valid(),
                v.style()==Style.PERCEPCAO&&v.styleUsed()&&board.leftPowered(),
                v.style()==Style.PERCEPCAO&&v.styleUsed()&&board.rightPowered(),
                echo==null?-1:echo.x(),echo==null?-1:echo.z(),cp==null?-1:cp.x(),cp==null?-1:cp.z(),
                v.progress(),v.phaseTicks(),v.ticks(),v.pressureTicks(),v.resets(),v.notice().name(),InfinityTrialSave.routes(s.owner.getPersistentData()));
    }
    private static void send(Lease s){
        if(s.owner.hasDisconnected())return;
        var v=view(s.owner);if(v!=null)PacketDistributor.sendToPlayer(s.owner,v);
    }

    private static List<Destination> destinations(ServerPlayer p){
        var list=new ArrayList<Destination>();var server=p.server;
        var sanctuary=server.getLevel(SanctuaryWorld.LEVEL);
        if(sanctuary!=null&&SanctuaryWorld.isReady(sanctuary))list.add(new Destination(sanctuary,SanctuaryPlan.ARRIVAL,180,false));
        var hub=server.getLevel(HubManager.HUB);
        if(hub!=null&&HubManager.isCurrentHub(hub)){
            for(var point:List.of(HubLayout.Sector.EVOLUTION.pos,HubLayout.SPAWN))
                list.add(new Destination(hub,new BlockPos(point.x(),point.y(),point.z()),point.yaw(),false));
        }
        var profile=Profile.of(p);var id=ResourceLocation.tryParse(profile.returnDimension());
        if(id!=null&&Double.isFinite(profile.returnX())&&Double.isFinite(profile.returnY())&&Double.isFinite(profile.returnZ())
                &&(profile.returnX()!=0||profile.returnY()!=0||profile.returnZ()!=0)){
            var l=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(l!=null&&!protectedActivity(l.dimension())&&!l.dimension().equals(HubManager.HUB)&&!l.dimension().equals(MineManager.MINES)){
                var external=BlockPos.containing(profile.returnX(),profile.returnY(),profile.returnZ());
                if(loaded(l,external))list.add(new Destination(l,external,p.getYRot(),false));
            }
        }
        var over=server.overworld();var pos=over.getSharedSpawnPos();
        list.add(new Destination(over,pos,p.getYRot(),false));
        // Bounded already-loaded heightmap alternatives and temporary chunk tickets; never manufacture terrain.
        for(int dx:new int[]{0,-8,8,-16,16})for(int dz:new int[]{0,-8,8,-16,16})
            list.add(new Destination(over,pos.offset(dx,0,dz),p.getYRot(),true));
        return List.copyOf(list);
    }
    private static boolean onFloor(ServerPlayer p){
        var pos=p.blockPosition();
        return Math.abs(p.getY()-65.0)<.05&&matchesPlan(p.serverLevel(),pos.below())
                &&p.serverLevel().getBlockState(pos.below()).isFaceSturdy(p.serverLevel(),pos.below(),Direction.UP);
    }
    private static boolean matchesPlan(ServerLevel l,BlockPos pos){
        var expected=TrialPlan.get().blocks().get(pos);
        return expected!=null&&loaded(l,pos)&&l.getBlockState(pos).equals(expected.state());
    }
    private static boolean loaded(ServerLevel level,BlockPos pos){return level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;}
    private static boolean unsafe(net.minecraft.world.level.block.state.BlockState state){
        return !state.getFluidState().isEmpty()||state.is(Blocks.CACTUS)||state.is(Blocks.MAGMA_BLOCK)
                ||state.is(Blocks.FIRE)||state.is(Blocks.SOUL_FIRE)||state.is(Blocks.POWDER_SNOW)
                ||state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE)||state.is(Blocks.POINTED_DRIPSTONE)
                ||state.is(Blocks.WITHER_ROSE)||state.is(Blocks.SWEET_BERRY_BUSH);
    }
    private static boolean safe(ServerLevel level,ServerPlayer p,BlockPos feet){
        if(!loaded(level,feet)||!level.isInWorldBounds(feet)||!level.getWorldBorder().isWithinBounds(feet))return false;
        for(var pos:List.of(feet.below(),feet,feet.above()))if(unsafe(level.getBlockState(pos)))return false;
        if(!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP))return false;
        var box=new AABB(feet.getX()+.2,feet.getY(),feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        return level.noCollision(box)&&level.getEntitiesOfClass(Player.class,box,q->q!=p).isEmpty();
    }
    private static void teleport(ServerPlayer p,ServerLevel level,BlockPos feet,float yaw){
        p.stopRiding();p.teleportTo(level,feet.getX()+.5,feet.getY(),feet.getZ()+.5,yaw,0);
        p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
    }
    private static void clearReturn(ServerPlayer p){var r=RETURNS.remove(p);if(r!=null)r.release();}
    private static void tickReturn(ServerPlayer p,long now){
        var r=RETURNS.get(p);if(r==null)return;
        if(!inTrial(p)||!p.isAlive()||p.hasDisconnected()){clearReturn(p);return;}
        // Do not grant pressure/progress while evacuating. Return to a clear local floor if available.
        if(p.getY()<64.5&&TrialWorld.isReady(p.server)&&TrialWorld.safeLanding(p.serverLevel(),p,TrialPlan.ENTRY))
            teleport(p,p.serverLevel(),TrialPlan.ENTRY,0);
        p.resetFallDistance();
        if(now<r.retryAt)return;
        if(r.index>=r.choices.size()){
            clearReturn(p);tell(p,"return_held");
            var fresh=new ReturnJob(p,r.token,now);fresh.retryAt=now+100;RETURNS.put(p,fresh);return;
        }
        var d=r.choices.get(r.index);
        if(d.level==p.serverLevel()||d.level.dimension().equals(TrialWorld.DIMENSION)
                ||d.level.dimension().equals(SanctuaryWorld.LEVEL)&&!SanctuaryWorld.isReady(d.level)
                ||d.level.dimension().equals(HubManager.HUB)&&!HubManager.isCurrentHub(d.level)){
            r.release();r.index++;r.since=now;return;
        }
        if(r.ticket==null){r.ticket=Transit.request(d.level,d.feet,p.getUUID());r.since=now;}
        if(loaded(d.level,d.feet)){
            var base=d.ground?new BlockPos(d.feet.getX(),d.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,d.feet.getX(),d.feet.getZ()),d.feet.getZ()):d.feet;
            for(int dx:new int[]{0,-2,2,-1,1})for(int dz:new int[]{0,-1,1}){
                var feet=base.offset(dx,0,dz);
                if(safe(d.level,p,feet)){
                    teleport(p,d.level,feet,d.yaw);
                    if(!inTrial(p)){clearReturn(p);var s=LEASES.get(p.server);if(s!=null&&s.owner==p)end(s,true);return;}
                }
            }
            r.release();r.index++;r.since=now;
        }else if(now-r.since>=RETURN_WAIT){r.release();r.index++;r.since=now;}
    }
    private TrialService(){}
}
