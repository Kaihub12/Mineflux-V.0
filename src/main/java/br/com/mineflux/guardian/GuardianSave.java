package br.com.mineflux.guardian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Guardian seals are monotonic per-player proof bits, never resources. Only the
 * authoritative encounter service calls award after a verified physical victory.
 * No query mutates player NBT, no partial/unknown schema is silently repaired.
 * Calls that award seals run on the server thread, not a network or IO worker.
 */
public final class GuardianSave {
    public static final String ROOT=Player.PERSISTED_NBT_TAG;
    public static final String KEY="mineflux_guardian_v1";
    private static final int VERSION=1, MASK=63;

    public static boolean supported(CompoundTag root) {
        if(root==null)return false;
        if(!root.contains(ROOT))return true;
        if(!root.contains(ROOT,Tag.TAG_COMPOUND))return false;
        var keep=root.getCompound(ROOT);
        if(!keep.contains(KEY))return true;
        if(!keep.contains(KEY,Tag.TAG_COMPOUND))return false;
        var data=keep.getCompound(KEY);
        if(!data.contains("version",Tag.TAG_INT)||data.getInt("version")!=VERSION
                ||!data.contains("seals",Tag.TAG_INT))return false;
        int seals=data.getInt("seals");
        return seals>=0&&(seals&~MASK)==0;
    }

    public static int seals(CompoundTag root) {
        return supported(root)?root.getCompound(ROOT).getCompound(KEY).getInt("seals"):0;
    }

    /** True only for the first valid award of a single gem. */
    public static boolean award(CompoundTag root,int gemBit) {
        if(gemBit<1||gemBit>32||Integer.bitCount(gemBit)!=1||!supported(root))return false;
        int before=seals(root);
        if((before&gemBit)!=0)return false;
        var keep=root.getCompound(ROOT);
        var data=keep.getCompound(KEY);
        data.putInt("version",VERSION);
        data.putInt("seals",before|gemBit);
        // Preserve all opaque fields and the rest of PlayerPersisted.
        keep.put(KEY,data);
        root.put(ROOT,keep);
        return true;
    }

    private GuardianSave(){}
}
