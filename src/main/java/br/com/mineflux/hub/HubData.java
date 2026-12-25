package br.com.mineflux.hub;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Estado do mapa salvo no mundo. generation muda a cada construção. */
public class HubData extends SavedData {
    private net.minecraft.server.MinecraftServer owner;
    private int version;
    private int generation;
    private boolean gearDisplaysMounted;
    private boolean portalDisplaysMounted;

    public static HubData get(ServerLevel level) {
        var data=level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HubData::new, HubData::load), "mineflux_hub");
        if(data.owner!=null&&data.owner!=level.getServer())throw new IllegalStateException("SavedData owner changed");
        data.owner=level.getServer();return data;
    }

    private static HubData load(CompoundTag tag, HolderLookup.Provider registries) {
        HubData data = new HubData();
        data.version = tag.getInt("version");
        data.generation = tag.getInt("generation");
        data.gearDisplaysMounted = tag.getBoolean("gearDisplaysMounted");
        data.portalDisplaysMounted = tag.getBoolean("portalDisplaysMounted");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("version", version);
        tag.putInt("generation", generation);
        tag.putBoolean("gearDisplaysMounted", gearDisplaysMounted);
        tag.putBoolean("portalDisplaysMounted", portalDisplaysMounted);
        return tag;
    }

    public int version() { return version; }

    public int generation() { return generation; }

    boolean gearDisplaysMounted() { return gearDisplaysMounted; }
    void markGearDisplaysMounted() {
        if(owner==null)throw new IllegalStateException("HubData has no server owner");
        LegacyMaintenanceFence.requireOpen(owner);
        gearDisplaysMounted = true;
        setDirty();
    }

    boolean portalDisplaysMounted() { return portalDisplaysMounted; }
    void markPortalDisplaysMounted() {
        if(owner==null)throw new IllegalStateException("HubData has no server owner");
        LegacyMaintenanceFence.requireOpen(owner);
        portalDisplaysMounted = true;
        setDirty();
    }

    void markBuilt(int newVersion) {
        if(owner==null)throw new IllegalStateException("HubData has no server owner");
        LegacyMaintenanceFence.requireOpen(owner);
        gearDisplaysMounted = false;
        portalDisplaysMounted = false;
        version = newVersion;
        generation++;
        setDirty();
    }
}
