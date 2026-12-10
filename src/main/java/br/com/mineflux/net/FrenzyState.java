package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.ClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Estado visual sincronizado da carga, ativação e recarga da expedição. */
public record FrenzyState(String round,int charge,long activeUntil,long readyAt) implements CustomPacketPayload {
    private static final Type<FrenzyState> TYPE=new Type<>(MineFlux.id("frenzy"));
    private static final StreamCodec<FriendlyByteBuf,FrenzyState> CODEC=StreamCodec.of((buf,p)->{
        buf.writeUtf(p.round(),36);buf.writeVarInt(p.charge());buf.writeVarLong(p.activeUntil());buf.writeVarLong(p.readyAt());
    },buf->new FrenzyState(buf.readUtf(36),buf.readVarInt(),buf.readVarLong(),buf.readVarLong()));
    @Override public Type<FrenzyState> type(){return TYPE;}
    static void register(PayloadRegistrar registrar){registrar.playToClient(TYPE,CODEC,(p,ctx)->ClientHandlers.frenzy(p));}
}
