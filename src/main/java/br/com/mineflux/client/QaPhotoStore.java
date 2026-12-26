package br.com.mineflux.client;

import br.com.mineflux.core.qa.QaViews;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Local-only photo evidence. Run on a single bounded I/O worker, never on the render thread.
 * Saves only static catalogue IDs and image encoders owned by the local client. Never walks
 * an existing screenshots directory, ingests server strings as paths, or uploads anything. */
final class QaPhotoStore {
    @FunctionalInterface interface PngWriter { void write(Path path) throws IOException; }
    private record Written(long length, byte[] digest) {}
    private static final long MAX_PNG = 64L << 20, MAX_TOTAL = 384L << 20;
    private static final byte[] PNG = {(byte)137,80,78,71,13,10,26,10};
    private static final LinkOption NOFOLLOW = LinkOption.NOFOLLOW_LINKS;
    private final Path root, dir;
    private final Map<String, Written> written = new HashMap<>();
    private boolean finished;
    private long total;
    private QaPhotoStore(Path gameRoot, Path runDir) {root=gameRoot;dir=runDir;}
    Path directory(){ return dir; }  // same local fallback if there is not enough space for two copies

    static QaPhotoStore open(Path gameDirectory) throws IOException {
        Path root = gameDirectory.toRealPath();
        Path parent = root;
        for (String name : List.of("screenshots","mineflux")) {
            parent=parent.resolve(name);
            try {Files.createDirectory(parent);} catch (FileAlreadyExistsException ignored) {}
            checkDirectory(root,parent);
        }
        Path dir;
        if (Files.getFileStore(parent).supportsFileAttributeView("posix")) {
            dir=Files.createTempDirectory(parent,"mf-",PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        } else dir=Files.createTempDirectory(parent,"mf-");
        checkDirectory(root,dir);
        return new QaPhotoStore(root,dir);
    }
    private static void checkDirectory(Path root, Path dir) throws IOException {
        if (!dir.startsWith(root) || !Files.isDirectory(dir, NOFOLLOW) || !dir.toRealPath().equals(dir))
            throw new IOException("Unsafe capture directory");
    }
    private void live() throws IOException {
        if(finished) throw new IOException("Photo tour already closed");
        checkDirectory(root,dir);
    }
    private static MessageDigest digest() {
        try {return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static InputStream read(Path p) throws IOException {
        if(!Files.isRegularFile(p, NOFOLLOW)) throw new IOException("Not a regular capture file");
        return Files.newInputStream(p, StandardOpenOption.READ,NOFOLLOW);
    }
    private static void publish(Path tmp,Path dest) throws IOException {
        // Atomic no-clobber publish on Windows NTFS and POSIX. On filesystems lacking links
        // use a non-replacing same-directory move; an existing destination is never reused.
        if(Files.exists(dest, NOFOLLOW)) throw new FileAlreadyExistsException(dest.getFileName().toString());
        try {Files.createLink(dest,tmp);}
        catch(FileAlreadyExistsException e){throw e;}
        catch(UnsupportedOperationException|FileSystemException unsupported){Files.move(tmp,dest);return;}
        Files.delete(tmp);
    }
    synchronized void save(String id,PngWriter writer) throws IOException {
        live();
        var view=QaViews.find(id).orElseThrow(()->new IOException("Unknown view"));
        if(view.manual()||written.containsKey(id))throw new IOException("Not an available fixed view");
        Path dest=dir.resolve(id+".png");
        if(Files.exists(dest,NOFOLLOW)) throw new FileAlreadyExistsException(dest.getFileName().toString());
        Path tmp=Files.createTempFile(dir,".frame-",".part");
        try {
            writer.write(tmp);
            checkDirectory(root,dir);
            Written verified=verifyPng(tmp, Math.min(MAX_PNG, MAX_TOTAL-total));
            publish(tmp,dest);total+=verified.length();written.put(id,verified);
        } finally {Files.deleteIfExists(tmp);}
    }
    private static Written verifyPng(Path path,long budget) throws IOException {
        long length=Files.size(path);
        if(length<57||length>budget)throw new IOException("Invalid PNG length");
        MessageDigest d=digest(); byte[] buf=new byte[65536]; boolean header=false,data=false;
        try(var in=new DataInputStream(new DigestInputStream(new BufferedInputStream(read(path)),d))) {
            if(!Arrays.equals(in.readNBytes(8),PNG)) throw new IOException("Invalid PNG signature");
            long remaining=length-8;
            while(remaining>=12){
                long size=Integer.toUnsignedLong(in.readInt());
                if(size>remaining-12)throw new IOException("Truncated PNG chunk");
                byte[] four=in.readNBytes(4); String type=new String(four,StandardCharsets.US_ASCII);
                if(!header&&!"IHDR".equals(type))throw new IOException("Missing PNG header");
                if("IHDR".equals(type)&&(header||size!=13))throw new IOException("Invalid PNG header");
                if("IEND".equals(type)&&(size!=0||!data||remaining!=12))throw new IOException("Invalid PNG end");
                CRC32 crc=new CRC32();crc.update(four);
                for(long count=0;count<size;){
                    int n=(int)Math.min(buf.length,size-count);in.readFully(buf,0,n);crc.update(buf,0,n);
                    if("IHDR".equals(type)){
                        var hd=java.nio.ByteBuffer.wrap(buf);int w=hd.getInt(),h=hd.getInt();
                        if(w<=0||h<=0||(long)w*h>16_777_216L)throw new IOException("Invalid PNG dimensions");
                        header=true;
                    }
                    count+=n;
                }
                if(crc.getValue()!=Integer.toUnsignedLong(in.readInt()))throw new IOException("Invalid PNG CRC");
                if("IDAT".equals(type)&&size>0)data=true;
                remaining-=12+size;
                if("IEND".equals(type)&&in.read()==-1)return new Written(length,d.digest());
            }
            throw new IOException("Missing PNG end");
        }
    }
    private static String token(String value,String fallback){
        return value!=null&&value.matches("[a-z][a-z0-9_]{0,39}")?value:fallback;
    }
    synchronized Path finish(Map<String,String> outcomes,String termination) throws IOException {
        live();finished=true;
        var views=QaViews.all();
        var text=new StringBuilder("{\n  \"schema\":1,\n  \"termination\":\"").append(token(termination,"unknown"))
            .append("\",\n  \"points\":[\n");
        for(int i=0;i<views.size();i++){
            var v=views.get(i);boolean has=written.containsKey(v.id());
            String status=has?"captured":v.manual()?"manual":token(outcomes.get(v.id()),"not_attempted");
            if(!has&&"captured".equals(status))status="missing_image";
            text.append("    {\"id\":\"").append(v.id()).append("\",\"zone\":\"")
                .append(v.zone().name()).append("\",\"status\":\"").append(status).append("\"");
            if(has)text.append(",\"file\":\"").append(v.id()).append(".png\"");
            if(v.manual())text.append(",\"reason\":\"requires_live_context\"");
            text.append("}").append(i+1==views.size()?"\n":",\n");
        }
        byte[] manifest=text.append("  ]\n}\n").toString().getBytes(StandardCharsets.UTF_8);
        Path mtmp=Files.createTempFile(dir,".manifest-",".part");
        try {Files.write(mtmp,manifest,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE,NOFOLLOW);publish(mtmp,dir.resolve("manifest.json"));}
        finally{Files.deleteIfExists(mtmp);}
        Path tmp=Files.createTempFile(dir,".archive-",".part");
        try {
            try(var zip=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE,NOFOLLOW)),StandardCharsets.UTF_8)){
                zip.setLevel(Deflater.NO_COMPRESSION); // preserve PNGs byte-for-byte, don't waste CPU
                zip.putNextEntry(new ZipEntry("manifest.json"));zip.write(manifest);zip.closeEntry();
                byte[] buf=new byte[65536];
                for(var v:views) {
                    Written w=written.get(v.id());if(w==null)continue;
                    String name=v.id()+".png";Path p=dir.resolve(name);
                    checkDirectory(root,dir);
                    try(InputStream in=read(p)){
                        zip.putNextEntry(new ZipEntry(name));MessageDigest d=digest();long nbytes=0;
                        for(int n;(n=in.read(buf))!=-1;){
                            nbytes+=n;if(nbytes>w.length())throw new IOException("Capture changed");
                            zip.write(buf,0,n);d.update(buf,0,n);
                        }
                        if(nbytes!=w.length() || !MessageDigest.isEqual(d.digest(),w.digest()))throw new IOException("Capture changed");
                        zip.closeEntry();
                    }
                }
            }
            checkDirectory(root,dir);
            Path result=dir.resolve("MineFlux-prints.zip");publish(tmp,result);return result;
        } finally{Files.deleteIfExists(tmp);}
    }
}
