package br.com.mineflux.player;

import br.com.mineflux.registry.ModContent;
import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import br.com.mineflux.core.world.NexusWorldContract;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Stores progress, receipts, discovery stamp and unrecognized top-level NBT in a single checked CAS. */
final class ProfileStore {
    static final String STAMP="mineflux_nexus_discovery_v1";
    private static final Set<String> KEYS=Set.of("coins","visited","previousMode","returnDimension","returnX","returnY","returnZ","unlocked","tier","round","gear","fluxCards","progression","masteryBlocks","masteryOres","masteryFlux");
    record Entry(Profile profile,CompoundTag extras) {
        Entry { Objects.requireNonNull(profile); extras=extras.copy(); }
        @Override public CompoundTag extras(){return extras.copy();}
        Entry with(Profile p){return new Entry(p,extras);}
    }
    private static final Map<ServerPlayer,VerifiedProfileFile.View<Entry>> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerPlayer,IOException> HELD=Collections.synchronizedMap(new WeakHashMap<>());
    private static CompoundTag canonical(Profile profile) {
        return (CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,profile).getOrThrow();
    }
    // The historical encoder omitted these defaults. Legacy saves may spell them explicitly;
    // only accept exact canonical NBT type/value, never repair an invalid optional field.
    private static CompoundTag scalarDefaults(){
        var t=new CompoundTag();t.putLong("coins",0);t.putBoolean("visited",false);t.putInt("previousMode",-1);
        t.putString("returnDimension","minecraft:overworld");t.putDouble("returnX",0);t.putDouble("returnY",0);t.putDouble("returnZ",0);
        t.putInt("unlocked",0);t.putInt("tier",0);
        for(String name:List.of("masteryBlocks","masteryOres","masteryFlux"))t.put(name,new CompoundTag());
        return t;
    }
    private static final CompoundTag DEFAULTS=scalarDefaults();
    private static void validateStamp(CompoundTag extra)throws IOException {
        if(!extra.contains(STAMP))return;
        if(!extra.contains(STAMP,Tag.TAG_COMPOUND))throw new IOException("invalid discovery stamp");
        var s=extra.getCompound(STAMP);
        if(!s.contains("format",Tag.TAG_INT)||s.getInt("format")!=1||!s.contains("mask",Tag.TAG_INT)||s.getInt("mask")<0||s.getInt("mask")>15
            ||!s.contains("source",Tag.TAG_STRING)||!NexusWorldContract.digest(s.getString("source")))throw new IOException("unsupported discovery stamp");
    }
    static final VerifiedProfileFile.Codec<Entry> DISK_CODEC=new VerifiedProfileFile.Codec<>() {
        public byte[] encode(Entry entry) throws IOException {
            var tag=entry.extras();for(String key:KEYS)if(tag.contains(key))throw new IOException("conflicting extra key");
            validateStamp(tag);tag.merge(canonical(entry.profile()));
            var out=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,out);return out.toByteArray();
        }
        public Entry decode(byte[] bytes) throws IOException {
            try(var gzip=new GZIPInputStream(new ByteArrayInputStream(bytes));var in=new DataInputStream(new BufferedInputStream(gzip))){
                var tag=NbtIo.read(in,NbtAccounter.create(1_048_576));
                if(in.read()!=-1)throw new IOException("trailing profile data");
                var known=new CompoundTag();var extra=tag.copy();
                for(String key:KEYS)if(tag.contains(key)){known.put(key,tag.get(key));extra.remove(key);}
                var p=Profile.CODEC.parse(NbtOps.INSTANCE,known).getOrThrow();
                // Rank zero for an already known talent is valid historical NBT; previous bytes remain intact.
                if(known.contains("progression",Tag.TAG_COMPOUND)){
                    var skills=known.getCompound("progression").getCompound("skills");
                    for(String k:Set.copyOf(skills.getAllKeys())) if(skills.contains(k,Tag.TAG_INT)&&skills.getInt(k)==0&&br.com.mineflux.core.ProgressionCatalog.node(k)!=null)skills.remove(k);
                }
                var normalized=canonical(p);
                for(String key:DEFAULTS.getAllKeys())if(!normalized.contains(key)&&DEFAULTS.get(key).equals(known.get(key)))known.remove(key);
                if(!known.equals(normalized))throw new IOException("fields not preserved by this version of the profile codec");
                validateStamp(extra);
                return new Entry(p,extra);
            }
        }
    };
    private static VerifiedProfileFile<Entry> file(MinecraftServer server,UUID id){
        Path p=server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(id+".dat");
        return new VerifiedProfileFile<>(p,DISK_CODEC);
    }
    static void preflight(MinecraftServer server,UUID id)throws IOException {file(server,id).verifyAdmission();}
    private static void thread(ServerPlayer p){if(!p.server.isSameThread())throw new IllegalStateException("profile requires server thread");}
    private static VerifiedProfileFile.View<Entry> session(ServerPlayer p)throws IOException {
        var failure=HELD.get(p);if(failure!=null)throw failure;
        var cached=CACHE.get(p);if(cached!=null)return cached;
        var fresh=file(p.server,p.getUUID()).read(()->new Entry(p.getData(ModContent.PROFILE),new CompoundTag()), e->!e.profile().equals(Profile.EMPTY));
        CACHE.put(p,fresh);return fresh;
    }
    static boolean held(ServerPlayer p){return HELD.containsKey(p);}
    static ProfileBoundary.Held fault(ServerPlayer p){return new ProfileBoundary.Held(HELD.get(p));}
    private static IOException hold(ServerPlayer p,IOException cause){
        var saved=HELD.get(p);if(saved!=null)return saved;
        var e=new IOException("MF_PROFILE_HOLD "+p.getUUID()+": perfil preservado; não repetir transações; conferir cópia offline.",cause);
        CACHE.remove(p);HELD.put(p,e);System.getLogger("MineFlux").log(System.Logger.Level.ERROR,e.getMessage(),cause);
        // The latch is installed before requesting the disconnect; logout must not finish a mining round.
        if(p.connection!=null&&!p.hasDisconnected())
            p.connection.disconnect(net.minecraft.network.chat.Component.translatable("mineflux.profile.hold"));
        return e;
    }
    static Profile load(ServerPlayer p){
        thread(p);try{return session(p).value().profile();}catch(IOException e){throw new ProfileBoundary.Held(hold(p,e));}
    }
    private static void commit(ServerPlayer p,VerifiedProfileFile.View<Entry> before,Entry entry)throws IOException{
        var after=file(p.server,p.getUUID()).write(before,entry);
        if(after==before)return;
        CACHE.put(p,after);p.setData(ModContent.PROFILE,after.value().profile());
    }
    static void write(ServerPlayer p,Profile profile){
        thread(p);try{var before=session(p);commit(p,before,before.value().with(profile));}
        catch(IOException e){throw new ProfileBoundary.Held(hold(p,e));}
    }
    static DiscoveryMigrationLedger.Account account(UUID id,Entry entry)throws IOException{
        var extras=entry.extras(); validateStamp(extras);
        if(!extras.contains(STAMP))return new DiscoveryMigrationLedger.Account(id,entry.profile().coins(),0,"");
        var s=extras.getCompound(STAMP);
        return new DiscoveryMigrationLedger.Account(id,entry.profile().coins(),s.getInt("mask"),s.getString("source"));
    }
    record Claim(DiscoveryMigrationLedger.Result result,Entry next){}
    static Claim preview(UUID id,Entry before,DiscoveryMigrationLedger.Source source,int discovery)throws IOException{
        var old=account(id,before);
        var r=DiscoveryMigrationLedger.preview(source,id,old,discovery);
        if(!r.writes())return new Claim(r,before);
        var extras=before.extras();
        // Keep any unrecognized extension within the stamp instead of dropping it on the next claim.
        var stamp=extras.contains(STAMP)?extras.getCompound(STAMP).copy():new CompoundTag();
        stamp.putInt("format",1);stamp.putInt("mask",r.next().claimedMask());stamp.putString("source",r.next().sourceDigest());extras.put(STAMP,stamp);
        var next=new Entry(before.profile().withCoins(r.next().coins()),extras);
        if(!account(id,next).equals(r.next()))throw new IOException("stamp/account mismatch");
        return new Claim(r,next);
    }
    static DiscoveryMigrationLedger.Result claimDiscovery(ServerPlayer p,DiscoveryMigrationLedger.Source source,int id)throws IOException{
        thread(p);
        try{
            var before=session(p);
            var claim=preview(p.getUUID(),before.value(),source,id);
            // Even a duplicate/no-op verifies the authoritative generation before reporting a result.
            commit(p,before,claim.next());
            return claim.result();
        }catch(IOException e){throw hold(p,e);}
    }
    private ProfileStore(){}
}
