package br.com.mineflux.hub.rebuild;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.*;

/** Read an Anvil slot without confusing committed chunk bytes with sector padding.
 * Minecraft 1.21.1 RegionFile.write writes the chunk buffer; flush forces the
 * channel, while close pads its length to a sector boundary. Only the final
 * sector may lack padding; no compressed payload bytes may be absent.
 */
public final class Nexus42RegionExtent {
    private Nexus42RegionExtent(){}
    private static final int SECTOR=4096, HEADER=8192;
    public record Payload(int compression,byte[] bytes,boolean unpaddedTail,long fileSize,int offset,int sectors,int length){}
    private static ByteBuffer read(FileChannel c,int n,long pos)throws IOException{
        var b=ByteBuffer.allocate(n);
        while(b.hasRemaining()){
            if(c.read(b,pos+b.position())<=0)throw new EOFException("Incomplete Anvil read at "+pos+" length "+n);
        }
        return b.flip();
    }
    private static IOException bad(Path path,int slot,int off,int count,long size,String why){
        return new IOException("Invalid extent "+path.getFileName()+" slot="+slot+" offset="+off+" count="+count+" fileBytes="+size+": "+why);
    }
    private record Extent(int slot,int off,int count){long start(){return (long)off*SECTOR;}long end(){return ((long)off+count)*SECTOR;}}
    private record Header(int length,int compression){}
    private static Header payloadHeader(FileChannel in,Path path,Extent e,long size)throws IOException{
        if(e.start()+5>size)throw bad(path,e.slot,e.off,e.count,size,"incomplete chunk prefix");
        var b=read(in,5,e.start());int length=b.getInt(),compression=Byte.toUnsignedInt(b.get());
        long total=4L+length;
        if(length<2||total>e.count*SECTOR||e.start()+total>size)
            throw bad(path,e.slot,e.off,e.count,size,"payload length="+length+" outside allocation or EOF");
        if(e.end()>size && ((total+SECTOR-1)/SECTOR!=e.count || e.end()-size>=SECTOR))
            throw bad(path,e.slot,e.off,e.count,size,"not an exact, final padding-only extent; length="+length);
        return new Header(length,compression);
    }
    public static Payload read(FileChannel in,Path path,int targetSlot)throws IOException{
        if(targetSlot<0||targetSlot>=1024)throw new IOException("Invalid Anvil slot");
        long size=in.size();
        if(size<HEADER)throw new IOException("Incomplete Anvil header "+path.getFileName()+" fileBytes="+size);
        var table=read(in,HEADER,0);
        var extents=new Extent[1024];int used=0;Extent target=null;
        long ceiling=size/SECTOR+(size%SECTOR==0?0:1);
        for(int slot=0;slot<1024;slot++){
            int h=table.getInt(slot*4);
            if(h==0)continue;
            int off=h>>>8,count=h&255;
            if(off<2||count<1||(long)off+count>ceiling||(long)off*SECTOR>=size)
                throw bad(path,slot,off,count,size,"missing/out-of-range allocation");
            var e=new Extent(slot,off,count);extents[used++]=e;
            if(slot==targetSlot)target=e;
        }
        if(target==null)throw bad(path,targetSlot,0,0,size,"missing location");
        Arrays.sort(extents,0,used,java.util.Comparator.comparingInt(Extent::off));
        long previousEnd=HEADER;
        for(int i=0;i<used;i++){
            var e=extents[i];
            if(e.start()<previousEnd)throw bad(path,e.slot,e.off,e.count,size,"overlaps another chunk");
            previousEnd=e.end();
            // All allocated ranges must name complete inline payloads.
            var header=payloadHeader(in,path,e,size);
            if(header.compression<1||header.compression>3)throw bad(path,e.slot,e.off,e.count,size,"unsupported/external compression="+header.compression);
        }
        var h=payloadHeader(in,path,target,size);
        byte[] bytes=read(in,h.length-1,target.start()+5).array();
        // Concurrent allocation/header mutation is never proof.
        if(in.size()!=size||!Arrays.equals(table.array(),read(in,HEADER,0).array()))
            throw bad(path,target.slot,target.off,target.count,size,"region changed while reading");
        return new Payload(h.compression,bytes,target.end()>size,size,target.off,target.count,h.length);
    }

    /** Decode exactly one complete inline native stream; absent checksum,
     * concatenated/junk bytes, excess expansion and bad native gzip wrapper
     * are not a valid persistence witness. */
    public static byte[] decode(Payload payload)throws IOException{
        byte[] bytes=payload.bytes();int kind=payload.compression();final int limit=16_777_216;
        if(kind==3){if(bytes.length>limit)throw new IOException("Raw NBT budget");return bytes;}
        if(kind!=1&&kind!=2)throw new IOException("Unsupported compression "+kind);
        int start=0,end=bytes.length;
        if(kind==1){
            // Native RegionFile gzip uses Java GZIPOutputStream (fixed header,
            // no optional fields). Unknown wrappers fail closed.
            if(end<18||Byte.toUnsignedInt(bytes[0])!=31||Byte.toUnsignedInt(bytes[1])!=139||bytes[2]!=8||bytes[3]!=0)
                throw new IOException("Unsupported native gzip header");
            start=10;end-=8;
        }
        var inflater=new Inflater(kind==1);var out=new ByteArrayOutputStream();
        try{
            inflater.setInput(bytes,start,end-start);byte[] buf=new byte[8192];
            while(!inflater.finished()){
                int n=inflater.inflate(buf);
                if(n==0){if(inflater.finished())break;throw new IOException("Incomplete compressed chunk stream");}
                if(out.size()+n>limit)throw new IOException("Decoded NBT budget");out.write(buf,0,n);
            }
            if(inflater.getRemaining()!=0)throw new IOException("Trailing compressed chunk bytes");
        }catch(DataFormatException e){throw new IOException("Malformed compressed chunk stream",e);}finally{inflater.end();}
        byte[] decoded=out.toByteArray();
        if(kind==1){
            var tail=ByteBuffer.wrap(bytes,end,8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            var crc=new CRC32();crc.update(decoded);
            if(Integer.toUnsignedLong(tail.getInt())!=crc.getValue()||Integer.toUnsignedLong(tail.getInt())!=decoded.length)
                throw new IOException("Invalid gzip trailer");
        }
        return decoded;
    }
}
