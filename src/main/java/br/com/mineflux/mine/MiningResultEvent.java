package br.com.mineflux.mine;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.Event;

/** Notificação no servidor após gravar a coleta. A quantidade já respeita o espaço livre. */
public final class MiningResultEvent extends Event {
    public enum Origin { MANUAL, DERIVED }
    public final UUID player;
    public final String roundId;
    public final BlockPos position;
    public final int accepted;
    public final Origin origin;

    MiningResultEvent(UUID player, String roundId, BlockPos position, int accepted, Origin origin) {
        this.player = player;
        this.roundId = roundId;
        this.position = position.immutable();
        this.accepted = accepted;
        this.origin = origin;
    }
}
