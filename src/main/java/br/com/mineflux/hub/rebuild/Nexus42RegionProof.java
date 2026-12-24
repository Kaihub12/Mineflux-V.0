package br.com.mineflux.hub.rebuild;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Read actual persisted Anvil bytes after new-dimension flush. 1.21.1 padded palette storage.
 * Unsupported compression, malformed coordinate/palette/NBT or mismatch is HOLD, not a write.
 */
public final class Nexus42RegionProof {
    private Nexus42RegionProof(){}
    public record Proof(ChunkPos chunk,Map<BlockPos,BlockState> expected,Map<BlockPos,CompoundTag> blockEntities){
        public Proof{
            Objects.requireNonNull(chunk);expected=Map.copyOf(expected);
            var tags=new HashMap<BlockPos,CompoundTag>();
            blockEntities.forEach((p,t)->tags.put(p.immutable(),t.copy()));blockEntities=Map.copyOf(tags);
            if(expected.size()>65_536||!expected.keySet().containsAll(blockEntities.keySet()))throw new IllegalArgumentException("Proof size");
        }
    }
    private static void readFully(FileChannel c,ByteBuffer b,long offset)throws IOException{
        while(b.hasRemaining()){int n=c.read(b,offset+b.position());if(n<=0)throw new EOFException("Incomplete chunk");}b.flip();
    }
    public static boolean verify(Path dimension,Proof proof)throws IOException{
        ChunkPos p=proof.chunk();
        Path region=dimension.resolve("region"),file=region.resolve("r."+(p.x>>5)+"."+(p.z>>5)+".mca");
        if(Files.isSymbolicLink(region)||Files.isSymbolicLink(file)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("No persisted sector");
        byte[] bytes;int compression;
        try(var in=FileChannel.open(file,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){
            ByteBuffer loc=ByteBuffer.allocate(4);readFully(in,loc,((p.x&31)+(p.z&31)*32)*4L);
            int h=loc.getInt(),off=h>>>8,count=h&255;
            if(off<2||count<1||off*4096L+count*4096L>in.size())throw new IOException("Invalid extent");
            var info=ByteBuffer.allocate(5);readFully(in,info,off*4096L);int length=info.getInt();compression=Byte.toUnsignedInt(info.get());
            if(length<2||length>255*4096||length+4L>count*4096L||(compression&128)!=0)throw new IOException("Unsupported external/oversize sector");
            var data=ByteBuffer.allocate(length-1);readFully(in,data,off*4096L+5L);bytes=data.array();
        }
        try(InputStream from=new ByteArrayInputStream(bytes);
            InputStream decoded=switch(compression){case 1->new GZIPInputStream(from);case 2->new InflaterInputStream(from);case 3->from;default->throw new IOException("Unsupported compression");};
            DataInputStream in=new DataInputStream(new BufferedInputStream(decoded))){
            return verifyTag(NbtIo.read(in,NbtAccounter.create(16_777_216)),proof);
        }catch(RuntimeException e){throw new IOException("Malformed sector NBT",e);}
    }
    static boolean verifyTag(CompoundTag tag,Proof proof){
        if(!tag.contains("xPos",Tag.TAG_INT)||!tag.contains("zPos",Tag.TAG_INT)||tag.getInt("xPos")!=proof.chunk().x
                ||tag.getInt("zPos")!=proof.chunk().z||!"minecraft:full".equals(tag.getString("Status"))
                ||!tag.contains("sections",Tag.TAG_LIST)||!tag.contains("block_entities",Tag.TAG_LIST))return false;
        var sections=tag.getList("sections",Tag.TAG_COMPOUND);if(sections.size()>18)return false;
        Set<Integer> seenY=new HashSet<>();int matched=0;
        for(int i=0;i<sections.size();i++){
            var section=sections.getCompound(i);
            if(!section.contains("Y",Tag.TAG_BYTE))return false;int sy=section.getByte("Y");
            if(!seenY.add(sy))return false;
            if(!section.contains("block_states")){if(sy>=0&&sy<16)return false;continue;}
            if(sy<0||sy>=16||!section.contains("block_states",Tag.TAG_COMPOUND))return false;
            var bs=section.getCompound("block_states");var palette=bs.getList("palette",Tag.TAG_COMPOUND);
            if(palette.isEmpty()||palette.size()>4096)return false;
            var states=new BlockState[palette.size()];
            for(int n=0;n<palette.size();n++){
                var entry=palette.getCompound(n);if(!entry.contains("Name",Tag.TAG_STRING))return false;
                states[n]=BlockState.CODEC.parse(NbtOps.INSTANCE,entry).getOrThrow();
            }
            int bits=Math.max(4,32-Integer.numberOfLeadingZeros(palette.size()-1)),per=64/bits;
            long[] packed=bs.getLongArray("data");long mask=(1L<<bits)-1;
            if(states.length==1&&packed.length!=0||states.length>1&&packed.length!=(4096+per-1)/per)return false;
            for(int n=0;n<4096;n++){
                int idx=states.length==1?0:(int)((packed[n/per]>>>((n%per)*bits))&mask);
                if(idx>=states.length)return false;
                var pos=new BlockPos(proof.chunk().getMinBlockX()+(n&15),sy*16+((n>>8)&15),proof.chunk().getMinBlockZ()+((n>>4)&15));
                var expected=proof.expected().get(pos);
                if(expected==null){if(!states[idx].equals(Blocks.AIR.defaultBlockState()))return false;}
                else{if(!states[idx].equals(expected))return false;matched++;}
            }
        }
        if(matched!=proof.expected().size())return false;
        var be=tag.getList("block_entities",Tag.TAG_COMPOUND);if(be.size()!=proof.blockEntities().size())return false;
        Set<BlockPos> seen=new HashSet<>();
        for(int i=0;i<be.size();i++){
            var a=be.getCompound(i).copy();if(!a.contains("x",Tag.TAG_INT)||!a.contains("y",Tag.TAG_INT)||!a.contains("z",Tag.TAG_INT))return false;
            var p=new BlockPos(a.getInt("x"),a.getInt("y"),a.getInt("z"));var b=proof.blockEntities().get(p);
            if(b==null||!seen.add(p))return false;b=b.copy();a.remove("keepPacked");b.remove("keepPacked");if(!a.equals(b))return false;
        }
        return true;
    }
}
