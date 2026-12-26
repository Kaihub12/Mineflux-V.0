package br.com.mineflux.mine.fresh42;
import br.com.mineflux.core.MineLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.channels.SeekableByteChannel;
import java.nio.ByteBuffer;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/** QA-only contract. No allocator or registration, no authority inferred from empty chunks.
 * The one-world READY identity must be issued by an independent durable selector; its
 * nonce/head is not derived from HubData, dimensions, client or a missing profile.
 * Product activation is deliberately absent. */
public record Mine42Lease(WorldIdentity world,UUID nonce,UUID owner,UUID roundId,UUID peer,UUID peerRound,
                          int mineId,int chamberX,String digest) {
    public static final ResourceKey<Level> LEVEL=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("mineflux","mines"));
    public static final int FIRST_PRIVATE_X=1024;
    public static final String WORLD_NAME="MineFlux | Mines fresh42 QA";
    public record WorldIdentity(UUID worldId,UUID selectionNonce,String durableHead) {
        public WorldIdentity{
            Objects.requireNonNull(worldId);Objects.requireNonNull(selectionNonce);
            if(durableHead==null||!durableHead.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("world selector identity");
        }
    }
    public Mine42Lease {
        Objects.requireNonNull(world);Objects.requireNonNull(nonce);Objects.requireNonNull(roundId);Objects.requireNonNull(owner);
        if(peer==null?peerRound!=null:peer.equals(owner)||peerRound==null||peerRound.equals(roundId))
            throw new IllegalArgumentException("ambiguous duo");
        if(mineId<0||mineId>7||chamberX<FIRST_PRIVATE_X||chamberX>29_999_000
                ||(chamberX-FIRST_PRIVATE_X)%MineLayout.SPACING!=0||!Mine42Plan.digest(mineId).equals(digest))throw new IllegalArgumentException("invalid fresh42 lease");
    }
    public Set<UUID> members(){return peer==null?Set.of(owner):Set.of(owner,peer);}
    public boolean binds(UUID actor,UUID playerRound){return actor!=null&&playerRound!=null&&(actor.equals(owner)&&playerRound.equals(roundId)||actor.equals(peer)&&playerRound.equals(peerRound));}
    public enum Phase{STAGING,READY,HELD}
    public enum WorldMode{LEGACY,FRESH42_BUILDING,FRESH42_READY,HOLD}
    /** The authority owns world selector, external anti-rollback head and reservation journal.
     * A positive storage proof must refer to this exact previously unused slot. After
     * write progress begins, retain reservation; never erase/recycle after a crash. */
    public record Snapshot(ServerLevel level,WorldMode mode,WorldIdentity world,Mine42Lease lease,Phase phase,boolean exclusive,boolean storageVerified){}
    @FunctionalInterface public interface Authority {Snapshot observed(ServerLevel level,Mine42Lease lease);}
    public boolean authorized(ServerLevel l,Authority a,Phase phase){
        if(l==null||a==null||!l.dimension().equals(LEVEL)||!l.getServer().isSameThread()||l.getServer().getLevel(LEVEL)!=l)return false;
        var s=a.observed(l,this);
        return s!=null&&s.level==l&&matchesEvidence(s.mode,s.world,s.lease,s.phase,phase,s.exclusive,s.storageVerified);
    }
    /** Pure fail-closed evidence contract; matching is necessary but never sufficient
     * for runtime authority (dimension/thread/residence/fixture/marker still required). */
    public boolean matchesEvidence(WorldMode mode,WorldIdentity observedWorld,Mine42Lease observedLease,
                                   Phase observedPhase,Phase requested,boolean exclusive,boolean storageVerified){
        return mode==WorldMode.FRESH42_READY&&world.equals(observedWorld)&&equals(observedLease)
                &&requested!=null&&requested!=Phase.HELD&&observedPhase==requested&&exclusive&&storageVerified;
    }
    // Distinguish seed source from whoever happens to trigger refill in a duo.
    public long seed(long worldSeed,int cycle){
        if(cycle<0)throw new IllegalArgumentException("cycle");
        return worldSeed^roundId.getMostSignificantBits()^(roundId.getLeastSignificantBits()+cycle);
    }
    String worldText(){return "mineflux-fresh42-fixture-v1\n"+world.worldId()+"\n"+world.selectionNonce()+"\n"+world.durableHead()+"\n";}
    public String markerText(){
        return "mineflux-fresh42-reservation-v1\n"+worldText()+nonce+"\n"+LEVEL.location()+"\n"+mineId+"\n"+
                  chamberX+"\n"+digest+"\n"+owner+"\n"+roundId+"\n"+(peer==null?"solo":peer+"\n"+peerRound)+"\n";
    }
    /** Unregistered adapter may ONLY run on deliberately named and marked disposable fixture.
     * Not a normal product authorization system, even when the host is OP. */
    public boolean fixture(ServerLevel l){
        try{
            if(!Boolean.getBoolean("mineflux.fresh42.fixture")||l==null||!l.dimension().equals(LEVEL)
                    ||!l.getServer().isSameThread()||!WORLD_NAME.equals(l.getServer().getWorldData().getLevelName()))return false;
            Path root=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            return matches(root,root.resolve("mineflux-fresh42.fixture"),worldText());
        }catch(Exception e){return false;}
    }
    /** One create-only marker per physical slot. Never created, repaired or removed by adapter. */
    public Path marker(ServerLevel l){
        var root=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        return DimensionType.getStorageFolder(LEVEL,root).resolve("data").resolve("mineflux-fresh42-slot-"+chamberX+".owner");
    }
    public boolean markerMatches(ServerLevel l)throws IOException{
        if(!l.dimension().equals(LEVEL))return false;
        Path root=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(),file=marker(l).toAbsolutePath().normalize();
        return matches(root,file,markerText());
    }
    private static boolean matches(Path root,Path file,String expectedText)throws IOException{
        if(!file.startsWith(root)||!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))return false;
        Path parent=root;
        for(Path part:root.relativize(file.getParent())){
            parent=parent.resolve(part);if(!Files.isDirectory(parent,LinkOption.NOFOLLOW_LINKS))return false;
        }
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return false;
        byte[] expected=expectedText.getBytes(StandardCharsets.UTF_8);
        try(SeekableByteChannel c=Files.newByteChannel(file,Set.of(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS))){
            if(c.size()!=expected.length)return false;
            ByteBuffer b=ByteBuffer.allocate(expected.length+1);while(b.hasRemaining()&&c.read(b)>0){}
            return b.position()==expected.length&&Arrays.equals(expected,Arrays.copyOf(b.array(),b.position()));
        }
    }
}
