import br.com.mineflux.hub.rebuild.Nexus42RegionExtent;
import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.Arrays;
import java.util.concurrent.CompletionException;
import java.nio.file.attribute.FileTime;
import java.util.zip.*;
class TestNexus42RegionExtent {
    static int tests;
    static void check(boolean v,String m){if(!v)throw new AssertionError(m);tests++;}
    static byte[] fixture(int off,int count,int length,int compression,int size){
        var b=ByteBuffer.allocate(size);b.putInt(0,off*256+count);
        if((long)off*4096+5<=size&&off>=2){
            b.putInt(off*4096,length);b.put(off*4096+4,(byte)compression);
        }
        return b.array();
    }
    static Nexus42RegionExtent.Payload parse(Path f,byte[] b,int slot)throws Exception{
        Files.write(f,b);
        try(var in=FileChannel.open(f,StandardOpenOption.READ)){return Nexus42RegionExtent.read(in,f,slot);}
    }
    static void rejects(Path f,byte[] b,int slot,String msg)throws Exception{
        try{parse(f,b,slot);throw new AssertionError(msg);}catch(IOException ok){check(!(ok instanceof Nexus42RegionExtent.UnstableRegionException),"structural failure not retryable: "+msg);}
    }
    static Nexus42RegionExtent.Payload compressed(int kind,byte[] b){return new Nexus42RegionExtent.Payload(kind,b,false,b.length,2,1,b.length+1);}
    static void badStream(int kind,byte[] b,String msg)throws Exception{
        try{Nexus42RegionExtent.decode(compressed(kind,b));throw new AssertionError(msg);}catch(IOException ok){check(!(ok instanceof Nexus42RegionExtent.UnstableRegionException),"stream failure not retryable: "+msg);}
    }
    static byte[] packed(int kind,byte[] raw)throws IOException{
        var bytes=new ByteArrayOutputStream();
        try(OutputStream out=kind==1?new GZIPOutputStream(bytes):new DeflaterOutputStream(bytes)){out.write(raw);}
        return bytes.toByteArray();
    }
    // Deterministic read-only stand-in with positional mutation at the
    // specific observation boundary (not a flaky writer thread).
    static final class ChangingChannel extends FileChannel {
        byte[] bytes;final String mode;int tables,sizes,prefixes,data;
        ChangingChannel(byte[] start,String mode){this.bytes=start.clone();this.mode=mode;}
        @Override public long size(){
            if(mode.equals("size")&&++sizes==2)bytes=Arrays.copyOf(bytes,bytes.length+1);
            return bytes.length;
        }
        @Override public int read(ByteBuffer dst,long pos){
            if(pos==0&&dst.remaining()==8192&&++tables==2&&mode.equals("table"))bytes[4096]^=1;
            if(pos==(mode.equals("neighbor")?12288:8192)&&dst.remaining()==5&&++prefixes==2){
                if(mode.equals("prefix")||mode.equals("neighbor"))bytes[(int)pos+4]=3;
                else if(mode.equals("invalid"))bytes[(int)pos+4]=(byte)130;
            }
            if(pos==8197&&++data==2&&mode.equals("payload"))bytes[8197]^=1;
            int n=Math.min(dst.remaining(),bytes.length-(int)pos);if(n<=0)return -1;dst.put(bytes,(int)pos,n);return n;
        }
        @Override public int read(ByteBuffer x){throw new UnsupportedOperationException();}
        @Override public long read(ByteBuffer[] x,int o,int n){throw new UnsupportedOperationException();}
        @Override public int write(ByteBuffer x){throw new UnsupportedOperationException();}
        @Override public long write(ByteBuffer[] x,int o,int n){throw new UnsupportedOperationException();}
        @Override public long position(){throw new UnsupportedOperationException();}
        @Override public FileChannel position(long p){throw new UnsupportedOperationException();}
        @Override public FileChannel truncate(long n){throw new UnsupportedOperationException();}
        @Override public void force(boolean m){throw new UnsupportedOperationException();}
        @Override public long transferTo(long p,long n,WritableByteChannel c){throw new UnsupportedOperationException();}
        @Override public long transferFrom(ReadableByteChannel c,long p,long n){throw new UnsupportedOperationException();}
        @Override public int write(ByteBuffer x,long p){throw new UnsupportedOperationException();}
        @Override public MappedByteBuffer map(MapMode m,long p,long n){throw new UnsupportedOperationException();}
        @Override public FileLock lock(long p,long n,boolean s){throw new UnsupportedOperationException();}
        @Override public FileLock tryLock(long p,long n,boolean s){throw new UnsupportedOperationException();}
        @Override protected void implCloseChannel(){}
    }
    static IOException changed(Path f,byte[] b,String mode)throws Exception{
        try(var c=new ChangingChannel(b,mode)){
            try{Nexus42RegionExtent.read(c,f,0);throw new AssertionError("mixed snapshot accepted: "+mode);}
            catch(IOException e){check((e instanceof Nexus42RegionExtent.UnstableRegionException)!=mode.equals("invalid"),"typed only for valid before/after instability: "+mode);return e;}
        }
    }
    static void stability(Path f,byte[] closed,byte[] second)throws Exception{
        var budget=new Nexus42RegionExtent.RetryBudget(3);
        var transientFailure=changed(f,closed,"table");
        for(String mode:new String[]{"size","prefix","payload","neighbor"}){
            check(changed(f,mode.equals("neighbor")?second:closed,mode) instanceof Nexus42RegionExtent.UnstableRegionException,"separate recheck witness "+mode);
        }
        check(!budget.take(0,changed(f,closed,"invalid")),"second prefix structural corruption not retryable");
        check(!budget.take(0,new IOException(transientFailure.getMessage())),"lookalike error text not retryable");
        check(!budget.take(0,new CompletionException(new IOException("wrapper",transientFailure))),"nested unrelated wrapper not retryable");
        int limit=Nexus42RegionExtent.MAX_DISK_RETRIES;
        for(int i=0;i<limit;i++)check(budget.take(0,new CompletionException(transientFailure))&&budget.attempts(0)==i+1,"one exact retry per occurrence "+i);
        check(!budget.take(0,transientFailure),"no retry past strict cap");
        check(budget.take(1,transientFailure)&&budget.attempts(1)==1,"independent sector retry");
        check(!budget.take(0,transientFailure),"cursor movement/other sector does not reset exhausted slot");
        check(parse(f,closed,0).length()==38,"fresh independent stable read succeeds, no mixed bytes");
        budget.verified(1);check(budget.attempts(1)==0&&budget.attempts(0)==limit,"only exact proof resets own sector");
        budget.verified(0);check(budget.attempts(0)==0&&budget.take(0,transientFailure),"after successful cursor evidence");
        var verification=new Nexus42RegionExtent.RetryBudget(3);
        check(verification.attempts(0)==0&&budget.attempts(0)==1,"separate build/verify counters");
        var before=Nexus42RegionExtent.witness(f);
        Nexus42RegionExtent.requireSameFile(f,before,closed.length);check(true,"same regular file identity, size, mtime");
        Files.setLastModifiedTime(f,FileTime.fromMillis(before.modified().toMillis()+5000));
        try{Nexus42RegionExtent.requireSameFile(f,before,closed.length);throw new AssertionError("mtime change");}
        catch(IOException e){check(e instanceof Nexus42RegionExtent.UnstableRegionException,"same-file mtime divergence retries");}
        before=Nexus42RegionExtent.witness(f);
        try{Nexus42RegionExtent.requireSameFile(f,before,closed.length-1);throw new AssertionError("sample size mismatch");}
        catch(IOException e){check(e instanceof Nexus42RegionExtent.UnstableRegionException,"sample open size must agree");}
        var replacement=Files.createTempFile(f.getParent(),"region-replacement-",".mca");
        try{
            Files.write(replacement,closed);Files.move(replacement,f,StandardCopyOption.REPLACE_EXISTING);
            try{Nexus42RegionExtent.requireSameFile(f,before,closed.length);throw new AssertionError("path replacement accepted");}
            catch(IOException e){check(!(e instanceof Nexus42RegionExtent.UnstableRegionException)&&!budget.take(0,e),"replacement identity is hard HOLD");}
        }finally{Files.deleteIfExists(replacement);}
        var fresh=Nexus42RegionExtent.witness(f);Nexus42RegionExtent.requireSameFile(f,fresh,closed.length);check(true,"valid new specimen requires separate witness");
    }
    public static void main(String[] args)throws Exception{
        Path f=Files.createTempFile(Path.of(args[0]),"region-extent-", ".mca");
        try{
            var nativeShape=fixture(2,1,38,2,8234);
            var p=parse(f,nativeShape,0);check(p.unpaddedTail()&&p.offset()==2&&p.sectors()==1&&p.bytes().length==37,"official open flush shape");
            var closed=Arrays.copyOf(nativeShape,12288);
            p=parse(f,closed,0);check(!p.unpaddedTail()&&p.length()==38,"same closed padded slot");
            p=parse(f,fixture(2,2,4100,3,12296),0);check(p.unpaddedTail()&&p.bytes().length==4099,"partial tail across sectors");
            byte[] second=fixture(2,1,38,2,12288+41);
            var h=ByteBuffer.wrap(second);h.putInt(4,3*256+1);h.putInt(12288,37);h.put(12288+4,(byte)2);
            check(!parse(f,second,0).unpaddedTail()&&parse(f,second,1).unpaddedTail(),"different EOF slot complete");
            rejects(f,Arrays.copyOf(second,second.length-1),0,"truncated other EOF slot");
            for(int size:new int[]{0,4096,8191})rejects(f,Arrays.copyOf(closed,size),0,"incomplete header");
            for(int size:new int[]{8192,8195,8233})rejects(f,Arrays.copyOf(nativeShape,size),0,"missing prefix/declaration/payload");
            rejects(f,fixture(2,2,38,2,12290),0,"padded space cannot fake an additional sector");
            rejects(f,fixture(2,3,38,2,8234),0,"count beyond physical final sector");
            rejects(f,fixture(1,1,38,2,8234),0,"overlap header");
            rejects(f,fixture(2,0,38,2,8234),0,"zero count");
            rejects(f,fixture(0,0,38,2,8234),0,"zero location");
            rejects(f,fixture(3,1,38,2,8234),0,"offset outside file");
            rejects(f,fixture(2,1,4093,2,12288),0,"length exceeds sector");
            rejects(f,fixture(2,1,1,2,8234),0,"empty payload");
            rejects(f,fixture(2,1,-1,2,8234),0,"negative length");
            for(int comp:new int[]{0,4,128,130,255})rejects(f,fixture(2,1,38,comp,8234),0,"unsupported compression "+comp);
            byte[] duplicate=nativeShape.clone();ByteBuffer.wrap(duplicate).putInt(4,2*256+1);
            rejects(f,duplicate,0,"duplicate allocation");
            byte[] overlapping=fixture(2,2,4100,2,12296);ByteBuffer.wrap(overlapping).putInt(4,3*256+1);
            rejects(f,overlapping,0,"overlap of two ranges");
            rejects(f,closed,1,"target absent despite another valid slot");
            rejects(f,closed,1024,"invalid target slot");
            byte[] external=second.clone();external[12288+4]=(byte)130;
            rejects(f,external,0,"external neighboring tail");
            external=Arrays.copyOf(external,16384);rejects(f,external,0,"external neighboring padded slot");
            byte[] raw="native exact payload".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            for(int kind:new int[]{1,2}){
                byte[] stream=packed(kind,raw);
                check(Arrays.equals(raw,Nexus42RegionExtent.decode(compressed(kind,stream))),"exact compressed stream "+kind);
                badStream(kind,Arrays.copyOf(stream,stream.length-1),"missing checksum "+kind);
                badStream(kind,Arrays.copyOf(stream,stream.length+1),"trailing bytes "+kind);
                byte[] corrupt=stream.clone();corrupt[stream.length-1]^=1;badStream(kind,corrupt,"bad trailer "+kind);
                byte[] twice=Arrays.copyOf(stream,stream.length*2);System.arraycopy(stream,0,twice,stream.length,stream.length);badStream(kind,twice,"concatenated stream "+kind);
            }
            check(Arrays.equals(raw,Nexus42RegionExtent.decode(compressed(3,raw))),"raw inline");
            stability(f,closed,second);
            if(args.length==3){
                try(var a=FileChannel.open(Path.of(args[1]));var b=FileChannel.open(Path.of(args[2]))){
                    var x=Nexus42RegionExtent.read(a,Path.of(args[1]),0);var y=Nexus42RegionExtent.read(b,Path.of(args[2]),0);
                    check(x.unpaddedTail()&&!y.unpaddedTail()&&Arrays.equals(Nexus42RegionExtent.decode(x),Nexus42RegionExtent.decode(y)),"real Mojang writer open/closed same exact payload");
                }
            }
        }finally{Files.deleteIfExists(f);}
        System.out.println("NEXUS42_REGION_EXTENT_PASS "+tests+" assertions");
    }
}
