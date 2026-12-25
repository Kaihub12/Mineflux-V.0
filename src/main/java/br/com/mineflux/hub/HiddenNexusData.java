package br.com.mineflux.hub;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Descobertas individuais persistidas no mundo, sem alterar o formato dos perfis antigos. */
public final class HiddenNexusData extends SavedData {
    private final CompoundTag claims=new CompoundTag();
    private net.minecraft.server.MinecraftServer owner;
    public static HiddenNexusData get(ServerLevel level) {
        var data=level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HiddenNexusData::new,HiddenNexusData::load),"mineflux_hidden_nexus");
        if(data.owner!=null&&data.owner!=level.getServer())throw new IllegalStateException("SavedData owner changed");
        data.owner=level.getServer();return data;
    }
    private static HiddenNexusData load(CompoundTag tag,HolderLookup.Provider provider) {
        HiddenNexusData data=new HiddenNexusData();
        if(tag.contains("claims",CompoundTag.TAG_COMPOUND))data.claims.merge(tag.getCompound("claims"));
        return data;
    }
    public boolean claim(UUID player,int discovery) {
        if(owner==null||!br.com.mineflux.hub.LegacyMaintenanceFence.allows(owner))return false;
        String key=player.toString();int mask=claims.getInt(key),bit=1<<discovery;
        if((mask&bit)!=0)return false;
        claims.putInt(key,mask|bit);setDirty();return true;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        tag.put("claims",claims.copy());return tag;
    }
}
