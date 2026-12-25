package br.com.mineflux.hub;

import br.com.mineflux.core.*;
import br.com.mineflux.player.Profile;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;

/** Per-player sandbox; does not write Profile, grant items, break world blocks, or call MineManager. */
final class ArenaTraining {
    private enum Mode { MINE, TOOL, CARD }
    private static final Map<UUID,State> sessions=new HashMap<>();
    private static final class State {
        Gear gear=Gear.INDUSTRIAL;
        int rank=1,card=-1;
        Mode mode=Mode.MINE;
        TrainingSession session=new TrainingSession(gear,rank,List.of(),42);
        long lastAction=Long.MIN_VALUE;
        void reset(){session=new TrainingSession(gear,rank,card<0?List.of():List.of(TrainingSession.CARDS.get(card)),42);}
    }
    static boolean maintenanceBusy(){return !sessions.isEmpty();}
    static void clear(ServerPlayer p){sessions.remove(p.getUUID());}
    private static boolean allowed(ServerPlayer p){
        return HubManager.inHub(p)&&p.isAlive()&&!p.isSpectator()
            &&NexusLayoutPolicy.usable(HubData.get(p.serverLevel()).version())
            &&TrainingArena.nearby(p.getX(),p.getY(),p.getZ())&&!Profile.of(p).round().active();
    }
    static void tick(ServerPlayer p){
        var state=sessions.get(p.getUUID());if(state==null)return;
        if(!allowed(p)){clear(p);return;}
        state.session.advance();
        if(p.tickCount%20==0)status(p,state);
    }
    private static State get(ServerPlayer p){return sessions.computeIfAbsent(p.getUUID(),id->new State());}
    static void control(ServerPlayer p,NexusStations.Station station){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!allowed(p)||!station.near(p.getX(),p.getY(),p.getZ()))return;
        var s=get(p);
        switch(TrainingArena.Control.values()[station.index()]){
            case GEAR -> {s.gear=Gear.values()[(s.gear.ordinal()+1)%Gear.values().length];s.reset();}
            case RANK -> {s.rank=s.rank%Gear.MAX_LEVEL+1;s.reset();}
            case CARD -> {s.card=(s.card+2)%(TrainingSession.CARDS.size()+1)-1;s.reset();}
            case MODE -> s.mode=Mode.values()[(s.mode.ordinal()+1)%Mode.values().length];
            case REFILL -> s.reset();
        }
        status(p,s);
    }
    static void target(ServerPlayer p,int index){
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(p))return;
        if(!allowed(p)||index<0||index>=TrainingSession.COUNT||
            p.getEyePosition().distanceToSqr(TrainingArena.x(index)+.5,TrainingArena.y(index)+.5,TrainingArena.Z+.5)>36)return;
        var s=get(p);long now=p.serverLevel().getGameTime();
        if(s.lastAction!=Long.MIN_VALUE&&now-s.lastAction<4)return;
        s.lastAction=now;
        var session=s.session;boolean[] before=new boolean[TrainingSession.COUNT];
        for(int i=0;i<before.length;i++)before[i]=session.ore(i)!=null;
        int n=switch(s.mode){
            case MINE -> session.mine(index);
            case TOOL -> session.activate(ActivePowers.Slot.TOOL,index);
            case CARD -> session.activate(ActivePowers.Slot.CARD,index);
        };
        if(n>0){
            p.swing(InteractionHand.MAIN_HAND,true);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.45f,1.3f);
            for(int i=0;i<before.length;i++)if(before[i]&&session.ore(i)==null)
                p.serverLevel().sendParticles(p,ParticleTypes.ELECTRIC_SPARK,false,TrainingArena.x(i)+.5,TrainingArena.y(i)+.5,TrainingArena.Z-.05,4,.2,.2,.1,.02);
            if(s.mode!=Mode.MINE)p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,TrainingArena.x(index)+.5,TrainingArena.y(index)+.5,TrainingArena.Z-.1,10,.3,.3,.2,.04);
        }else p.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(),SoundSource.PLAYERS,.25f,.6f);
        status(p,s);
    }
    private static void status(ServerPlayer p,State s){
        var session=s.session;
        var chosen=s.card<0?null:TrainingSession.CARDS.get(s.card);
        var card=chosen==null?Component.translatable("training.mineflux.no_card")
                :Component.literal(chosen.numeral+" ").append(Component.translatable("gui.mineflux.arcana.name."+chosen.id()));
        var slot=s.mode==Mode.CARD?ActivePowers.Slot.CARD:ActivePowers.Slot.TOOL;
        Component mode=Component.translatable("training.mineflux.mode."+s.mode.name().toLowerCase(Locale.ROOT));
        if(s.mode!=Mode.MINE)mode=mode.copy().append(" · ").append(Component.translatable(session.power(slot).nameKey())).append(" · ").append(Component.translatable("training.mineflux.ready."+session.readiness(slot).name().toLowerCase(Locale.ROOT)));
        p.displayClientMessage(Component.translatable("training.mineflux.arena_status",Component.translatable("item.mineflux."+s.gear.id),s.rank,card,mode,session.mined(),session.energy()),true);
    }
    private ArenaTraining(){}
}
