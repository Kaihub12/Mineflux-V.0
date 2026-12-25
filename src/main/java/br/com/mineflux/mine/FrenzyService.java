package br.com.mineflux.mine;

import br.com.mineflux.core.MiningFrenzy;
import br.com.mineflux.net.FrenzyState;
import br.com.mineflux.net.ProgressionService;
import br.com.mineflux.player.Profile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Estado salvo em NBT do jogador e separado por id de expedição. */
public final class FrenzyService {
    private static final String KEY="mineflux_frenzy";
    private static MiningFrenzy get(ServerPlayer player,String round){
        var tag=player.getPersistentData().getCompound(KEY);
        if(!tag.getString("round").equals(round))return new MiningFrenzy(round,0,0,0);
        return new MiningFrenzy(round,tag.getInt("charge"),tag.getLong("activeUntil"),tag.getLong("readyAt"));
    }
    private static void put(ServerPlayer player,MiningFrenzy state){
        var tag=new net.minecraft.nbt.CompoundTag();tag.putString("round",state.roundId());tag.putInt("charge",state.charge());
        tag.putLong("activeUntil",state.activeUntil());tag.putLong("readyAt",state.readyAt());
        player.getPersistentData().put(KEY,tag);
    }
    public static boolean active(ServerPlayer player){
        var round=Profile.of(player).round();return round.active()&&get(player,round.id()).active(player.serverLevel().getGameTime());
    }
    private static void sync(ServerPlayer player,MiningFrenzy state){
        PacketDistributor.sendToPlayer(player,new FrenzyState(state.roundId(),state.charge(),state.activeUntil(),state.readyAt()));
    }
    public static void begin(ServerPlayer player,String round){MiningFrenzy state=new MiningFrenzy(round,0,0,0);put(player,state);sync(player,state);}
    public static void collect(br.com.mineflux.mine.MiningResultEvent event){
        if(event.origin!=MiningResultEvent.Origin.MANUAL||event.accepted<=0)return;
        var player=event.miner;var profile=Profile.of(player);var chamber=MineManager.chamber(player);
        if(chamber==null||!profile.round().active()||!profile.round().id().equals(event.roundId))return;
        int combo=chamber.combo().countAt(player.serverLevel().getGameTime());
        int rank=profile.progression().upgradeLevel("mining_frenzy");
        var next=get(player,event.roundId).charge(MiningFrenzy.gainForManualHit(combo,rank));put(player,next);sync(player,next);
    }
    public static boolean activate(ServerPlayer player,String roundId){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return false;
        if(!MineManager.inMines(player)||!player.isAlive()||player.isCreative()||player.isSpectator())return false;
        var profile=Profile.of(player);var chamber=MineManager.chamber(player);
        if(!profile.round().active()||!profile.round().id().equals(roundId)||System.currentTimeMillis()>=profile.round().endsAt()
                ||chamber==null||!chamber.contains(player))return false;
        if(!MineManager.validLoan(player,player.getMainHandItem())){
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.mineflux.power_needs_tool"),true);return false;
        }
        long now=player.serverLevel().getGameTime();var state=get(player,roundId);int rank=profile.progression().upgradeLevel("mining_frenzy");
        if(!state.ready(now)){
            long wait=Math.max(0,state.readyAt()-now);
            if(state.charge()<MiningFrenzy.MAX_CHARGE)player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("msg.mineflux.frenzy_charge",state.charge()),true);
            else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.mineflux.frenzy_cooldown",(wait+19)/20),true);
            return false;
        }
        var next=state.activate(now,rank);put(player,next);sync(player,next);
        player.serverLevel().sendParticles(player,ParticleTypes.ELECTRIC_SPARK,false,
                player.getX(),player.getY()+1,player.getZ(),48,.65,.8,.65,.16);
        player.serverLevel().sendParticles(player,ParticleTypes.END_ROD,false,
                player.getX(),player.getY()+1,player.getZ(),22,.45,.6,.45,.08);
        player.playNotifySound(SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.9F,1.4F);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.mineflux.frenzy_active"),true);
        return true;
    }
    public static void tick(ServerPlayer player){
        var profile=Profile.of(player);
        if(!profile.round().active())return;
        var tag=player.getPersistentData().getCompound(KEY);
        if(!tag.getString("round").equals(profile.round().id()))begin(player,profile.round().id());
    }
    private FrenzyService(){}
}
