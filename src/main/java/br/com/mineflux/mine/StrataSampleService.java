package br.com.mineflux.mine;

import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.StrataSample;
import br.com.mineflux.player.Profile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Adesão e andamento no servidor; não toca na mochila, pagamento ou regras da mina. */
public final class StrataSampleService {
    private static final String KEY = "mineflux_strata_sample";

    private static CompoundTag persisted(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void write(ServerPlayer player, CompoundTag persisted, String roundId, int state) {
        var tag = new CompoundTag();
        tag.putString("round", roundId);
        tag.putInt("bands", state);
        persisted.put(KEY, tag);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Chame somente depois que MineManager abrir uma nova rodada válida. */
    public static void start(ServerPlayer player, MiningRound round, boolean selected) {
        var saved = persisted(player);
        if (selected && round.active() && round.mine() == MineLayout.Mine.IRON.ordinal()) {
            write(player, saved, round.id(), StrataSample.STARTED);
        } else if (saved.contains(KEY)) {
            saved.remove(KEY);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
        }
    }

    /** O selo acompanha exclusivamente o recibo/UUID a que foi atribuído. */
    public static int status(ServerPlayer player, MiningRound round) {
        if (!round.exists() || round.mine() != MineLayout.Mine.IRON.ordinal()) return StrataSample.NONE;
        var tag = persisted(player).getCompound(KEY);
        return StrataSample.read(round, tag.getString("round"), tag.getInt("bands"));
    }

    /** Executado após a coleta oficial, com o ID do BLOCO alvo, não o ID de uma recompensa. */
    public static void collect(ServerPlayer player, String roundId, BlockPos pos, int accepted,
                               boolean manual, String blockId) {
        if (!manual || accepted <= 0 || !StrataSample.isNativeOre(blockId)
                || !MineManager.inMines(player) || player.isCreative() || player.isSpectator()) return;
        var chamber = MineManager.chamber(player);
        if (chamber == null || chamber.mine() != MineLayout.Mine.IRON
                || !chamber.contains(player) || !chamber.mineable(pos)) return;
        var round = Profile.of(player).round();
        if (!round.active() || !round.id().equals(roundId)) return;
        int current = status(player, round);
        int next = StrataSample.collect(current, pos.getY(), true, accepted, true);
        if (next == current) return;
        write(player, persisted(player), roundId, next);
        player.displayClientMessage(Component.translatable(
                StrataSample.complete(next) ? "contract.mineflux.strata.seal" : "contract.mineflux.strata.progress",
                StrataSample.count(next)), true);
    }

    private StrataSampleService() {}
}
