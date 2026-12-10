package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.client.ClientHandlers;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ActivePowers;
import br.com.mineflux.core.ActivePowers.Slot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record PowerState(String round, ActivePower tool, ActivePower card, int energy,
                         long toolReadyAt, long cardReadyAt, int toolCost, int cardCost) implements CustomPacketPayload {
    private static final Type<PowerState> TYPE = new Type<>(MineFlux.id("power_state"));
    private static final StreamCodec<FriendlyByteBuf, PowerState> CODEC = StreamCodec.of((buf, state) -> {
        buf.writeUtf(state.round, 36);
        buf.writeEnum(state.tool);
        buf.writeEnum(state.card);
        buf.writeVarInt(state.energy);
        buf.writeVarLong(state.toolReadyAt);
        buf.writeVarLong(state.cardReadyAt);
        buf.writeVarInt(state.toolCost);
        buf.writeVarInt(state.cardCost);
    }, buf -> new PowerState(buf.readUtf(36), buf.readEnum(ActivePower.class), buf.readEnum(ActivePower.class),
            buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt()));

    public Type<PowerState> type() { return TYPE; }

    public static void send(ServerPlayer player, String round, ActivePowers powers) {
        PacketDistributor.sendToPlayer(player, new PowerState(round, powers.tool, powers.card, powers.energy(),
                powers.readyAt(Slot.TOOL), powers.readyAt(Slot.CARD), powers.cost(powers.tool,System.currentTimeMillis()), powers.cost(powers.card,System.currentTimeMillis())));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (state, ctx) -> ClientHandlers.powers(state));
    }
}
