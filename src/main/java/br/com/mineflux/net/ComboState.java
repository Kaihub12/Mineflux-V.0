package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.ClientHandlers;
import br.com.mineflux.core.MiningCombo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record ComboState(String round, int count, int charges, long expires) implements CustomPacketPayload {
    private static final Type<ComboState> TYPE = new Type<>(MineFlux.id("combo"));
    private static final StreamCodec<FriendlyByteBuf, ComboState> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUtf(p.round);
        buf.writeVarInt(p.count);
        buf.writeVarInt(p.charges);
        buf.writeVarLong(p.expires);
    }, buf -> new ComboState(buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public Type<ComboState> type() { return TYPE; }

    public static void send(ServerPlayer player, String round, MiningCombo combo) {
        PacketDistributor.sendToPlayer(player, new ComboState(round, combo.countAt(player.serverLevel().getGameTime()),
                combo.charges(), combo.expires()));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (p, ctx) -> ClientHandlers.combo(p));
    }
}
