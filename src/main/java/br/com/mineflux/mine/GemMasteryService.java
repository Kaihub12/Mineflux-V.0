package br.com.mineflux.mine;

import br.com.mineflux.core.*;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.core.SanctuaryTrial.Style;
import br.com.mineflux.sanctuary.SanctuaryService;
import br.com.mineflux.net.PowerState;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import static br.com.mineflux.core.Infinity.*;

/** Ephemeral server state only; no item grants, rewind of inventories, chunk tickets or new packets. */
final class GemMasteryService {
    static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return SESSIONS.keySet().stream().anyMatch(p->p.server==server);}
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static final class Session {
        final String round; final int room, generation; final GemMastery.Trail trail=new GemMastery.Trail();
        final ArrayDeque<BlockPos> fracture=new ArrayDeque<>();
        int due,refine,refineEnd,soul,soulEnd;
        boolean condensed,directedSoul;
        UUID receiver; String receiverRound="",previous="";
        Session(String round,int room,int generation){this.round=round;this.room=room;this.generation=generation;}
    }
    private static Session session(ServerPlayer p,MineManager.Chamber c,MiningRound r,boolean create){
        var s=SESSIONS.get(p);
        if(s!=null && (!s.round.equals(r.id()) || s.room!=c.x() || s.generation!=c.cycle())){forget(p);s=null;}
        if(s==null && create){s=new Session(r.id(),c.x(),c.cycle());SESSIONS.put(p,s);}
        return s;
    }
    static void forget(ServerPlayer p){SESSIONS.remove(p);}
    static boolean allowed(ServerPlayer p,MineManager.Chamber c,MiningRound r,long now){
        return c!=null && MineManager.inMines(p) && !p.isRemoved() && p.isAlive() && !p.isSpectator() && !p.isCreative()
            && c.contains(p) && r.active() && r.mine()==c.mine().ordinal() && now<r.endsAt()
            && MineManager.validLoan(p,p.getMainHandItem()) && !c.powers().cosmic.blocked(now)
            && !c.powers().aspect.suppressPower(now) && !c.powers().aspect.suppressDerived(now);
    }
    private static BlockHitResult aim(ServerPlayer p,double range){
        return p.pick(range,1,false) instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK?h:null;
    }
    static boolean safe(ServerPlayer p,MineManager.Chamber c,BlockPos feet){
        var l=p.serverLevel();
        if(Math.abs(feet.getX()-c.x())>=MineLayout.ROOM || Math.abs(feet.getZ())>=MineLayout.ROOM
                || feet.getY()<MineLayout.FLOOR-MineLayout.DEPTH+1 || feet.getY()>MineLayout.FLOOR+1
                || MineLayout.onExit(c.mine(),feet.getX()-c.offset(),feet.getY(),feet.getZ()) || !l.hasChunkAt(feet)
                || !l.getBlockState(feet.below()).isFaceSturdy(l,feet.below(),Direction.UP)
                || !l.isEmptyBlock(feet) || !l.isEmptyBlock(feet.above()))return false;
        var body=p.getDimensions(Pose.STANDING).makeBoundingBox(feet.getBottomCenter());
        if(!l.noCollision(p,body))return false;
        return l.getEntitiesOfClass(ServerPlayer.class,body,other->other!=p && other.isAlive() && !other.isSpectator()).isEmpty();
    }
    private static void travel(ServerPlayer p,MiningRound r,BlockPos feet,int gem){
        var from=p.blockPosition();
        p.teleportTo(p.serverLevel(),feet.getX()+.5,feet.getY(),feet.getZ()+.5,p.getYRot(),p.getXRot());
        p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
        InfinityService.impact(p,r.id(),from,gem);
        InfinityService.impact(p,r.id(),feet,gem);
    }
    private static ArrayDeque<BlockPos> fracture(ServerPlayer p,MineManager.Chamber c,BlockHitResult hit,int rank,Style style){
        var result=new ArrayDeque<BlockPos>();
        if(hit==null || !GearMining.eligible(p,c,hit.getBlockPos(),null))return result;
        Direction in=hit.getDirection().getOpposite();
        Direction a=in.getAxis()==Direction.Axis.Y?Direction.EAST:Direction.UP;
        Direction b=in.getAxis()==Direction.Axis.Z?Direction.EAST:Direction.SOUTH;
        var center=hit.getBlockPos();
        var lanes=new ArrayList<>(List.of(center,center.relative(a),center.relative(a.getOpposite()),center.relative(b),center.relative(b.getOpposite())));
        if(style==Style.FRACTURE)for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1})lanes.add(center.relative(a,dx).relative(b,dz));
        for(var cell:SanctuaryVariants.fault(style,rank,(lane,depth)->GearMining.eligible(p,c,lanes.get(lane).relative(in,depth),null)))
            result.addLast(lanes.get(cell.lane()).relative(in,cell.depth()));
        return result;
    }
    private static ServerPlayer receiver(ServerPlayer p,MineManager.Chamber c,long now){
        // Only a co-miner in the same live room whom the caster is deliberately looking at.
        ServerPlayer best=null; double bestCos=.93;
        var area=p.getBoundingBox().inflate(GemMastery.SOUL_RANGE);
        for(var other:p.serverLevel().getEntitiesOfClass(ServerPlayer.class,area,other->other!=p && other.isAlive() && !other.isSpectator())){
            if(other==p || p.distanceToSqr(other)>GemMastery.SOUL_RANGE*GemMastery.SOUL_RANGE)continue;
            var mate=MineManager.chamber(other);
            if(mate==null || mate.x()!=c.x() || !allowed(other,mate,Profile.of(other).round(),now) || !p.hasLineOfSight(other))continue;
            double cos=p.getLookAngle().dot(other.getEyePosition().subtract(p.getEyePosition()).normalize());
            if(cos>bestCos){best=other;bestCos=cos;}
        }
        return best==null?p:best;
    }
    /** Returns the localized reason for a rejected action, null only after a real acquisition. */
    static String cast(ServerPlayer p,MineManager.Chamber c,MiningRound r,int gem,int rank){
        if(!allowed(p,c,r,System.currentTimeMillis()))return "mine";
        var s=session(p,c,r,true);
        Style style=SanctuaryService.specialization(p,gem);
        switch(gem){
            case POWER -> {
                if(r.used()>=r.capacity())return "mastery.bag";
                var hit=aim(p,p.blockInteractionRange());
                var targets=fracture(p,c,hit,rank,style);
                if(targets.isEmpty())return "mastery.face";
                s.fracture.clear();s.fracture.addAll(targets);
                s.due=p.tickCount+Infinity.travelTicks(POWER);
                PacketDistributor.sendToPlayer(p,new InfinityNet.Trace(r.id(),targets.getFirst(),hit.getDirection(),POWER,Infinity.travelTicks(POWER)));
            }
            case SPACE -> {
                int range=SanctuaryVariants.stepRange(style,rank);
                var hit=aim(p,range);
                if(p.isPassenger()||hit==null||hit.getDirection()!=Direction.UP)return "mastery.floor";
                var feet=hit.getBlockPos().above();
                if(style==Style.ROUTE&&!safe(p,c,feet)){
                    BlockPos alternate=null;
                    for(var dir:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST)){
                        var trial=feet.relative(dir);
                        if(trial.distSqr(p.blockPosition())<=1||!safe(p,c,trial)||p.getEyePosition().distanceToSqr(trial.getCenter())>range*range)continue;
                        var clip=p.serverLevel().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),trial.getCenter(),
                                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(clip.getType()==HitResult.Type.MISS){alternate=trial;break;}
                    }
                    if(alternate==null)return "mastery.floor";feet=alternate;
                }
                if(feet.distSqr(p.blockPosition())<=1||!safe(p,c,feet))return "mastery.floor";
                travel(p,r,feet,SPACE);
            }
            case REALITY -> {
                if(r.used()>=r.capacity())return "mastery.bag";
                s.condensed=style==Style.STRUCTURE;
                s.refine=GemMastery.doses(rank);s.refineEnd=p.tickCount+GemMastery.duration(rank);
            }
            case SOUL -> {
                if(r.used()>=r.capacity())return "mastery.bag";
                var ally=style==Style.RESCUE?p:receiver(p,c,System.currentTimeMillis());
                if(style==Style.CHOIR&&ally==p)return "sanctuary.ally";
                s.directedSoul=style==Style.CHOIR;
                var targetPowers=MineManager.chamber(ally).powers();
                if(targetPowers.tool==ActivePower.NONE && targetPowers.card==ActivePower.NONE)return "mastery.arsenal";
                s.receiver=ally.getUUID();s.receiverRound=Profile.of(ally).round().id();s.previous="";
                s.soul=GemMastery.pulses(rank);s.soulEnd=p.tickCount+GemMastery.duration(rank);
                InfinityService.impact(p,r.id(),ally.blockPosition(),SOUL);
            }
            case TIME -> {
                if(p.isPassenger())return "mastery.anchor";
                if(style==Style.SUSTAIN){
                    var slot=p.isShiftKeyDown()?ActivePowers.Slot.CARD:ActivePowers.Slot.TOOL;
                    if(!c.powers().sustainCooldown(slot,p.serverLevel().getGameTime(),rank))return "sanctuary.cooldown";
                    PowerState.send(p,r.id(),c.powers());
                    InfinityService.impact(p,r.id(),p.blockPosition(),TIME);break;
                }
                var anchor=s.trail.recall(p.tickCount,rank,packed->{
                    var pos=BlockPos.of(packed);double dist=pos.distSqr(p.blockPosition());
                    return dist>=4 && dist<=GemMastery.MAX_RECALL_RANGE*GemMastery.MAX_RECALL_RANGE && safe(p,c,pos);
                });
                if(anchor.isEmpty())return "mastery.anchor";
                travel(p,r,BlockPos.of(anchor.getAsLong()),TIME);
            }
            case MIND -> {
                if(r.used()>=r.capacity())return "mastery.bag";
                if(style==Style.SENSE){
                    if(!MindSwarm.summonSurvey(p,rank))return "mastery.seam";
                    break;
                }
                var hit=aim(p,Math.min(p.blockInteractionRange(),MindFlight.RANGE));
                if(hit==null || !GearMining.isOre(p,c,hit.getBlockPos()) || !GearMining.eligible(p,c,hit.getBlockPos(),null))return "mastery.seam";
                var delta=hit.getBlockPos().subtract(p.blockPosition());
                if(!MindFlight.inReach(delta.getX(),delta.getY(),delta.getZ()))return "mastery.seam";
                MindSwarm.summonFocused(p,rank,p.serverLevel().getBlockState(hit.getBlockPos()).getBlock());
            }
            default -> {return "mastery.locked";}
        }
        return null;
    }
    static void normal(ServerPlayer p,int effects){
        var s=SESSIONS.get(p);
        if(s==null)return;
        if((effects&REALITY)!=0)s.refine=0;
        if((effects&SOUL)!=0)s.soul=0;
        if((effects&POWER)!=0)s.fracture.clear();
    }
    static void tick(ServerPlayer p,MineManager.Chamber c,boolean record){
        var s=SESSIONS.get(p);
        if(!record && (s==null || s.fracture.isEmpty()))return;
        var r=Profile.of(p).round();
        if(!allowed(p,c,r,System.currentTimeMillis())){
            if(s!=null)forget(p);
            return;
        }
        s=session(p,c,r,record);
        if(s==null)return;
        if(record && p.onGround() && !p.isPassenger() && safe(p,c,p.blockPosition()))s.trail.record(p.tickCount,p.blockPosition().asLong());
        if(s.fracture.isEmpty()||p.tickCount<s.due)return;
        if(c.cycle()!=s.generation||r.used()>=r.capacity()){s.fracture.clear();return;}
        var batch=new ArrayList<BlockPos>(5);
        // One layer per two ticks; recheck distance, capacity, room and loan on every batch.
        for(int i=0;i<5 && !s.fracture.isEmpty();i++){
            var pos=s.fracture.removeFirst();
            if(p.getEyePosition().distanceToSqr(pos.getCenter())<=100)batch.add(pos);
        }
        s.due=p.tickCount+2;
        GearMining.breakActive(p,c,batch,POWER);
    }
    static Map<String,Integer> refined(ServerPlayer p,MineManager.Chamber c,MiningRound r,Map<String,Integer> afterAllBonuses,long now){
        var s=session(p,c,r,false);
        if(s==null || s.refine==0 || p.tickCount>=s.refineEnd || !allowed(p,c,r,now))return null;
        return s.condensed?SanctuaryVariants.condense(afterAllBonuses,r.capacity()-r.used(),GemMastery.product(r.mine()),MiningConfig.prices()):
                GemMastery.refine(afterAllBonuses,r.capacity()-r.used(),GemMastery.product(r.mine()),MiningConfig.prices());
    }
    static void acceptedRefinement(ServerPlayer p,MiningRound r,BlockPos ore){
        var s=SESSIONS.get(p);
        if(s==null || !s.round.equals(r.id())||s.refine<=0)return;
        s.refine--;
        InfinityService.impact(p,r.id(),ore,REALITY);
    }
    static void acceptedOre(ServerPlayer p,MiningRound r,String id,BlockPos pos){
        var s=SESSIONS.get(p);
        long now=System.currentTimeMillis();
        var room=MineManager.chamber(p);
        if(s==null||room==null||s.generation!=room.cycle()||s.soul<=0||p.tickCount>=s.soulEnd||!s.round.equals(r.id())||!GemMastery.ore(id)
                || !allowed(p,room,r,now))return;
        String previous=s.previous;s.previous=id;
        if(previous.isEmpty()||previous.equals(id))return;
        var other=p.getUUID().equals(s.receiver)?p
                :p.serverLevel().getEntity(s.receiver) instanceof ServerPlayer player?player:null;
        if(s.directedSoul&&(other==null||other==p||!p.hasLineOfSight(other)))return;
        var mate=other==null?null:MineManager.chamber(other);
        if(mate==null || mate.x()!=s.room || p.distanceToSqr(other)>GemMastery.SOUL_RANGE*GemMastery.SOUL_RANGE)return;
        var otherRound=Profile.of(other).round();
        if(!otherRound.id().equals(s.receiverRound)||!allowed(other,mate,otherRound,now))return;
        var powers=mate.powers();
        int previousEnergy=powers.energy();
        // One alternation can restore two standard charges; no pulse or cue if energy did not rise.
        for(int charge=0;charge<2 && powers.recharge(now);charge++){}
        if(powers.energy()<=previousEnergy)return;
        s.soul--;
        PowerState.send(other,otherRound.id(),mate.powers());
        InfinityService.impact(p,r.id(),pos,SOUL);
        if(other!=p)InfinityService.impact(other,otherRound.id(),other.blockPosition(),SOUL);
    }
    private GemMasteryService(){}
}
