package br.com.mineflux.ascension;

import br.com.mineflux.core.ascension.AscensionEncounter;
import br.com.mineflux.core.ascension.AscensionEncounter.*;
import br.com.mineflux.guardian.GuardianArena;
import br.com.mineflux.guardian.GuardianEntity;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.net.AscensionNet;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import br.com.mineflux.trial.TrialService;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Optional mode reusing the immutable physical arena. All operations run on server thread.
 * Requires explicit GuardianService bridge (documented); no second registration/lease
 * behind the legacy allowlist. No map writes, chunk loads, mining, rewards or client scores.
 */
public final class AscensionService {
    public interface PoseSink { void apply(GuardianEntity entity, AscensionEncounter encounter, long now); }
    public record Hooks(ToIntFunction<ServerPlayer> selectedMask,Predicate<ServerLevel> legacyBusy,PoseSink poses){}
    private static Hooks hooks;
    private static final AtomicLong REVISIONS=new AtomicLong();
    private static final Map<ServerLevel,Lease> LEASES=new HashMap<>();
    private static final class Lease {
        final ServerPlayer owner;final UUID id;final ServerLevel level;final Loadout loadout;
        final String token=UUID.randomUUID().toString();final long armed;
        final boolean assisted;
        AscensionEncounter encounter;GuardianEntity guardian;
        long sampled=-1,lastInput=Long.MIN_VALUE/2,lastSelect=Long.MIN_VALUE/2,lastSequence,revision,nextView,finished=-1;
        Vec3 sampledPosition;
        int selection=-1;
        Lease(ServerPlayer p,Loadout loadout,long now,boolean assisted){
            this.owner=p;this.id=p.getUUID();this.level=p.serverLevel();this.loadout=loadout;
            this.armed=now;this.assisted=assisted;
        }
    }
    public static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return LEASES.keySet().stream().anyMatch(l->l.getServer()==server);}
    public static void register(IEventBus bus,Hooks dependencies){
        Objects.requireNonNull(dependencies);Objects.requireNonNull(dependencies.selectedMask());
        Objects.requireNonNull(dependencies.legacyBusy());Objects.requireNonNull(dependencies.poses());
        if(hooks!=null)throw new IllegalStateException("Ascension registered twice");
        hooks=dependencies;
        bus.addListener((ServerTickEvent.Post e)->{
            var level=e.getServer().getLevel(SanctuaryWorld.LEVEL);
            if(level!=null)tick(level);
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock e)->{
            if(!(e.getEntity() instanceof ServerPlayer p))return;
            Lease s=LEASES.get(p.serverLevel());
            if(s==null||s.owner!=p||s.encounter==null||!GuardianArena.inside(p))return;
            // Owner's arena floor interactions are deliberate marks, not place/use item.
            // Leave station is outside the arena; normal exit remains available.
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(e.getHand()==InteractionHand.MAIN_HAND)floorInput(p,e.getPos(),e.getFace());
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{if(e.getEntity() instanceof ServerPlayer p)cancel(p);});
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{if(e.getEntity() instanceof ServerPlayer p)cancel(p);});
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->{if(e.getEntity() instanceof ServerPlayer p)cancel(p);});
        bus.addListener((ServerStoppingEvent e)->{
            var level=e.getServer().getLevel(SanctuaryWorld.LEVEL);
            if(level!=null){var s=LEASES.get(level);if(s!=null)end(s,null,false);}
        });
    }
    public static boolean engaged(ServerPlayer p){
        var level=p.server.getLevel(SanctuaryWorld.LEVEL);
        var s=level==null?null:LEASES.get(level);
        return s!=null&&s.id.equals(p.getUUID());
    }
    public static boolean busy(ServerLevel level){return level!=null&&LEASES.containsKey(level);}
    public static boolean owns(ServerLevel level,GuardianEntity guardian){
        var s=LEASES.get(level);return s!=null&&s.guardian==guardian&&level.dimension().equals(SanctuaryWorld.LEVEL);
    }
    private static Lease lease(ServerPlayer p){
        var s=LEASES.get(p.serverLevel());return s!=null&&s.owner==p?s:null;
    }
    private static boolean eligible(ServerPlayer p,ServerLevel level){
        if(hooks==null||p.serverLevel()!=level||!level.dimension().equals(SanctuaryWorld.LEVEL)
                ||!p.server.isSameThread()||!p.isAlive()||p.isRemoved()||p.hasDisconnected()
                ||level.getEntity(p.getUUID())!=p||p.isCreative()||p.isSpectator()||p.isPassenger()
                ||!SanctuaryWorld.isReady(level)||TrialService.engaged(p)||hooks.legacyBusy.test(level)
                ||!AscensionSave.supported(p.getPersistentData()))return false;
        var r=Profile.of(p).round();return !r.active()&&!r.pending()&&InfinityService.sanctuaryUnlocks(p)==63;
    }
    private static Loadout readLoadout(ServerPlayer p){
        try{return new Loadout(InfinityService.sanctuaryUnlocks(p),InfinityService.sanctuaryMastery(p),hooks.selectedMask.applyAsInt(p));}
        catch(IllegalArgumentException ex){return null;}
    }
    private static boolean sameLoadout(Lease s){return eligible(s.owner,s.level)&&s.loadout.equals(readLoadout(s.owner));}
    private static boolean expected(ServerLevel l,BlockPos pos){
        if(l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return false;
        var planned=SanctuaryPlan.get().blocks().get(pos);
        return planned!=null&&l.getBlockState(pos).equals(planned.state());
    }
    private static boolean rayFloor(ServerPlayer p,BlockPos at,Direction face){
        var l=p.serverLevel();
        return face==Direction.UP&&expected(l,at)&&l.getBlockState(at).isFaceSturdy(l,at,Direction.UP)
                &&p.getEyePosition().distanceToSqr(at.getCenter())<=20.25
                &&p.pick(Math.min(4.5,p.blockInteractionRange()),1,false) instanceof BlockHitResult hit
                &&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at)&&hit.getDirection()==face;
    }
    private static boolean station(ServerPlayer p){
        var pos=SanctuaryPlan.ARENA_STATION;
        var stand=SanctuaryPlan.stationStand(pos);
        var l=p.serverLevel();Direction face=SanctuaryPlan.stationFace(pos);
        return stand!=null&&face!=null&&expected(l,pos)&&p.blockPosition().distSqr(stand)<=4
                &&p.getEyePosition().distanceToSqr(pos.getCenter())<=20.25
                &&p.pick(Math.min(4.5,p.blockInteractionRange()),1,false) instanceof BlockHitResult hit
                &&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)&&hit.getDirection()==face;
    }
    /** Only the existing SanctuaryService may invoke after token, revision, station and owner check. */
    public static boolean request(ServerPlayer p,boolean assisted){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return false;
        var level=p.serverLevel();
        if(!eligible(p,level)||!station(p))return false;
        if(LEASES.containsKey(level)){tell(p,"busy");return false;}
        Loadout chosen=readLoadout(p);
        if(chosen==null){tell(p,"unlicensed");return false;}
        var s=new Lease(p,chosen,level.getGameTime(),assisted);
        LEASES.put(level,s);tell(p,"armed");send(s);return true;
    }
    private static Vec3 world(double x,double z){return new Vec3(AscensionGate.CX+x,AscensionGate.CY,AscensionGate.CZ+z);}
    private static boolean ground(ServerPlayer p){
        var l=p.serverLevel();var floor=p.blockPosition().below();
        return Math.abs(p.getY()-AscensionGate.CY)<.05
                &&expected(l,floor)&&l.getBlockState(floor).isFaceSturdy(l,floor,Direction.UP)
                &&GuardianArena.canOccupyFor(l,new Vec3(p.getX(),AscensionGate.CY,p.getZ()),p.getBbWidth(),p.getBbHeight(),p,p);
    }
    private static boolean lookingAtGuard(ServerPlayer p,GuardianEntity e){
        double range=Math.min(4.5,p.entityInteractionRange());
        if(!GuardianArena.visible(p,e,range))return false;
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getViewVector(1).scale(range));
        var hit=e.getBoundingBox().inflate(.05).clip(eye,end);
        return hit.isPresent()&&p.serverLevel().clip(new ClipContext(eye,hit.get(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static boolean lookingAtMark(ServerPlayer p){
        if(!(p.pick(Math.min(4.5,p.blockInteractionRange()),1,false) instanceof BlockHitResult hit)
                ||hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return false;
        var pos=hit.getBlockPos();Mark mark=AscensionGate.floorMark(pos.getX(),pos.getY(),pos.getZ());
        return mark!=null&&AscensionGate.standing(mark,p.getX(),p.getZ())&&rayFloor(p,pos,Direction.UP);
    }
    private static boolean sampleMatches(Lease s,ServerPlayer p){
        var a=s.sampledPosition;return a!=null&&AscensionGate.stableSample(s.level.getGameTime(),s.sampled,p.getX(),p.getY(),p.getZ(),a.x,a.y,a.z);
    }
    private static boolean legalInput(Lease s,ServerPlayer p){
        return s!=null&&s.owner==p&&s.encounter!=null&&s.finished<0&&sameLoadout(s)
                &&GuardianArena.canContinue(s.level,p,s.guardian)&&ground(p)&&sampleMatches(s,p)
                &&s.level.getGameTime()-s.lastInput>=4;
    }
    private static boolean settled(Lease s){
        return s.guardian.position().distanceToSqr(world(s.encounter.guardianTargetX(),s.encounter.guardianTargetZ()))<=.25*.25;
    }
    public static void floorInput(ServerPlayer p,BlockPos target,Direction face){
        var s=lease(p);
        if(!legalInput(s,p)||!rayFloor(p,target,face))return;
        Mark m=AscensionGate.floorMark(target.getX(),target.getY(),target.getZ());
        if(m==null||!AscensionGate.standing(m,p.getX(),p.getZ()))return;
        var v=s.encounter.view();Result r;
        if(v.phase()==Phase.PACT)r=s.encounter.choose(AscensionGate.pact(m));
        else if(v.phase()==Phase.OPEN&&AscensionGate.validTechnique(s.selection,AscensionGate.allowed(s.loadout))&&s.selection>=0)
            r=s.encounter.cast(Technique.values()[s.selection]);
        else return;
        s.lastInput=s.level.getGameTime();
        if(r==Result.ACCEPTED){hooks.poses.apply(s.guardian,s.encounter,s.lastInput);send(s);}
        else tell(p,"refused_mark");
    }
    /** Called ONLY by GuardianService's main-hand verified real entity interaction. */
    public static void interact(ServerPlayer p,GuardianEntity guardian){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        var s=lease(p);
        if(!legalInput(s,p)||s.guardian!=guardian||!settled(s)||!lookingAtGuard(p,guardian))return;
        s.lastInput=s.level.getGameTime();
        if(s.encounter.seal()==Result.ACCEPTED){hooks.poses.apply(guardian,s.encounter,s.lastInput);send(s);}
        else tell(p,"refused_seal");
    }
    /** Only selects a technique or cancels. No packet can cast, move, seal or award. */
    public static void request(ServerPlayer p,AscensionNet.Request packet){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        var s=lease(p);if(s==null||!p.server.isSameThread()||!packet.valid()||!sameLoadout(s)
                ||!AscensionGate.owns(s.id,p.getUUID(),s.token,packet.token())
                ||!AscensionGate.requestFresh(s.revision,packet.revision(),s.lastSequence,packet.sequence()))return;
        long now=s.level.getGameTime();
        if(packet.cancel()){s.lastSequence=packet.sequence();end(s,"cancelled",true);return;}
        if(s.finished>=0||s.encounter==null||!GuardianArena.inside(p)||now-s.lastSelect<4
                ||!AscensionGate.validTechnique(packet.selection(),AscensionGate.allowed(s.loadout)))return;
        s.lastSequence=packet.sequence();s.lastSelect=now;s.selection=packet.selection();send(s);
    }
    private static boolean start(Lease s,long now){
        var p=s.owner;
        if(!AscensionGate.standing(Mark.ENTRY,p.getX(),p.getZ())||!GuardianArena.canEnterAscension(p))return false;
        var guardian=new GuardianEntity(ModContent.GUARDIAN.get(),s.level);
        Vec3 c=world(0,0);guardian.moveTo(c.x,c.y,c.z,0,0);
        if(!GuardianArena.canOccupyFor(s.level,c,guardian.getBbWidth(),guardian.getBbHeight(),guardian,p)){guardian.discard();return false;}
        var entering=AscensionEncounter.begin(s.loadout,now,s.assisted);
        // Validate first authoritative sample before publishing/spawning the guardian.
        // A failed first observation must never strand an occupied lease with an already-terminal core.
        var frame=new Frame(p.getX()-AscensionGate.CX,p.getZ()-AscensionGate.CZ,ground(p),false);
        if(!frame.ground()||entering.tick(now,frame)!=Result.ACCEPTED){
            guardian.discard();end(s,"unverified",true);return false;
        }
        s.encounter=entering;s.guardian=guardian;
        guardian.setCustomName(Component.translatable("ascension.mineflux.guardian"));guardian.setCustomNameVisible(false);
        if(!s.level.addFreshEntity(guardian)){end(s,"unverified",true);return false;}
        s.sampled=now;s.sampledPosition=p.position();
        hooks.poses.apply(guardian,s.encounter,now);tell(p,"started");send(s);return true;
    }
    private static boolean move(Lease s){
        var g=s.guardian;var p=s.owner;Vec3 a=g.position(),b=world(s.encounter.guardianTargetX(),s.encounter.guardianTargetZ()),delta=b.subtract(a);
        double dist=delta.length();boolean ok=true;
        if(dist>.001){
            Vec3 dst=dist>.15?a.add(delta.scale(.15/dist)):b;
            if(GuardianArena.canStepFor(s.level,g,dst,p)){g.moveTo(dst.x,dst.y,dst.z,g.getYRot(),0);g.setDeltaMovement(Vec3.ZERO);}
            else ok=false;
        }
        double dx=p.getX()-g.getX(),dz=p.getZ()-g.getZ();
        if(dx*dx+dz*dz>.001){float yaw=(float)Math.toDegrees(Math.atan2(dz,dx))-90;
            float body=Mth.approachDegrees(g.yBodyRot,yaw,9F);
            g.setYBodyRot(body);g.setYHeadRot(Mth.approachDegrees(g.getYHeadRot(),yaw,12F));g.setYRot(body);}
        return ok;
    }
    private static void tick(ServerLevel level){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.allows(level.getServer()))return;
        var s=LEASES.get(level);if(s==null)return;
        long now=level.getGameTime();var p=s.owner;
        if(!sameLoadout(s)){end(s,"cancelled",true);return;}
        if(s.encounter==null){
            if(now<s.armed||now-s.armed>AscensionGate.ARM_TICKS||p.position().distanceToSqr(world(0,0))>256){end(s,"arm_timeout",true);return;}
            if(now%5==0)start(s,now);
            if(LEASES.get(level)==s&&now>=s.nextView)send(s);
            return;
        }
        if(!GuardianArena.canContinue(level,p,s.guardian)){end(s,"arena_exit",true);return;}
        // A visitor has no authority over this lease. Physical obstructions block only the attempted movement; no forced visitor move or automatic owner cancellation.
        if(s.finished>=0){if(now-s.finished>=AscensionGate.OUTRO_TICKS)end(s,null,true);else if(now>=s.nextView)send(s);return;}
        if(now==s.sampled)return;
        Result r=s.encounter.tick(now,new Frame(p.getX()-AscensionGate.CX,p.getZ()-AscensionGate.CZ,
                ground(p),lookingAtMark(p)||lookingAtGuard(p,s.guardian)));
        s.sampled=now;s.sampledPosition=p.position();
        boolean moved=move(s);
        hooks.poses.apply(s.guardian,s.encounter,now);
        if(!moved&&now%20==0)tell(p,"blocked_guardian");
        if(r==Result.COMPLETE||r==Result.FAILED){
            s.finished=now;
            // Check authorization and real terminal world facts BEFORE consuming proof.
            boolean legal=r==Result.COMPLETE&&sameLoadout(s)&&GuardianArena.canContinue(level,p,s.guardian)
                    &&ground(p)&&AscensionGate.standing(Mark.ENTRY,p.getX(),p.getZ());
            if(legal){var proof=s.encounter.takeProof();
                boolean first=proof.isPresent()&&AscensionSave.award(p.getPersistentData(),proof.get());
                tell(p,proof.isEmpty()?"unverified":first?"proof":"already");
            }else tell(p,r==Result.COMPLETE?"unverified":"failed");
            send(s);return;
        }
        if(now>=s.nextView)send(s);
    }
    public static void cancel(ServerPlayer p){
        var l=p.server.getLevel(SanctuaryWorld.LEVEL);
        var s=l==null?null:LEASES.get(l);
        // A stale event from an older player object sharing the UUID must not cancel a fresh lease.
        // After respawn, the tick invalidates the replaced owner by identity through eligible().
        if(s!=null&&s.owner==p)end(s,"cancelled",!s.owner.hasDisconnected());
    }
    private static void end(Lease s,String reason,boolean notify){
        if(!LEASES.remove(s.level,s))return;
        if(s.encounter!=null)s.encounter.cancel();
        if(s.guardian!=null&&!s.guardian.isRemoved())s.guardian.discard();
        if(notify&&!s.owner.hasDisconnected()){
            if(reason!=null)tell(s.owner,reason);
            PacketDistributor.sendToPlayer(s.owner,AscensionNet.View.closed(s.token,REVISIONS.incrementAndGet(),AscensionSave.proofs(s.owner.getPersistentData())));
        }
    }
    private static void tell(ServerPlayer p,String key){
        if(!p.hasDisconnected())p.displayClientMessage(Component.translatable("ascension.mineflux."+key),true);
    }
    private static void send(Lease s){
        if(s.owner.hasDisconnected())return;
        s.revision=REVISIONS.incrementAndGet();s.nextView=s.level.getGameTime()+5;
        PacketDistributor.sendToPlayer(s.owner,AscensionNet.View.from(s.token,s.revision,s.selection,
                AscensionGate.allowed(s.loadout),s.encounter==null?null:s.encounter.view(),
                s.encounter==null?null:s.encounter.echoFrame().orElse(null),AscensionSave.proofs(s.owner.getPersistentData())));
    }
    private AscensionService(){}
}
