package br.com.mineflux.core.world;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** Explicit offline backup of original world under Minecraft session.lock; never restore over original. */
public final class Nexus42Backup {
    private static final String REQUEST="data/mineflux_nexus42.prepare",MANIFEST="nexus42-backup.manifest",MAGIC="mineflux-nexus42-backup-v1";
    public static final int MAX_FILES=500_000;
    public static final long MAX_BYTES=64L*1024*1024*1024;
    private static final long MAX_PATH_BYTES=24L*1024*1024,MAX_MANIFEST=96L*1024*1024;
    public record Consent(UUID worldId,UUID nonce){public Consent{Objects.requireNonNull(worldId);Objects.requireNonNull(nonce);}}
    public record Verified(Consent consent,String digest,Path snapshot,int files,long bytes){}
    private record Entry(String name,long size,String digest){}
    private record Inventory(List<Entry> entries,long bytes){}
    private Nexus42Backup(){}
    private static void pathSafe(Path path)throws IOException{
        for(Path p=path;p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Symbolic world/backup path");
    }
    private static Path world(Path arg)throws IOException{
        Path w=arg.toAbsolutePath().normalize();pathSafe(w);
        if(!Files.isDirectory(w,NOFOLLOW_LINKS)||!Files.isRegularFile(w.resolve("level.dat"),NOFOLLOW_LINKS)
            ||!Files.isRegularFile(w.resolve("session.lock"),NOFOLLOW_LINKS)||!Files.isDirectory(w.resolve("data"),NOFOLLOW_LINKS))
            throw new IOException("Not a Minecraft save/directory");
        return w;
    }
    private static Path dir(Path world,Consent c)throws IOException{
        Path p=world.getParent().resolve(".mineflux-nexus42-backups"),d=p.resolve(world.getFileName()+"-"+c.nonce()).normalize();
        if(!p.equals(d.getParent()))throw new IOException("Unsafe backup path");
        pathSafe(d);return d;
    }
    private static String request(Consent c){return MAGIC+"\n"+c.worldId()+"\n"+c.nonce()+"\n";}
    public static Consent readConsent(Path path)throws IOException{
        Path p=world(path).resolve(REQUEST);pathSafe(p);
        if(!Files.isRegularFile(p,NOFOLLOW_LINKS)||Files.size(p)>256)throw new IOException("No explicit request");
        String actual=Files.readString(p);String[] parts=actual.split("\n",-1);
        if(parts.length!=4||!MAGIC.equals(parts[0])||!parts[3].isEmpty())throw new IOException("Invalid request");
        try{var c=new Consent(UUID.fromString(parts[1]),UUID.fromString(parts[2]));
            if(!request(c).equals(actual))throw new IOException("Noncanonical request");return c;
        }catch(IllegalArgumentException e){throw new IOException("Invalid request UUID",e);}
    }
    private static void createNew(Path p,byte[] bytes)throws IOException{
        try(var c=FileChannel.open(p,CREATE_NEW,WRITE,NOFOLLOW_LINKS)){
            var b=java.nio.ByteBuffer.wrap(bytes);while(b.hasRemaining())c.write(b);c.force(true);
        }
    }
    private static MessageDigest sha(){
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static String hex(byte[] v){return HexFormat.of().formatHex(v);}
    private static Entry hash(Path root,Path file)throws IOException{
        if(!Files.isRegularFile(file,NOFOLLOW_LINKS)||Files.isSymbolicLink(file))throw new IOException("Nonregular save file");
        long size=Files.size(file),read=0;
        if(size<0||size>MAX_BYTES)throw new IOException("File size budget");
        MessageDigest md=sha();byte[] buffer=new byte[128*1024];
        try(var in=Files.newInputStream(file,NOFOLLOW_LINKS)){
            for(int n;(n=in.read(buffer))>=0;){if(n==0)continue;read=Math.addExact(read,n);if(read>size)throw new IOException("File grew during copy");md.update(buffer,0,n);}
        }
        if(read!=size||Files.size(file)!=size)throw new IOException("File changed");
        String name=root.relativize(file).toString().replace(File.separatorChar,'/');
        if(name.isEmpty()||name.startsWith("/")||name.contains("\\")||name.length()>4096)throw new IOException("Unsupported path");
        return new Entry(name,size,hex(md.digest()));
    }
    private static Inventory inventory(Path root,boolean backup)throws IOException{
        var entries=new ArrayList<Entry>();long total=0,paths=0;
        try(var stream=Files.walk(root)){
            for(var it=stream.iterator();it.hasNext();){
                Path p=it.next();
                if(Files.isSymbolicLink(p))throw new IOException("Symlink in save");
                if(Files.isDirectory(p,NOFOLLOW_LINKS))continue;
                String name=root.relativize(p).toString().replace(File.separatorChar,'/');
                if(!backup&&name.equals("session.lock")||backup&&name.equals(MANIFEST))continue;
                if(entries.size()>=MAX_FILES)throw new IOException("File count exceeded");
                var e=hash(root,p);total=Math.addExact(total,e.size());paths=Math.addExact(paths,e.name().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
                if(total>MAX_BYTES||paths>MAX_PATH_BYTES)throw new IOException("Snapshot budget exceeded");
                entries.add(e);
            }
        }catch(UncheckedIOException e){throw e.getCause();}
        entries.sort(Comparator.comparing(Entry::name));return new Inventory(List.copyOf(entries),total);
    }
    private static byte[] manifest(Consent c,Inventory in){
        var s=new StringBuilder(request(c));s.append(in.entries().size()).append('\n').append(in.bytes()).append('\n');
        for(var e:in.entries())s.append(Base64.getUrlEncoder().withoutPadding().encodeToString(e.name().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .append(' ').append(e.size()).append(' ').append(e.digest()).append('\n');
        return s.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
    private static Path entry(Path root,String name)throws IOException{
        Path p=root.resolve(name).normalize();if(!p.startsWith(root)||p.equals(root))throw new IOException("Outside snapshot");return p;
    }
    /** No fallback to incomplete copy, no overwrites, no cleaning partial backups. */
    public static Verified createOffline(Path arg)throws IOException{
        Path w=world(arg);
        try(var file=FileChannel.open(w.resolve("session.lock"),WRITE,NOFOLLOW_LINKS);var lock=file.tryLock()){
            if(lock==null)throw new IOException("Minecraft must be closed");
            var req=w.resolve(REQUEST);Consent c;
            if(Files.notExists(req,NOFOLLOW_LINKS)){c=new Consent(UUID.randomUUID(),UUID.randomUUID());createNew(req,request(c).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            else c=readConsent(w);
            Path out=dir(w,c);Files.createDirectories(out.getParent());Files.createDirectory(out);
            Inventory before=inventory(w,false);
            if(before.entries().stream().noneMatch(e->e.name().equals(REQUEST)))throw new IOException("Missing consent");
            for(var e:before.entries()){
                Path dst=entry(out,e.name());Files.createDirectories(dst.getParent());Files.copy(entry(w,e.name()),dst,NOFOLLOW_LINKS);
                try(var fd=FileChannel.open(dst,WRITE,NOFOLLOW_LINKS)){fd.force(true);}
                if(!hash(out,dst).equals(e))throw new IOException("Copy read-back mismatch");
            }
            Inventory after=inventory(w,false),copied=inventory(out,true);
            if(!before.equals(after)||!before.equals(copied))throw new IOException("Original/copy changed");
            createNew(out.resolve(MANIFEST),manifest(c,copied));return verify(w);
        }catch(OverlappingFileLockException e){throw new IOException("Minecraft must be closed",e);}
    }
    /** Complete verification reads only fixed paths off tick thread; source can continue after backup but claims must match before staging. */
    public static Verified verify(Path arg)throws IOException{
        Path w=world(arg);Consent c=readConsent(w);Path out=dir(w,c),m=out.resolve(MANIFEST);
        if(!Files.isDirectory(out,NOFOLLOW_LINKS)||!Files.isRegularFile(m,NOFOLLOW_LINKS)||Files.size(m)>MAX_MANIFEST)
            throw new IOException("No completed backup");
        byte[] actual=Files.readAllBytes(m);var files=inventory(out,true);byte[] expected=manifest(c,files);
        if(!Arrays.equals(actual,expected)||!Files.isRegularFile(out.resolve(REQUEST),NOFOLLOW_LINKS)
                ||!Files.readString(out.resolve(REQUEST)).equals(request(c))||!Files.isRegularFile(out.resolve("level.dat"),NOFOLLOW_LINKS))
            throw new IOException("Backup binding/hash mismatch");
        return new Verified(c,hex(sha().digest(expected)),out,files.entries().size(),files.bytes());
    }
    public static void main(String[] args)throws IOException{
        if(args.length!=2||!Set.of("create","verify").contains(args[0]))throw new IllegalArgumentException("Usage: Nexus42Backup create|verify <world>");
        var v=args[0].equals("create")?createOffline(Path.of(args[1])):verify(Path.of(args[1]));
        System.out.println("BACKUP_VERIFIED "+v.consent().worldId()+" "+v.consent().nonce()+" "+v.digest()+" "+v.files()+" "+v.bytes());
    }
}
