package br.com.mineflux.mine;

import br.com.mineflux.core.MindFlight;
import br.com.mineflux.core.SanctuaryVariants;
import br.com.mineflux.net.InfinityNet;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Um voo por jogador, com alvos exclusivamente escolhidos e revalidados pelo servidor. */
final class MindSwarm {
    private static final Map<ServerPlayer,MindSwarm> ACTIVE=new WeakHashMap<>();
    static boolean maintenanceBusy(net.minecraft.server.MinecraftServer server){return ACTIVE.keySet().stream().anyMatch(p->p.server==server);}
    private static final List<BlockPos> NEAR=offsets();
    private final String round;
    private final List<String> tools;
    private final int start,generation;
    private final net.minecraft.world.level.block.Block focus;
    private List<BlockPos> targets=List.of();
    private boolean survey;

    private static List<BlockPos> offsets(){
        var result=new ArrayList<BlockPos>();
        int r=MindFlight.RANGE;
        for(int x=-r;x<=r;x++)for(int y=-r;y<=r;y++)for(int z=-r;z<=r;z++)
            if(MindFlight.inReach(x,y,z))result.add(new BlockPos(x,y,z));
        result.sort(Comparator.comparingDouble(v->v.distSqr(BlockPos.ZERO)));
        return List.copyOf(result);
    }
    private MindSwarm(ServerPlayer p,int rank,net.minecraft.world.level.block.Block focus){
        this.focus=focus;
        this.generation=MineManager.chamber(p).cycle();
        var profile=Profile.of(p);
        tools=MindFlight.roster(profile.gear(),rank);
        round=profile.round().id();
        start=p.tickCount;
    }
    private static boolean exposed(ServerPlayer p,MineManager.Chamber c,BlockPos pos){
        if(!c.mineable(pos)||!GearMining.eligible(p,c,pos,null))return false;
        for(var face:Direction.values())if(p.serverLevel().isEmptyBlock(pos.relative(face)))return true;
        return false;
    }
    static void summon(ServerPlayer p,int rank){
        summonFocused(p,rank,null);
    }
    static void summonFocused(ServerPlayer p,int rank,net.minecraft.world.level.block.Block focus){
        var flight=new MindSwarm(p,rank,focus);
        ACTIVE.put(p,flight);
        flight.plan(p,MineManager.chamber(p));
    }
    static boolean summonSurvey(ServerPlayer p,int rank){
        var chamber=MineManager.chamber(p);
        if(chamber==null)return false;
        boolean any=NEAR.stream().map(p.blockPosition()::offset).anyMatch(pos->p.serverLevel().hasChunkAt(pos)
                &&GearMining.isOre(p,chamber,pos)&&exposed(p,chamber,pos));
        if(!any)return false;
        var flight=new MindSwarm(p,SanctuaryVariants.surveyRank(rank),null);flight.survey=true;ACTIVE.put(p,flight);
        flight.plan(p,chamber);return true;
    }
    private void plan(ServerPlayer p,MineManager.Chamber c){
        var found=new ArrayList<BlockPos>();
        for(var offset:NEAR){
            BlockPos pos=p.blockPosition().offset(offset);
            if(!c.mineable(pos)||!p.serverLevel().hasChunkAt(pos))continue;
            if((!survey||GearMining.isOre(p,c,pos)) && (focus==null||p.serverLevel().getBlockState(pos).is(focus)) && exposed(p,c,pos))found.add(pos);
            if(found.size()==tools.size())break;
        }
        targets=List.copyOf(found);
        PacketDistributor.sendToPlayer(p,new InfinityNet.Flight(round,tools,targets));
    }
    static void stop(ServerPlayer p){
        if(ACTIVE.remove(p)!=null && !p.hasDisconnected())
            PacketDistributor.sendToPlayer(p,new InfinityNet.Flight("",List.of(),List.of()));
    }
    static void tick(ServerPlayer p){
        var flight=ACTIVE.get(p);
        if(flight==null)return;
        var c=MineManager.chamber(p);
        var r=Profile.of(p).round();
        int age=p.tickCount-flight.start;
        long now=System.currentTimeMillis();
        if(!MineManager.inMines(p) || !r.active() || p.isRemoved() || age<0 || age>=MindFlight.PERIOD*(flight.focus==null&&!flight.survey?MindFlight.CYCLES:MindFlight.CYCLES/2) || c==null || !p.isAlive()
                || ((flight.focus!=null||flight.survey) && c.cycle()!=flight.generation) || !c.contains(p) || p.isCreative() || p.isSpectator() || !flight.round.equals(r.id())
                || !MineManager.validLoan(p,p.getMainHandItem()) || r.used()>=r.capacity() || now>=r.endsAt()
                || c.powers().aspect.suppressPower(now) || c.powers().aspect.suppressDerived(now) || c.powers().cosmic.blocked(now)){
            stop(p);
            return;
        }
        if(age>0 && age%MindFlight.PERIOD==0)flight.plan(p,c);
        if(age%MindFlight.PERIOD!=MindFlight.IMPACT)return;
        var hits=new ArrayList<BlockPos>();
        for(var target:flight.targets){
            var delta=target.subtract(p.blockPosition());
            if(c.mineable(target) && p.serverLevel().hasChunkAt(target) && MindFlight.inReach(delta.getX(),delta.getY(),delta.getZ()) && (!flight.survey||GearMining.isOre(p,c,target)) && (flight.focus==null||p.serverLevel().getBlockState(target).is(flight.focus)) && exposed(p,c,target))hits.add(target);
        }
        if(!hits.isEmpty())GearMining.breakActive(p,c,hits,br.com.mineflux.core.Infinity.MIND);
    }
}
