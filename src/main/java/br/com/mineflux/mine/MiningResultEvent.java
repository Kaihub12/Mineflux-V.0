package br.com.mineflux.mine;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.Event;

/** Notificação no servidor após gravar a coleta. A quantidade já respeita o espaço livre. */
public final class MiningResultEvent extends Event {
    public enum Origin { MANUAL, DERIVED }
    public final net.minecraft.server.level.ServerPlayer miner;
    public final net.minecraft.resources.ResourceLocation resource;
    public final boolean rare;
    public final UUID player;
    public final String roundId;
    public final BlockPos position;
    public final int accepted;
    public final Origin origin;

    MiningResultEvent(net.minecraft.server.level.ServerPlayer miner, String roundId, BlockPos position, int accepted, Origin origin, String resource, boolean rare) {
        this.player = miner.getUUID();
        this.miner = miner;
        this.resource = net.minecraft.resources.ResourceLocation.parse(resource);
        this.rare = rare;
        this.roundId = roundId;
        this.position = position.immutable();
        this.accepted = accepted;
        this.origin = origin;
    }
}
