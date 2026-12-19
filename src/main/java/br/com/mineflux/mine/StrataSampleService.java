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

    static void announceStart(ServerPlayer player, MiningRound round) {
        var band = StrataSample.nextMissingBand(status(player, round));
        if (band != null) player.displayClientMessage(
                Component.translatable("contract.mineflux.strata.started", band.minY(), band.maxY()), true);
    }

    /** Executado após a coleta oficial. Devolve só transições efetivas para compor um único aviso. */
    static int collect(ServerPlayer player, String roundId, BlockPos pos, int accepted,
                               boolean manual, String blockId) {
        if (!manual || accepted <= 0 || !StrataSample.isNativeOre(blockId)
                || !MineManager.inMines(player) || player.isCreative() || player.isSpectator()) return StrataSample.NONE;
        var chamber = MineManager.chamber(player);
        if (chamber == null || chamber.mine() != MineLayout.Mine.IRON
                || !chamber.contains(player) || !chamber.mineable(pos)) return StrataSample.NONE;
        var round = Profile.of(player).round();
        if (!round.active() || !round.id().equals(roundId)) return StrataSample.NONE;
        int current = status(player, round);
        int next = StrataSample.collect(current, pos.getY(), true, accepted, true);
        if (next == current) return StrataSample.NONE;
        write(player, persisted(player), roundId, next);
        return next;
    }

    static Component progressNotice(int next) {
        if (StrataSample.complete(next)) return Component.translatable("contract.mineflux.strata.sealed");
        var band = StrataSample.nextMissingBand(next);
        return Component.translatable("contract.mineflux.strata.next", StrataSample.count(next), band.minY(), band.maxY());
    }

    static Component shortNotice(int next) {
        return StrataSample.complete(next) ? Component.translatable("contract.mineflux.strata.seal")
                : Component.translatable("contract.mineflux.strata.progress", StrataSample.count(next));
    }

    private StrataSampleService() {}
}
