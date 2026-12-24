package br.com.mineflux.mine.rebuild;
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

/** Future private allocator contract, not an active allocator or packet API. */
public record MinePilotLease(UUID worldId,UUID nonce,UUID roundId,int mineId,int chamberX,Set<UUID> members,String digest) {
    public static final ResourceKey<Level> LEVEL=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("mineflux","mines_v2"));
    public static final int FIRST_PRIVATE_X=1024;
    public MinePilotLease {
        Objects.requireNonNull(worldId);Objects.requireNonNull(nonce);Objects.requireNonNull(roundId);
        members=Set.copyOf(members);
        if(mineId<0||mineId>1||chamberX<FIRST_PRIVATE_X||chamberX>29_999_000
                ||(chamberX-FIRST_PRIVATE_X)%MineLayout.SPACING!=0||members.isEmpty()||members.size()>2
                ||digest==null||!digest.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("invalid pilot lease");
    }
    public enum Phase {STAGING,READY,HELD}
    /** Server-owned journal/allocator only; storageVerified must prove physical slot never used
     * before reservation and exclusive means no players/rewards/active rounds during STAGING. */
    public record Snapshot(ServerLevel level,MinePilotLease lease,Phase phase,boolean exclusive,boolean storageVerified){}
    @FunctionalInterface public interface Authority {Snapshot observed(ServerLevel level,MinePilotLease lease);}
    public boolean authorized(ServerLevel l,Authority a,Phase phase){
        if(l==null||a==null||!l.dimension().equals(LEVEL)||!l.getServer().isSameThread()||l.getServer().getLevel(LEVEL)!=l)return false;
        var s=a.observed(l,this);
        return s!=null&&s.level==l&&equals(s.lease)&&s.phase==phase&&s.exclusive&&s.storageVerified;
    }
    public long seed(ServerLevel l,int cycle){
        if(cycle<0)throw new IllegalArgumentException("cycle");
        return l.getSeed()^roundId.getMostSignificantBits()^(roundId.getLeastSignificantBits()+cycle);
    }
    public String markerText(){
        StringBuilder b=new StringBuilder("mineflux-mine-pilot-reservation-1\n"+worldId+"\n"+nonce+"\n"+roundId+"\n"+
            LEVEL.location()+"\n"+mineId+"\n"+chamberX+"\n"+digest+"\n");
        members.stream().sorted().forEach(id->b.append(id).append('\n'));return b.toString();
    }
    /** One create-only marker per physical slot. Future allocator creates durably, never the adapter. */
    public Path marker(ServerLevel l){
        var root=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        return DimensionType.getStorageFolder(LEVEL,root).resolve("data").resolve("mineflux-pilot-"+chamberX+".owner");
    }
    public boolean markerMatches(ServerLevel l)throws IOException{
        if(!l.dimension().equals(LEVEL))return false;
        Path root=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(),file=marker(l).toAbsolutePath().normalize();
        if(!file.startsWith(root)||!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))return false;
        Path parent=root;
        for(Path part:root.relativize(file.getParent())){
            parent=parent.resolve(part);if(!Files.isDirectory(parent,LinkOption.NOFOLLOW_LINKS))return false;
        }
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return false;
        byte[] expected=markerText().getBytes(StandardCharsets.UTF_8);
        try(SeekableByteChannel c=Files.newByteChannel(file,Set.of(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS))){
            if(c.size()!=expected.length)return false;
            ByteBuffer b=ByteBuffer.allocate(expected.length+1);while(b.hasRemaining()&&c.read(b)>0){}
            return b.position()==expected.length&&Arrays.equals(expected,Arrays.copyOf(b.array(),b.position()));
        }
    }
}
