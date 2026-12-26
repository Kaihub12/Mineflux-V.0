package br.com.mineflux.player;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** A verified primary, one previous generation and a forced commit witness. No automatic recovery.
 * Minecraft holds the world lock; the per-world/player lock below serializes threads in this JVM. */
final class VerifiedProfileFile<T> {
    interface Codec<T> { T decode(byte[] bytes) throws IOException; byte[] encode(T value) throws IOException; }
    record View<T>(T value, String identity) {}
    interface Publish { void apply(Path src, Path dst) throws IOException; }
    interface Fault { void after(String phase) throws IOException; }
    static final Publish ATOMIC = (src,dst) -> Files.move(src,dst,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    private static final String NONE="-";
    private static final int LIMIT=2*1024*1024;
    private static final Object[] LOCKS = new Object[64];
    static { Arrays.setAll(LOCKS,i -> new Object()); }
    private final Path primary, previous, witness;
    private final Object lock;
    private final Codec<T> codec;
    private final Publish publish;
    private final Fault fault;
    VerifiedProfileFile(Path path, Codec<T> codec) { this(path,codec,ATOMIC,ignored -> {}); }
    VerifiedProfileFile(Path path,Codec<T> codec,Publish publish,Fault fault) {
        this.primary=path.toAbsolutePath().normalize(); this.previous=sibling(".previous"); this.witness=sibling(".guard");
        this.codec=codec; this.publish=publish; this.fault=fault;
        lock=LOCKS[Math.floorMod(primary.hashCode(),LOCKS.length)];
    }
    private Path sibling(String suffix) { return primary.resolveSibling(primary.getFileName()+suffix); }
    private record Fileset<T>(T value, byte[] bytes,String current,String prior,boolean known) {}
    private static IOException hold(String why) { return new IOException("MF_PROFILE_HOLD: "+why); }
    static String id(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    // Only ENOENT means absent. Never follow a symlink or treat unreadable/oversize as a new player.
    private static byte[] optional(Path path,int limit) throws IOException {
        try {
            var a=Files.readAttributes(path,BasicFileAttributes.class,NOFOLLOW_LINKS);
            if (!a.isRegularFile() || a.size()>limit) throw hold("tipo/tamanho inesperado: "+path.getFileName());
            try (InputStream in=Files.newInputStream(path,READ,NOFOLLOW_LINKS)) {
                byte[] bytes=in.readNBytes(limit+1);
                if(bytes.length>limit || bytes.length!=a.size()) throw hold("arquivo alterado durante leitura: "+path.getFileName());
                return bytes;
            }
        } catch (NoSuchFileException e) { return null; }
    }
    private static void checkedDirectory(Path dir) throws IOException {
        try { if (!Files.readAttributes(dir,BasicFileAttributes.class,NOFOLLOW_LINKS).isDirectory()) throw hold("pasta de perfis não é diretório"); }
        catch (NoSuchFileException absent) { /* first login can precede directory creation */ }
    }
    private Fileset<T> inspect() throws IOException {
        checkedDirectory(primary.getParent());
        byte[] proof=optional(witness,256), old=optional(previous,LIMIT), bytes=optional(primary,LIMIT);
        String current=bytes==null?NONE:id(bytes), prior=old==null?NONE:id(old);
        if(proof!=null) {
            String expected="MF1 LIVE "+current+" "+prior+"\n";
            if(bytes==null || !Arrays.equals(proof,expected.getBytes(StandardCharsets.US_ASCII)))
                throw hold("testemunha ausente, pendente ou divergente; reconciliação offline necessária");
        } else if(old!=null) throw hold("há cópia anterior sem testemunha");
        T value=bytes==null ? null:decode(bytes);
        if(old!=null) decode(old);
        return new Fileset<>(value,bytes,current,prior,proof!=null);
    }
    private T decode(byte[] bytes) throws IOException {
        try { return Objects.requireNonNull(codec.decode(bytes)); }
        catch(RuntimeException ex){throw new IOException("MF_PROFILE_HOLD: codec de perfil incompatível",ex);}
    }
    private byte[] encode(T value) throws IOException {
        byte[] bytes;
        try { bytes=Objects.requireNonNull(codec.encode(value)); }
        catch(RuntimeException ex){throw new IOException("MF_PROFILE_HOLD: perfil não codificável",ex);}
        if(bytes.length==0 || bytes.length>LIMIT || !value.equals(decode(bytes))) throw hold("round-trip do candidato divergiu");
        return bytes;
    }
    /** Verify only, so login may refuse before any game service or attachment is touched. */
    void verifyAdmission() throws IOException { synchronized(lock) { inspect(); } }
    @FunctionalInterface interface Legacy<T> { T get() throws IOException; }
    View<T> read(Legacy<T> legacy) throws IOException { return read(legacy, x->false); }
    View<T> read(Legacy<T> legacy, java.util.function.Predicate<T> adopt) throws IOException { synchronized(lock) {
        var f=inspect();
        if(f.value()!=null) {
            if(!f.known()) { record("LIVE "+f.current()+" "+NONE); syncDirectory(); }
            return new View<>(f.value(),f.current());
        }
        T imported=Objects.requireNonNull(legacy.get()); encode(imported);
        var fresh=new View<>(imported,NONE);
        // Nonempty legacy attachment is made authoritative before gameplay, not left at identity NONE.
        return adopt.test(imported)?replace(fresh,imported,true):fresh;
    }}
    View<T> write(View<T> expected,T next) throws IOException { return replace(expected,next,false); }
    private View<T> replace(View<T> expected,T next,boolean adopting) throws IOException { synchronized(lock) {
        Objects.requireNonNull(expected); Objects.requireNonNull(next);
        var f=inspect();
        if(!f.current().equals(expected.identity()) || (f.value()!=null && !f.value().equals(expected.value())))
            throw hold("geração mudou; recusei uma escrita obsoleta");
        if(next.equals(expected.value()) && !adopting) return expected;
        byte[] candidate=encode(next);
        byte[] prior=f.bytes()==null ? encode(expected.value()) : f.bytes();
        String cur=id(candidate), prev=id(prior);
        Files.createDirectories(primary.getParent()); checkedDirectory(primary.getParent());
        Path a=null,b=null;
        try {
            a=stage(candidate); b=stage(prior);
            fault.after("staged");
            // In-place overwrite of the small, forced witness is intentional: a partial witness is invalid, not rollback.
            record("INTENT "+f.current()+" "+cur+" "+prev); syncDirectory(); fault.after("intent");
            publish.apply(b,previous); b=null; syncDirectory(); fault.after("backup");
            publish.apply(a,primary); a=null; syncDirectory(); fault.after("primary");
            byte[] landed=optional(primary,LIMIT), archived=optional(previous,LIMIT);
            if(!Arrays.equals(landed,candidate)||!Arrays.equals(archived,prior)||!next.equals(decode(landed))) throw hold("divergência pós-publicação");
            record("LIVE "+cur+" "+prev); syncDirectory(); fault.after("live");
            return new View<>(next,cur);
        } finally { if(a!=null) Files.deleteIfExists(a); if(b!=null) Files.deleteIfExists(b); }
    }}
    private void record(String text) throws IOException {
        byte[] bytes=("MF1 "+text+"\n").getBytes(StandardCharsets.US_ASCII);
        try(FileChannel c=FileChannel.open(witness,CREATE,WRITE,TRUNCATE_EXISTING,NOFOLLOW_LINKS)) {
            ByteBuffer b=ByteBuffer.wrap(bytes); while(b.hasRemaining()) c.write(b); c.force(true);
        }
    }
    private Path stage(byte[] bytes) throws IOException {
        Path tmp=Files.createTempFile(primary.getParent(),".mf-profile-",".pending");
        boolean done=false;
        try {
            try(FileChannel c=FileChannel.open(tmp,WRITE,TRUNCATE_EXISTING,NOFOLLOW_LINKS)) {
                ByteBuffer b=ByteBuffer.wrap(bytes); while(b.hasRemaining()) c.write(b); c.force(true);
            }
            if(!Arrays.equals(bytes,optional(tmp,LIMIT))) throw hold("validação do temporário falhou");
            done=true; return tmp;
        } finally { if(!done) Files.deleteIfExists(tmp); }
    }
    private void syncDirectory() throws IOException {
        // Directory handles are not exposed by the Windows NIO provider. The existing witness is always
        // file-forced; both data generations are forced before an atomic same-directory move and checked on open.
        // A whole-directory rollback, volume loss, or broken device write cache requires a world-level backup.
        if(!primary.getFileSystem().supportedFileAttributeViews().contains("posix")) return;
        try(FileChannel c=FileChannel.open(primary.getParent(),READ)) { c.force(true); }
    }
}
