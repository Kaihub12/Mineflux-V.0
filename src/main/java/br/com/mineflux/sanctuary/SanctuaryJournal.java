package br.com.mineflux.sanctuary;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** O cursor serve para diagnóstico/resume. O mundo é revalidado desde o início em cada processo. */
final class SanctuaryJournal extends SavedData {
    enum Persisted {EMPTY,INCOMPLETE,COMPLETE,HELD}
    static final String NAME="mineflux_sanctuary";
    static final int FORMAT=1;
    private Persisted state=Persisted.EMPTY;
    private String digest="";
    private int cursor;
    static SanctuaryJournal get(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SanctuaryJournal::new,SanctuaryJournal::load),NAME);
    }
    private static SanctuaryJournal load(CompoundTag tag,HolderLookup.Provider registries){
        var j=new SanctuaryJournal();
        if(!tag.contains("format",Tag.TAG_INT)||tag.getInt("format")!=FORMAT
                ||!tag.contains("state",Tag.TAG_STRING)||!tag.contains("digest",Tag.TAG_STRING)){
            j.state=Persisted.HELD;return j;
        }
        j.digest=tag.getString("digest");j.cursor=tag.getInt("cursor");
        try{j.state=Persisted.valueOf(tag.getString("state"));}
        catch(IllegalArgumentException e){j.state=Persisted.HELD;}
        if(j.state==Persisted.EMPTY||j.cursor<0)j.state=Persisted.HELD;
        return j;
    }
    Persisted state(){return state;}
    String digest(){return digest;}
    int cursor(){return cursor;}
    void begin(String fingerprint){if(state!=Persisted.EMPTY)throw new IllegalStateException();digest=fingerprint;state=Persisted.INCOMPLETE;cursor=0;setDirty();}
    void progress(int n){cursor=n;setDirty();}
    void complete(){state=Persisted.COMPLETE;setDirty();}
    void hold(){state=Persisted.HELD;setDirty();}
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.putInt("format",FORMAT);tag.putString("state",state.name());tag.putString("digest",digest);tag.putInt("cursor",cursor);return tag;
    }
}
