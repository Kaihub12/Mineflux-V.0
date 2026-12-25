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
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))return false;
        if(!HubManager.inHub(player)||!player.isAlive()||player.isSpectator()
                ||!s.near(player.getX(),player.getY(),player.getZ()))return false;
        if(!NexusLayoutPolicy.usable(HubData.get(player.serverLevel()).version()))return false;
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
                else message(player,"station.mineflux.arcana.detail",
                    Component.literal(card.numeral+" ").append(Component.translatable("gui.mineflux.arcana.name."+card.id())),
                    Component.translatable("gui.mineflux.arcana.rarity."+card.rarity),
                    Component.translatable("gui.mineflux.arcana.ability."+card.id()),album.owned(card),album.equipped(card));
            }
            case PORTAL -> portalInfo(player,profile,MineLayout.Mine.byId(s.index()));
            case TRAINING, TRAINING_CONTROL -> {return false;}
            case NAVIGATION -> PacketDistributor.sendToPlayer(player,new Network.OpenMenu(HubLayout.Role.GUIDE.ordinal()));
        }
        br.com.mineflux.registry.ServiceBlock.engage(player.serverLevel(),s.x(),s.y(),s.z());
        var sound=switch(s.kind()){
            case SELL -> SoundEvents.ITEM_PICKUP;
            case BAG -> SoundEvents.ARMOR_EQUIP_LEATHER.value();
            case RECEIPT,ALBUM,ARCANA -> SoundEvents.BOOK_PAGE_TURN;
            case BALANCE -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case WORKSHOP -> s.index()==0?SoundEvents.ANVIL_USE:SoundEvents.PISTON_EXTEND;
            case GEAR -> SoundEvents.ITEM_FRAME_ADD_ITEM;
            case NAVIGATION -> SoundEvents.LODESTONE_COMPASS_LOCK;
            case PORTAL -> SoundEvents.END_PORTAL_FRAME_FILL;
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        player.playNotifySound(sound,SoundSource.PLAYERS,s.kind()==NexusStations.Kind.WORKSHOP?.17F:.30F,1.12F);
        return true;
    }
    private static Component mineName(MineLayout.Mine mine){
        return Component.translatable("mine.mineflux."+mine.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static void portalInfo(ServerPlayer player,Profile profile,MineLayout.Mine mine){
        var access=MineAccessPlan.forMine(mine,profile.progression().level(),profile.unlocked(),
                profile.coins(),profile.round(),MiningConfig.unlockCost(mine));
        var name=mineName(mine);
        switch(access.status()){
            case PENDING_SALE -> message(player,"station.mineflux.portal.sell_first",name);
            case NEED_BOTH -> message(player,"station.mineflux.portal.need_both",name,access.requiredLevel(),access.coinsMissing());
            case NEED_LEVEL -> message(player,"station.mineflux.portal.level",name,access.requiredLevel());
            case NEED_COINS -> message(player,"station.mineflux.portal.need_coins",name,access.coinsMissing());
            case CAN_UNLOCK -> message(player,"station.mineflux.portal.locked",name,access.unlockCost());
            case READY -> message(player,"station.mineflux.portal.ready",name);
        }
    }

    /** Somente informação local ao clicar na runa; o lore das demais estações permanece. */
    static Component loreMessage(ServerPlayer player,NexusLore.Site site){
        if(!site.id().equals("market")&&!site.id().equals("portal"))
            return Component.translatable(site.key());
        var profile=Profile.of(player);
        var round=profile.round();
        if(site.id().equals("market")){
            return switch(NexusServiceAdvice.dock(round)){
                case FIRST_TRIP -> route("dock.first");
                case ROUND_ACTIVE -> route("busy");
                case SELL -> route("dock.sell",round.payout());
                case SOLD -> route("dock.sold");
                case NO_HAUL -> route("dock.empty");
            };
        }
        var plan=MineAccessPlan.of(profile.progression().level(),profile.unlocked(),profile.coins(),round,
                MiningConfig::unlockCost);
        var next=NexusServiceAdvice.gallery(round,plan);
        return switch(next.action()){
            case ROUND_ACTIVE -> route("busy");
            case SELL_FIRST -> route("gallery.sell");
            case CONSULT_PORTAL -> route("gallery.consult",mineName(next.recommended()));
            case CHOOSE_OPEN -> route("gallery.choose");
        };
    }

    private static Component route(String key,Object...args){
        return Component.translatable("lore.mineflux.wayfinding."+key,args);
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
