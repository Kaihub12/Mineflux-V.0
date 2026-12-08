package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.CardScreen;
import br.com.mineflux.core.*;
import br.com.mineflux.player.Profile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Curator {
    public record View(CardAlbum album,long coins,boolean open,List<String> reveal,int maxSlots,int maxRarity) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(MineFlux.id("album"));
        static final Codec<View> CODEC=RecordCodecBuilder.create(i->i.group(
                Profile.CARDS.fieldOf("album").forGetter(View::album),Codec.LONG.fieldOf("coins").forGetter(View::coins),
                Codec.BOOL.fieldOf("open").forGetter(View::open),Codec.STRING.listOf().fieldOf("reveal").forGetter(View::reveal),
                Codec.intRange(3,12).fieldOf("maxSlots").forGetter(View::maxSlots),Codec.intRange(0,6).fieldOf("maxRarity").forGetter(View::maxRarity)
        ).apply(i,View::new));
        public Type<View> type(){return TYPE;}
    }
    public record Request(int action,int card,long revision) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(MineFlux.id("album_action"));
        static final Codec<Request> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.intRange(0,CardAlbum.Action.values().length-1).fieldOf("action").forGetter(Request::action),
                Codec.intRange(0,FluxCard.values().length-1).fieldOf("card").forGetter(Request::card),
                Codec.LONG.fieldOf("revision").forGetter(Request::revision)).apply(i,Request::new));
        public Type<Request> type(){return TYPE;}
    }
    public static void show(ServerPlayer p,boolean open,List<String> revealed) {
        Profile profile=Profile.of(p);
        PacketDistributor.sendToPlayer(p,new View(profile.cards(),profile.coins(),open,revealed,
                ProgressionService.maximumCardSlots(profile.progression()),ProgressionService.maximumCardRarity(profile.progression().level())));
    }
    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(View.TYPE,ByteBufCodecs.fromCodec(View.CODEC),(v,ctx)->CardScreen.receive(v));
        registrar.playToServer(Request.TYPE,ByteBufCodecs.fromCodec(Request.CODEC),(r,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                    || !ServerActions.near(p,HubLayout.Role.CURATOR)) return;
            Profile profile=Profile.of(p);
            if(profile.round().active()) return;
            var change=profile.cards().change(CardAlbum.Action.values()[r.action()],FluxCard.values()[r.card()],
                    profile.coins(),r.revision(),p.getRandom()::nextInt,
                    ProgressionService.maximumCardSlots(profile.progression()),
                    ProgressionService.maximumCardRarity(profile.progression().level()));
            if(change.album()!=profile.cards()) Profile.save(p,profile.withCards(change.album(),change.cost()));
            show(p,false,change.revealed());
        });
    }
    private Curator() {}
}
