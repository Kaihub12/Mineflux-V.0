package br.com.mineflux.mine;

import br.com.mineflux.core.Resonance;
import br.com.mineflux.core.FirstPulse;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.net.InfinityNet.Mark;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Um alvo por jogador. Não grava blocos auxiliares no mapa ou no save. */
final class ResonanceService {
    static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return states.keySet().stream().anyMatch(p->p.server==server);}
    private static final Map<ServerPlayer,State> states=new WeakHashMap<>();
    private static final class State {
        final String round;
        final ArrayDeque<BlockPos> pending=new ArrayDeque<>();
        final FirstPulse discovery=new FirstPulse();
        boolean guided;
        Mark mark;
        Resonance active;
        int until,ready,next,notice;
        boolean hinted;
        State(String round){this.round=round;}
        void phase(ServerPlayer p,int phase){
            PacketDistributor.sendToPlayer(p,new Mark(round,mark.pos(),mark.face(),mark.kind(),phase));
            if(phase!=1)mark=null;
        }
    }
    private static boolean valid(ServerPlayer p,MineManager.Chamber c){
        var r=Profile.of(p).round();
        long now=System.currentTimeMillis();
        return c!=null && p.isAlive() && !p.isCreative() && !p.isSpectator() && MineManager.inMines(p)
                && c.contains(p) && r.active() && now<r.endsAt() && r.used()<r.capacity()
                && MineManager.validLoan(p,p.getMainHandItem()) && !c.powers().cosmic.blocked(now)
                && !c.powers().aspect.suppressDerived(now) && !c.powers().aspect.suppressExpansion(now)
                && !c.powers().aspect.suppressPower(now);
    }
    static void manual(ServerPlayer p,MineManager.Chamber c,BlockPos origin,String material){
        if(!valid(p,c))return;
        var profile=Profile.of(p);
        String id=profile.round().id();
        var s=states.compute(p,(key,old)->old!=null&&old.round.equals(id)?old:new State(id));
        int tick=p.tickCount;
        if(s.mark!=null){
            if(tick>=s.until || !s.mark.pos().equals(origin))return;
            var kind=s.mark.kind();
            var inward=s.mark.face().getOpposite();
            var up=inward.getAxis().isVertical()?Direction.NORTH:Direction.UP;
            var right=inward.getAxis().isVertical()?Direction.EAST:inward.getClockWise();
            for(var point:kind.pattern()){
                var pos=origin.relative(right,point.x()).relative(up,point.y()).relative(inward,point.z());
                if(c.mineable(pos))s.pending.add(pos);
            }
            if(s.guided)s.discovery.completed();
            s.active=kind;
            s.next=tick+2;
            s.ready=tick+Resonance.REST;
            s.phase(p,2);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.PLAYERS,.85f,.74f);
            p.displayClientMessage(s.guided?Component.translatable("firstcrystal.mineflux.found"):
                    Component.translatable("resonance.mineflux.release",Component.translatable(kind.key())),true);
            return;
        }
        int level=profile.progression().level();
        boolean busy=c.vein()!=null && c.vein().phase()==FerroUnstableVein.Phase.STABILIZING;
        var action=s.discovery.collect(level,c.vein()!=null,busy,p.isShiftKeyDown());
        if(action==FirstPulse.Action.NONE){
            if(level<FirstPulse.BASIC)return;
            if(!s.hinted){
                s.hinted=true;
                p.displayClientMessage(Component.translatable(level<FirstPulse.PAIRS?"firstcrystal.mineflux.basic":"resonance.mineflux.hint"),true);
            }
            return;
        }
        if(tick<s.ready){
            if(tick>=s.notice){
                s.notice=tick+20;
                p.displayClientMessage(Component.translatable("resonance.mineflux.wait",(s.ready-tick+19)/20),true);
            }
            return;
        }
        if(!s.pending.isEmpty())return;
        s.hinted=true;
        boolean ore=material.endsWith("_ore")||material.equals("ancient_debris");
        boolean guided=action==FirstPulse.Action.DISCOVER;
        var kind=action==FirstPulse.Action.COMBINE?Resonance.choose(c.gear(),profile.gear(),ore):Resonance.PULSE;
        var eye=p.getEyePosition();
        // Prefere a parede no prolongamento da mira. A expansão passiva já ocorreu.
        var targets=new ArrayList<BlockPos>();
        for(var b:BlockPos.betweenClosed(origin.offset(-2,-2,-2),origin.offset(2,2,2))){
            if(b.equals(origin)||origin.distManhattan(b)>2 || !c.mineable(b))continue;
            if(Vec3.atCenterOf(b).distanceTo(eye)>p.blockInteractionRange()+.35)continue;
            targets.add(b.immutable());
        }
        var aim=Vec3.atCenterOf(origin).add(p.getLookAngle());
        targets.sort(Comparator.comparingDouble(b->Vec3.atCenterOf(b).distanceToSqr(aim)));
        for(var b:targets){
            if(!GearMining.eligible(p,c,b,null))continue;
            var hit=p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye,Vec3.atCenterOf(b),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK || !hit.getBlockPos().equals(b))continue;
            s.guided=guided;
            if(guided)s.discovery.marked();
            s.mark=new Mark(id,b,hit.getDirection(),kind,1);
            s.until=tick+Resonance.WINDOW;
            s.phase(p,1);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.75f,1.65f);
            p.displayClientMessage(guided?Component.translatable("firstcrystal.mineflux.target"):
                    Component.translatable("resonance.mineflux.arm",Component.translatable(kind.key())),true);
            return;
        }
        if(!guided)p.displayClientMessage(Component.translatable("resonance.mineflux.empty"),true);
    }
    static void tick(ServerPlayer p){
        var s=states.get(p);
        if(s==null)return;
        var c=MineManager.chamber(p);
        if(!s.round.equals(Profile.of(p).round().id()) || !p.isAlive() || !MineManager.inMines(p) || c==null){
            if(s.mark!=null)s.phase(p,0);
            states.remove(p);return;
        }
        if(s.mark==null && s.pending.isEmpty())return;
        if(!valid(p,c)){
            if(s.mark!=null)s.phase(p,0);
            s.pending.clear();return;
        }
        if(s.mark!=null && (p.tickCount>=s.until || !GearMining.eligible(p,c,s.mark.pos(),null)))s.phase(p,0);
        if(s.pending.isEmpty() || p.tickCount<s.next)return;
        s.next=p.tickCount+2;
        List<BlockPos> batch=new ArrayList<>();
        while(!s.pending.isEmpty() && batch.size()<4){
            var b=s.pending.removeFirst();
            if(b.getX()==p.getBlockX() && b.getZ()==p.getBlockZ() && b.getY()<p.getBlockY())continue;
            if(GearMining.eligible(p,c,b,null))batch.add(b);
        }
        if(!batch.isEmpty()){
            GearMining.breakActive(p,c,batch,0,b->PacketDistributor.sendToPlayer(p,
                    new Mark(s.round,b,Direction.UP,s.active,3)));
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.38f,1.62f-s.pending.size()*.035f);
        }
    }
    private ResonanceService(){}
}
