package br.com.mineflux.trial.world;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Distinct from the Sanctuary and player progress. Cursor is diagnostic, never authority to overwrite. */
final class TrialJournal extends SavedData {
    enum Persisted {EMPTY,INCOMPLETE,COMPLETE,HELD}
    static final String NAME="mineflux_trial";
    static final int FORMAT=1;
    private Persisted state=Persisted.EMPTY;
    private String digest="";
    private int cursor;
    static TrialJournal get(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TrialJournal::new,TrialJournal::load),NAME);
    }
    private static TrialJournal load(CompoundTag t,HolderLookup.Provider registries){
        var j=new TrialJournal();
        var decoded=validate(t);
        if(decoded==null){j.state=Persisted.HELD;return j;}
        j.state=decoded.state();j.digest=decoded.digest();j.cursor=decoded.cursor();return j;
    }
    record Record(Persisted state,String digest,int cursor){}
    static Record validate(CompoundTag t){
        if(!t.contains("format",Tag.TAG_INT)||t.getInt("format")!=FORMAT||!t.contains("state",Tag.TAG_STRING)||
                !t.contains("digest",Tag.TAG_STRING)||!t.contains("cursor",Tag.TAG_INT))return null;
        Persisted state;
        try{state=Persisted.valueOf(t.getString("state"));}catch(IllegalArgumentException x){return null;}
        String digest=t.getString("digest");int cursor=t.getInt("cursor");
        if(state==Persisted.EMPTY||!digest.matches("[0-9a-f]{64}")||cursor<0||cursor>TrialPlan.EXPECTED_COUNT||
                state==Persisted.COMPLETE&&cursor!=TrialPlan.EXPECTED_COUNT)return null;
        return new Record(state,digest,cursor);
    }
    Persisted state(){return state;} String digest(){return digest;} int cursor(){return cursor;}
    void begin(String fingerprint){
        if(state!=Persisted.EMPTY)throw new IllegalStateException("trial reserved twice");
        digest=fingerprint;state=Persisted.INCOMPLETE;cursor=0;setDirty();
    }
    void progress(int n){
        if(state!=Persisted.INCOMPLETE||n<0||n>TrialPlan.EXPECTED_COUNT)throw new IllegalStateException("trial write outside reservation");
        cursor=n;setDirty();
    }
    void complete(){
        if(state!=Persisted.INCOMPLETE||cursor!=TrialPlan.EXPECTED_COUNT)throw new IllegalStateException("trial incomplete");
        state=Persisted.COMPLETE;setDirty();
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider registries){
        t.putInt("format",FORMAT);t.putString("state",state.name());t.putString("digest",digest);t.putInt("cursor",cursor);return t;
    }
}
