package br.com.mineflux.player;

import br.com.mineflux.registry.ModContent;
import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import br.com.mineflux.core.world.NexusWorldContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Uma única substituição atômica persiste saldo, rodada, recibo e melhorias juntos. */
final class ProfileStore {
    private static final Map<ServerPlayer, Profile> CACHE = new WeakHashMap<>();

    private static final String STAMP="mineflux_nexus_discovery_v1";
    private static final long MAX_NBT=1_048_576L;
    private static final java.util.List<String> PROFILE_KEYS=java.util.List.of("coins","visited","previousMode","returnDimension","returnX","returnY","returnZ","unlocked","tier","round","gear","fluxCards","progression","masteryBlocks","masteryOres","masteryFlux");
    private static CompoundTag raw(Path p)throws IOException {
        if(Files.isSymbolicLink(p)||Files.isSymbolicLink(p.getParent()))throw new IOException("Profile symbolic link");
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)){
            if(Files.notExists(p,LinkOption.NOFOLLOW_LINKS))throw new NoSuchFileException(p.toString());
            throw new IOException("Nonregular profile");
        }
        if(Files.size(p)>MAX_NBT)throw new IOException("Profile too large");
        return NbtIo.readCompressed(p,NbtAccounter.create(MAX_NBT));
    }
    private static Profile decode(CompoundTag tag){return Profile.CODEC.parse(NbtOps.INSTANCE,tag).getOrThrow();}
    private static DiscoveryMigrationLedger.Account account(ServerPlayer p,Profile profile,CompoundTag tag)throws IOException{
        if(!tag.contains(STAMP))return new DiscoveryMigrationLedger.Account(p.getUUID(),profile.coins(),0,"");
        if(!tag.contains(STAMP,Tag.TAG_COMPOUND))throw new IOException("Invalid discovery stamp");
        var stamp=tag.getCompound(STAMP);
        if(!stamp.contains("format",Tag.TAG_INT)||stamp.getInt("format")!=1||!stamp.contains("mask",Tag.TAG_INT)
                ||stamp.getInt("mask")<0||stamp.getInt("mask")>15||!stamp.contains("source",Tag.TAG_STRING)
                ||!NexusWorldContract.digest(stamp.getString("source")))throw new IOException("Invalid discovery stamp");
        return new DiscoveryMigrationLedger.Account(p.getUUID(),profile.coins(),stamp.getInt("mask"),stamp.getString("source"));
    }
    static DiscoveryMigrationLedger.Result claimDiscovery(ServerPlayer p,DiscoveryMigrationLedger.Source source,int id)throws IOException{
        if(!p.server.isSameThread())throw new IllegalStateException("Claim outside server thread");
        Profile cached=load(p);
        Path target=path(p);
        CompoundTag tag;
        try{tag=raw(target);}catch(NoSuchFileException e){
            tag=(CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,p.getData(ModContent.PROFILE)).getOrThrow();
        }
        Profile before=decode(tag);
        var old=account(p,before,tag);
        if(!cached.equals(before)){
            CACHE.put(p,before);p.setData(ModContent.PROFILE,before);
            return new DiscoveryMigrationLedger.Result(DiscoveryMigrationLedger.Outcome.CONFLICT,old,old,0);
        }
        var result=DiscoveryMigrationLedger.preview(source,p.getUUID(),old,id);
        if(!result.writes())return result;
        CompoundTag next=tag.copy(),stamp=new CompoundTag();
        stamp.putInt("format",1);stamp.putInt("mask",result.next().claimedMask());stamp.putString("source",result.next().sourceDigest());
        next.putLong("coins",result.next().coins());next.put(STAMP,stamp);
        Profile expected=before.withCoins(result.next().coins());
        if(!decode(next).equals(expected))throw new IOException("Claim alters profile");
        try{
            replace(target,next,true);
            var persisted=raw(target);
            if(!persisted.equals(next)||!decode(persisted).equals(expected)||!account(p,expected,persisted).equals(result.next()))
                throw new IOException("Claim read-back mismatch");
            CACHE.put(p,expected);p.setData(ModContent.PROFILE,expected);
        }catch(IOException|RuntimeException e){CACHE.remove(p);throw e;}
        return result;
    }

    static Profile load(ServerPlayer player) {
        return CACHE.computeIfAbsent(player, ProfileStore::read);
    }

    private static Profile read(ServerPlayer player) {
        try {
            return decode(raw(path(player)));
        } catch (NoSuchFileException e) {
            return player.getData(ModContent.PROFILE);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler perfil MineFlux de " + player.getUUID(), e);
        }
    }

    static void write(ServerPlayer player,Profile profile){
        if(profile.equals(load(player)))return;
        Path target=path(player);
        try{
            CompoundTag tag;boolean strict=false;
            try{
                tag=raw(target);Profile persisted=decode(tag);
                if(!persisted.equals(load(player)))throw new IOException("Persisted profile conflict");
                strict=tag.contains(STAMP);if(strict)account(player,persisted,tag);
            }catch(NoSuchFileException e){tag=new CompoundTag();}
            // Remove codec fields to avoid retaining omitted defaults. Preserve migration stamp and unknown fields.
            for(String k:PROFILE_KEYS)tag.remove(k);
            tag.merge((CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,profile).getOrThrow());
            replace(target,tag,strict);
        }catch(IOException|RuntimeException e){
            CACHE.remove(player);
            if(e instanceof IOException ioe)throw new UncheckedIOException("Falha ao salvar perfil MineFlux de "+player.getUUID(),ioe);
            throw (RuntimeException)e;
        }
        CACHE.put(player,profile);player.setData(ModContent.PROFILE,profile);
    }
    private static void replace(Path target,CompoundTag tag,boolean strict)throws IOException{
        if(Files.isSymbolicLink(target)||Files.isSymbolicLink(target.getParent()))throw new IOException("Profile symbolic link");
        Files.createDirectories(target.getParent());
        Path tmp=Files.createTempFile(target.getParent(),"profile-",".tmp");
        try{
            NbtIo.writeCompressed(tag,tmp);
            try(FileChannel file=FileChannel.open(tmp,StandardOpenOption.WRITE)){file.force(true);}
            try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){if(strict)throw e;Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }

    private static Path path(ServerPlayer player) {
        return player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux")
                .resolve(player.getUUID() + ".dat");
    }

    private ProfileStore() {}
}
