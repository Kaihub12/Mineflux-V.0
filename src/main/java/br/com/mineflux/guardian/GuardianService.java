package br.com.mineflux.guardian;

import br.com.mineflux.player.ProfileBoundary;
import br.com.mineflux.core.GuardianEncounter;
import br.com.mineflux.core.SanctuaryTrial.Gem;
import br.com.mineflux.core.SanctuaryTrial.Style;
import br.com.mineflux.mine.InfinityService;
import br.com.mineflux.player.Profile;
import br.com.mineflux.registry.ModContent;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * One exclusive temporary rehearsal per Sanctuary. No mining round, damage, loot, terrain writes,
 * forced visitor moves or client-supplied scores. Everything here runs on the logical server thread.
 */
public final class GuardianService {
    public static final int ARM_TICKS=400,MAX_ENCOUNTER_TICKS=3600,OUTRO_TICKS=36;
    public static final double WIDTH=.9,HEIGHT=2.6,CLICK_RANGE=4.5;
    private static final Map<ServerLevel,Lease> LEASES=new HashMap<>();
    private static final class Lease {
        final ServerPlayer owner;
        final Style style;
        final long armedAt;
        GuardianEntity guardian;
        GuardianEncounter encounter;
        long activeAt,lastInput=Long.MIN_VALUE/2,terminalAt=-1;
        boolean click;
        String lastHint="";
        int lastPhase=-1;
        Lease(ServerPlayer owner,Style style,long now){this.owner=owner;this.style=style;this.armedAt=now;}
    }

    public static void register(IEventBus bus){
        br.com.mineflux.ascension.AscensionService.register(bus,new br.com.mineflux.ascension.AscensionService.Hooks(
                InfinityService::sanctuarySelected,LEASES::containsKey,GuardianEntity::poseAscension));
        ProfileBoundary.listen(bus,ServerTickEvent.Post.class,(ServerTickEvent.Post e)->{
            ServerLevel l=e.getServer().getLevel(SanctuaryWorld.LEVEL);
            if(l!=null)tick(l);
        });
        ProfileBoundary.listen(bus,PlayerEvent.PlayerChangedDimensionEvent.class,(PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)cancel(p);
        });
        ProfileBoundary.listen(bus,PlayerEvent.PlayerLoggedOutEvent.class,(PlayerEvent.PlayerLoggedOutEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)cancel(p);
        });
        ProfileBoundary.listen(bus,PlayerEvent.PlayerRespawnEvent.class,(PlayerEvent.PlayerRespawnEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)cancel(p);
        });
        ProfileBoundary.listen(bus,ServerStoppingEvent.class,(ServerStoppingEvent e)->{
            var l=e.getServer().getLevel(SanctuaryWorld.LEVEL);
            if(l!=null){var lease=LEASES.get(l);if(lease!=null)end(l,lease,null);}
        });
        // No summons, stale unloaded copies or externally spawned duplicate manifestations.
        ProfileBoundary.listen(bus,EntityJoinLevelEvent.class,(EntityJoinLevelEvent e)->{
            if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof GuardianEntity g&&!owns(l,g))
                e.setCanceled(true);
        });
        // Block normal entity/item interactions (leash, nametag, bucket, offhand...) even for spectators.
        ProfileBoundary.listen(bus,PlayerInteractEvent.EntityInteract.class,(PlayerInteractEvent.EntityInteract e)->{
            if(e.getTarget() instanceof GuardianEntity g){
                e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
                if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND)interact(p,g);
            }
        });
        ProfileBoundary.listen(bus,PlayerInteractEvent.EntityInteractSpecific.class,(PlayerInteractEvent.EntityInteractSpecific e)->{
            if(e.getTarget() instanceof GuardianEntity g){
                e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
                if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND)interact(p,g);
            }
        });
    }

    /** Observational guard for QA visits: protect both legacy and Ascension reservations. */
    public static boolean qaArenaReserved(ServerLevel level){
        return level!=null&&(LEASES.containsKey(level)||br.com.mineflux.ascension.AscensionService.busy(level));
    }
    public static boolean engaged(ServerPlayer p){
        ServerLevel level=p.server.getLevel(SanctuaryWorld.LEVEL);
        var lease=level==null?null:LEASES.get(level);
        return lease!=null&&lease.owner.getUUID().equals(p.getUUID())||br.com.mineflux.ascension.AscensionService.engaged(p);
    }
    public static boolean owns(ServerLevel l,GuardianEntity g){
        var s=LEASES.get(l);
        return l.dimension().equals(SanctuaryWorld.LEVEL)&&(s!=null&&s.guardian==g||br.com.mineflux.ascension.AscensionService.owns(l,g));
    }
    private static boolean eligiblePlayer(ServerPlayer p,ServerLevel l){
        if(p.serverLevel()!=l||!p.isAlive()||p.isRemoved()||l.getEntity(p.getUUID())!=p
                ||p.isCreative()||p.isSpectator()||p.isPassenger()
                ||!SanctuaryWorld.isReady(l))return false;
        var r=Profile.of(p).round();
        return !r.active()&&!r.pending();
    }
    private static Style style(ServerPlayer p,Gem gem){
        return gem==null?null:SanctuaryService.specialization(p,gem.bit());
    }
    private static boolean authorized(ServerPlayer p,Style selected){
        if(selected==null||!GuardianSave.supported(p.getPersistentData()))return false;
        int bit=selected.gem.bit();
        return (InfinityService.sanctuaryUnlocks(p)&InfinityService.sanctuaryMastery(p)
                &SanctuaryService.load(p).recorded()&bit)!=0 && style(p,selected.gem)==selected;
    }
    private static boolean atStation(ServerPlayer p){
        BlockPos pos=SanctuaryPlan.ARENA_STATION;
        var level=p.serverLevel();
        var stand=SanctuaryPlan.stationStand(pos);
        return level.hasChunkAt(pos)&&stand!=null&&!level.isEmptyBlock(pos)
                &&p.blockPosition().distSqr(stand)<=4
                &&p.getEyePosition().distanceToSqr(pos.getCenter())<=20.25
                &&p.pick(Math.min(CLICK_RANGE,p.blockInteractionRange()),1,false) instanceof BlockHitResult hit
                &&hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)
                &&hit.getDirection()==SanctuaryPlan.stationFace(pos);
    }
    /** Called from the existing arena panel's authenticated SanctuaryService request. */
    public static boolean request(ServerPlayer p,Gem gem){
        var l=p.serverLevel();
        if(!p.server.isSameThread()||!l.dimension().equals(SanctuaryWorld.LEVEL)
                ||!eligiblePlayer(p,l)||!atStation(p))return false;
        if(br.com.mineflux.ascension.AscensionService.busy(l)){tell(p,"busy",false);return false;}
        var old=LEASES.get(l);
        if(old!=null){
            if(old.owner==p){end(l,old,"cancelled");return true;}
            tell(p,"busy",false);return false;
        }
        if(!GuardianSave.supported(p.getPersistentData())){
            tell(p,"unsupported",false);return false;
        }
        Style selected=style(p,gem);
        if(!authorized(p,selected)){tell(p,"need_style",false);return false;}
        LEASES.put(l,new Lease(p,selected,l.getGameTime()));
        tell(p,"armed",false);
        return true;
    }
    /** Any lifecycle exit revokes only this player's lease, even if their level already changed. */
    public static void cancel(ServerPlayer p){
        var l=p.server.getLevel(SanctuaryWorld.LEVEL);
        var s=l==null?null:LEASES.get(l);
        if(s!=null&&s.owner.getUUID().equals(p.getUUID()))end(l,s,null);
    }
    private static void tell(ServerPlayer p,String id,boolean overlay){
        if(!p.hasDisconnected())p.displayClientMessage(Component.translatable("guardian.mineflux."+id),overlay);
    }
    private static void end(ServerLevel l,Lease s,String reason){
        if(!LEASES.remove(l,s))return;
        if(s.guardian!=null&&!s.guardian.isRemoved())s.guardian.discard();
        if(reason!=null&&s.terminalAt<0){tell(s.owner,reason,false);}
    }
    private static Vec3 center(){
        var c=GuardianArena.CENTER;return new Vec3(c.getX()+.5,c.getY(),c.getZ()+.5);
    }
    private static Vec3 at(double x,double z){return center().add(x,0,z);}
    private static boolean validOffset(double x,double z){
        return Double.isFinite(x)&&Double.isFinite(z)&&Math.abs(x)<=5&&Math.abs(z)<=5;
    }
    private static boolean looking(ServerPlayer p,GuardianEntity g,double range){
        if(!GuardianArena.visible(p,g,CLICK_RANGE))return false;
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getViewVector(1).scale(range));
        Optional<Vec3> hit=g.getBoundingBox().inflate(.05).clip(eye,end);
        if(hit.isEmpty())return false;
        return p.serverLevel().clip(new ClipContext(eye,hit.get(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()==HitResult.Type.MISS;
    }
    private static boolean settled(Lease s){
        if(s.guardian==null||s.encounter==null)return false;
        return s.guardian.position().distanceToSqr(at(s.encounter.targetX(),s.encounter.targetZ()))<=.25*.25;
    }
    /** Real entity interaction only. Client hit vector is deliberately ignored. */
    public static void interact(ServerPlayer p,GuardianEntity g){
        var l=p.serverLevel();
        if(br.com.mineflux.ascension.AscensionService.owns(l,g)){br.com.mineflux.ascension.AscensionService.interact(p,g);return;}
        var s=LEASES.get(l);
        if(!p.server.isSameThread()||s==null||s.owner!=p||s.guardian!=g||s.encounter==null||s.terminalAt>=0
                ||!eligiblePlayer(p,l)||!GuardianArena.inArena(p.position()))return;
        long now=l.getGameTime();
        if(now-s.lastInput<4)return;
        s.lastInput=now;
        if(authorized(p,s.style)&&settled(s)&&looking(p,g,Math.min(CLICK_RANGE,p.entityInteractionRange())))s.click=true;
    }
    private static boolean launch(ServerLevel l,Lease s,long now){
        if(!GuardianArena.canEnter(s.owner))return false;
        var g=new GuardianEntity(ModContent.GUARDIAN.get(),l);
        var c=center();g.moveTo(c.x,c.y,c.z,0,0);
        if(!GuardianArena.canOccupy(l,c,WIDTH,HEIGHT,g))return false;
        s.encounter=GuardianEncounter.begin(s.style,now,true);
        s.activeAt=now;s.guardian=g;
        g.setCustomName(Component.translatable("guardian.mineflux.name."+s.style.gem.name().toLowerCase(java.util.Locale.ROOT)));
        g.setCustomNameVisible(false);
        g.pose(s.encounter,now,true);
        if(!l.addFreshEntity(g)){s.guardian=null;s.encounter=null;g.discard();end(l,s,"unverified");return false;}
        tell(s.owner,"started",false);
        return true;
    }
    private static void moveGuardian(ServerLevel l,Lease s){
        var g=s.guardian;var e=s.encounter;
        if(!validOffset(e.targetX(),e.targetZ()))return;
        Vec3 a=g.position(),b=at(e.targetX(),e.targetZ()),delta=b.subtract(a);
        final double dist=delta.length();
        if(dist>.001){
            Vec3 dst=dist>.15?a.add(delta.scale(.15/dist)):b;
            if(GuardianArena.canStep(l,g,dst)){
                g.moveTo(dst.x,dst.y,dst.z,g.getYRot(),0);
                g.setDeltaMovement(Vec3.ZERO);
            }
        }
        double dx=s.owner.getX()-g.getX(),dz=s.owner.getZ()-g.getZ();
        if(dx*dx+dz*dz>.001){
            float yaw=(float)(Math.atan2(dz,dx)*180/Math.PI)-90F;
            var body=Mth.approachDegrees(g.yBodyRot,yaw,9F);
            g.setYBodyRot(body);g.setYHeadRot(Mth.approachDegrees(g.getYHeadRot(),yaw,12F));
            g.setYRot(body);
        }
    }
    private static boolean transit(ServerLevel l,Lease s,GuardianEncounter.Transit t){
        var p=s.owner;double x=t.x(),z=t.z();
        if(!validOffset(x,z)||!eligiblePlayer(p,l)||!authorized(p,s.style))return false;
        double cap=switch(s.style){
            case LEAP -> 8.0;
            case ROUTE -> 4.0;
            case REWIND -> 12.0;
            default -> 0.0;
        };
        Vec3 dst=at(x,z);
        if(cap<=0||!GuardianArena.inArena(dst)||p.position().distanceToSqr(dst)>cap*cap
                ||!GuardianArena.canOccupy(l,dst,p.getBbWidth(),p.getBbHeight(),p))return false;
        // A route must not tunnel through a player obstruction. Only the verified arena and a
        // collision-free destination are eligible; world border and fluids are checked by canOccupy.
        if(l.clip(new ClipContext(p.getEyePosition(),dst.add(0,p.getEyeHeight(),0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,p)).getType()!=HitResult.Type.MISS)return false;
        p.teleportTo(l,dst.x,dst.y,dst.z,p.getYRot(),p.getXRot());
        p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
        return p.serverLevel()==l&&p.position().distanceToSqr(dst)<.01;
    }
    private static void resolve(ServerLevel l,Lease s,long now){
        var p=s.owner;
        s.terminalAt=now;
        if(!s.encounter.won()){tell(p,"failed",false);return;}
        if(!eligiblePlayer(p,l)||!authorized(p,s.style)
                ||!GuardianArena.inArena(p.position())||!GuardianArena.canContinue(l,p,s.guardian)){
            tell(p,"unverified",false);return;
        }
        var data=p.getPersistentData();int bit=s.style.gem.bit();
        if((GuardianSave.seals(data)&bit)!=0){tell(p,"already",false);return;}
        if(GuardianSave.award(data,bit)&&(GuardianSave.seals(data)&bit)!=0){
            tell(p,"awarded",false);
        }else tell(p,"unverified",false);
    }
    private static void tick(ServerLevel l){
        var s=LEASES.get(l);if(s==null)return;
        var p=s.owner;long now=l.getGameTime();
        if(ProfileBoundary.isHeld(p)){end(l,s,null);return;}
        if(!eligiblePlayer(p,l)||!authorized(p,s.style)){end(l,s,"cancelled");return;}
        if(s.guardian==null){
            if(now-s.armedAt>ARM_TICKS){end(l,s,"arm_timeout");return;}
            // Keep the reservation only in the immediate approach to the existing arena.
            if(p.position().distanceToSqr(center())>256){end(l,s,"cancelled");return;}
            if(now%5==0&&!launch(l,s,now)&&LEASES.get(l)==s&&now%40==0)tell(p,"approach",true);
            return;
        }
        var g=s.guardian;
        if(g.isRemoved()||g.level()!=l||!GuardianArena.inArena(p.position())
                ||!GuardianArena.canContinue(l,p,g)){
            end(l,s,"arena_exit");return;
        }
        if(s.terminalAt>=0){
            if(now-s.terminalAt>=OUTRO_TICKS)end(l,s,null);
            return;
        }
        if(now-s.activeAt>MAX_ENCOUNTER_TICKS){end(l,s,"timeout");return;}
        var e=s.encounter;
        moveGuardian(l,s);
        boolean look=settled(s)&&looking(p,g,CLICK_RANGE);
        boolean click=s.click&&look&&looking(p,g,Math.min(CLICK_RANGE,p.entityInteractionRange()));
        var c=center();
        e.tick(now,new GuardianEncounter.Frame(p.getX()-c.x,p.getZ()-c.z,p.getYRot(),look,p.isCrouching(),click));
        s.click=false;
        e.takeTransitRequest().ifPresent(t->e.ackTransit(transit(l,s,t)));
        g.pose(e,now,false);
        if(e.finished()){g.pose(e,now,true);resolve(l,s,now);return;}
        String hint=e.feedback();
        if(e.phase()!=s.lastPhase||!hint.equals(s.lastHint)||now%20==0){
            s.lastHint=hint;s.lastPhase=e.phase();
            long secs=Math.max(0,(e.phaseEnds()-now+19)/20);
            p.displayClientMessage(Component.translatable("guardian.mineflux.status",
                    Component.translatable("guardian.mineflux.feedback."+hint),secs),true);
        }
    }
    private GuardianService(){}
}
