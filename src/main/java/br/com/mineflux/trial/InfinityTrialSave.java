package br.com.mineflux.trial;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Permanent route proofs of the expanded Infinity Trial.
 * Independent from InfinityService's original mine trial, prestige, selection and
 * inventory, and from GuardianSave/SanctuarySave. No transfer or currency reward.
 *
 * Read helpers never write. Unknown/malformed data fails closed without repair.
 * Only the authoritative server encounter calls award after verified success.
 */
public final class InfinityTrialSave {
    public static final String ROOT = Player.PERSISTED_NBT_TAG;
    public static final String KEY = "mineflux_trial_v1";
    public static final int ROUTE_A = 1, ROUTE_B = 2, MASK = ROUTE_A | ROUTE_B;
    private static final int VERSION = 1;

    public static boolean supported(CompoundTag root) {
        if (root == null) return false;
        if (!root.contains(ROOT)) return true;
        if (!root.contains(ROOT, Tag.TAG_COMPOUND)) return false;
        var keep = root.getCompound(ROOT);
        if (!keep.contains(KEY)) return true;
        if (!keep.contains(KEY, Tag.TAG_COMPOUND)) return false;
        var data = keep.getCompound(KEY);
        if (!data.contains("version", Tag.TAG_INT) || data.getInt("version") != VERSION
                || !data.contains("routes", Tag.TAG_INT)) return false;
        int mask = data.getInt("routes");
        return mask >= 0 && (mask & ~MASK) == 0;
    }

    public static int routes(CompoundTag root) {
        if (!supported(root)) return 0;
        return root.getCompound(ROOT).getCompound(KEY).getInt("routes");
    }

    /** Returns true only when a single new route proof is written. Replay is a no-op. */
    public static boolean award(CompoundTag root, int routeBit) {
        if ((routeBit != ROUTE_A && routeBit != ROUTE_B) || !supported(root)) return false;
        int before = routes(root);
        if ((before & routeBit) != 0) return false;
        // Construct replacement before a single write. Preserve all legacy and
        // opaque tags, including future additive fields within the known schema.
        var keep = root.getCompound(ROOT).copy();
        var data = keep.getCompound(KEY).copy();
        data.putInt("version", VERSION);
        data.putInt("routes", before | routeBit);
        keep.put(KEY, data);
        root.put(ROOT, keep);
        return true;
    }

    private InfinityTrialSave() {}
}
