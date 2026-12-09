package br.com.mineflux.net;

import br.com.mineflux.MineFlux;
import br.com.mineflux.mine.MiningResultEvent;
import br.com.mineflux.client.ImpactEffects;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record MiningFeedback(BlockPos pos, ResourceLocation resource, int quantity, boolean rare, boolean derived)
        implements CustomPacketPayload {
    private static final Type<MiningFeedback> TYPE = new Type<>(MineFlux.id("mining_feedback"));
    private static final StreamCodec<FriendlyByteBuf, MiningFeedback> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeResourceLocation(p.resource);
        buf.writeVarInt(p.quantity);
        buf.writeBoolean(p.rare);
        buf.writeBoolean(p.derived);
    }, buf -> new MiningFeedback(buf.readBlockPos(), buf.readResourceLocation(), buf.readVarInt(),
            buf.readBoolean(), buf.readBoolean()));
    private static final WeakHashMap<ServerPlayer, long[]> NEXT = new WeakHashMap<>();

    public Type<MiningFeedback> type() { return TYPE; }

    public static void send(MiningResultEvent event) {
        var player = event.miner;
        if (!player.position().closerThan(event.position.getCenter(), 16)) return;
        boolean derived = event.origin == MiningResultEvent.Origin.DERIVED;
        int lane = event.rare ? 2 : derived ? 1 : 0;
        long now = player.tickCount;
        long[] next = NEXT.computeIfAbsent(player, key -> new long[3]);
        if (now < next[lane]) return;
        next[lane] = now + (derived || event.rare ? 8 : 3);
        PacketDistributor.sendToPlayer(player, new MiningFeedback(event.position, event.resource,
                event.accepted, event.rare, derived));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, CODEC, (p, ctx) -> ImpactEffects.show(p));
    }
}
