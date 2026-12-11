package br.com.mineflux.hub;

import br.com.mineflux.core.*;
import br.com.mineflux.mine.*;
import br.com.mineflux.net.*;
import br.com.mineflux.player.Profile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Só consulta o perfil ou abre serviços existentes. Nenhuma compra implícita ao clicar. */
final class NexusInteractions {
    static boolean use(ServerPlayer player,NexusStations.Station s){
        if(!HubManager.inHub(player)||!player.isAlive()||player.isSpectator()
                ||!s.near(player.getX(),player.getY(),player.getZ()))return false;
        if(HubData.get(player.serverLevel()).version()!=HubLayout.VERSION)return false;
        var profile=Profile.of(player);
        if(profile.round().active())return false;
        switch(s.kind()){
            case SELL, BAG, RECEIPT, BALANCE -> {Profile.sync(player);MineManager.show(player,false);focus(player,s);}
            case ALBUM -> Curator.show(player,true);
            case TALENTS -> ProgressionService.show(player,true);
            case WORKSHOP -> {Workshop.show(player,true);focus(player,s);}
            case GEAR -> {
                var gear=Gear.values()[s.index()];
                message(player,"station.mineflux.gear.detail",Component.translatable("item.mineflux."+gear.id),
                    profile.gear().level(gear),Gear.MAX_LEVEL,Economy.abbreviated(gear.price));
                Workshop.show(player,true);focus(player,s);
            }
            case ARCANA -> {
                var card=FluxCard.values()[s.index()];var album=profile.cards();
                if(player.isShiftKeyDown()){Curator.show(player,true);focus(player,s);}
                else message(player,"station.mineflux.arcana.detail",card.numeral+" "+card.title,FluxCard.RARITIES[card.rarity],
                    card.ability,album.owned(card),album.equipped(card));
            }
            case PORTAL -> {
                var mine=MineLayout.Mine.byId(s.index());
                var name=Component.translatable("mine.mineflux."+mine.name().toLowerCase(java.util.Locale.ROOT));
                int required=ProgressionCatalog.requiredLevelMine(mine.ordinal());
                if(profile.progression().level()<required)message(player,"station.mineflux.portal.level",name,required);
                else if(!MiningConfig.unlocked(mine,profile.unlocked()))
                    message(player,"station.mineflux.portal.locked",name,Economy.abbreviated(MiningConfig.unlockCost(mine)));
                else message(player,"station.mineflux.portal.ready",name);
            }
            case TRAINING -> focus(player,s);
            case TRAINING_CONTROL -> ArenaTraining.control(player,s);
            case NAVIGATION -> PacketDistributor.sendToPlayer(player,new Network.OpenMenu(HubLayout.Role.GUIDE.ordinal()));
        }
        player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(),SoundSource.PLAYERS,.25F,1.15F);
        return true;
    }
    private static void focus(ServerPlayer p,NexusStations.Station s){
        PacketDistributor.sendToPlayer(p,new Network.StationFocus(NexusStations.ALL.indexOf(s)));
    }
    static NexusStations.Station frame(net.minecraft.world.entity.decoration.ItemFrame frame){
        for(var a:NexusMaintenance.ANCHORS)if(a.kind()==NexusMaintenance.Kind.GEAR&&frame.getTags().contains(a.tag()))return NexusStations.gear(a.index());
        return null;
    }
    private static void message(ServerPlayer p,String key,Object... args){p.displayClientMessage(Component.translatable(key,args),true);}
    private NexusInteractions(){}
}
