package br.com.mineflux.hub;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Estado do mapa salvo no mundo. generation muda a cada construção. */
public class HubData extends SavedData {
    private int version;
    private int generation;

    public static HubData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HubData::new, HubData::load), "mineflux_hub");
    }

    private static HubData load(CompoundTag tag, HolderLookup.Provider registries) {
        HubData data = new HubData();
        data.version = tag.getInt("version");
        data.generation = tag.getInt("generation");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("version", version);
        tag.putInt("generation", generation);
        return tag;
    }

    public int version() { return version; }

    public int generation() { return generation; }

    void markBuilt(int newVersion) {
        version = newVersion;
        generation++;
        setDirty();
    }
}
