package br.com.mineflux.hub;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Descobertas individuais persistidas no mundo, sem alterar o formato dos perfis antigos. */
public final class HiddenNexusData extends SavedData {
    private final CompoundTag claims=new CompoundTag();
    public static HiddenNexusData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HiddenNexusData::new,HiddenNexusData::load),"mineflux_hidden_nexus");
    }
    /** Bounded read-only exact raw legacy NBT. Unknown or missing source remains HOLD. */
    public static br.com.mineflux.core.world.DiscoveryMigrationLedger.Source readVerifiedLegacy(java.nio.file.Path file){
        var hold=br.com.mineflux.core.world.DiscoveryMigrationLedger.hold();
        try{
            for(var p=file.toAbsolutePath().normalize();p!=null;p=p.getParent())if(java.nio.file.Files.isSymbolicLink(p))return hold;
            if(!java.nio.file.Files.isRegularFile(file,java.nio.file.LinkOption.NOFOLLOW_LINKS)||java.nio.file.Files.size(file)>8_388_608L)return hold;
            byte[] bytes;
            try(var in=java.nio.file.Files.newInputStream(file,java.nio.file.LinkOption.NOFOLLOW_LINKS)){bytes=in.readNBytes(8_388_609);}
            if(bytes.length>8_388_608)return hold;
            var root=net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes),net.minecraft.nbt.NbtAccounter.create(16_777_216));
            if(!root.contains("data",CompoundTag.TAG_COMPOUND))return hold;
            var data=root.getCompound("data");
            if(!data.contains("claims",CompoundTag.TAG_COMPOUND))return hold;
            var claims=data.getCompound("claims");
            if(claims.getAllKeys().size()>br.com.mineflux.core.world.DiscoveryMigrationLedger.MAX_ACCOUNTS)return hold;
            var masks=new java.util.HashMap<UUID,Integer>();
            for(String key:claims.getAllKeys()){
                UUID uuid=UUID.fromString(key);
                if(!uuid.toString().equals(key)||!claims.contains(key,net.minecraft.nbt.Tag.TAG_INT))return hold;
                int mask=claims.getInt(key);if(mask<0||mask>15)return hold;
                masks.put(uuid,mask);
            }
            String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
            return br.com.mineflux.core.world.DiscoveryMigrationLedger.legacy(hash,masks);
        }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return hold;}
    }

    /** Call only after raw legacy source is independently proven. Reject unflushed claims in RAM. */
    public static boolean matchesLiveLegacy(ServerLevel level,br.com.mineflux.core.world.DiscoveryMigrationLedger.Source source){
        if(!level.getServer().isSameThread()||source.kind()!=br.com.mineflux.core.world.DiscoveryMigrationLedger.SourceKind.VERIFIED_LEGACY)return false;
        var live=get(level).claims;
        if(live.getAllKeys().size()!=source.masks().size())return false;
        for(var entry:source.masks().entrySet()){
            String key=entry.getKey().toString();
            if(!live.contains(key,net.minecraft.nbt.Tag.TAG_INT)||live.getInt(key)!=entry.getValue())return false;
        }
        return true;
    }
    private static HiddenNexusData load(CompoundTag tag,HolderLookup.Provider provider) {
        HiddenNexusData data=new HiddenNexusData();
        if(tag.contains("claims",CompoundTag.TAG_COMPOUND))data.claims.merge(tag.getCompound("claims"));
        return data;
    }
    public boolean claim(UUID player,int discovery) {
        String key=player.toString();int mask=claims.getInt(key),bit=1<<discovery;
        if((mask&bit)!=0)return false;
        claims.putInt(key,mask|bit);setDirty();return true;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        tag.put("claims",claims.copy());return tag;
    }
}
