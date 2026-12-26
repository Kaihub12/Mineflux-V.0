package br.com.mineflux.core.world;

import br.com.mineflux.core.world.NexusMigrationJournal.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Portable CAS journal for a NEW Nexus staging only. The caller chooses a trusted existing
 * directory inside the current world's data directory, locks the Minecraft world, and
 * verifies real storage/owner marker/manifest beforehand. No terrain I/O here.
 */
public final class NexusJournalStore {
    private static final String FILE="mineflux_nexus_v2_migration.journal", LOCK=FILE+".lock";
    private static final int MAGIC=0x4d464e32, HASH=32, LIMIT=4096;
    private final Path dir;
    public NexusJournalStore(Path trustedExistingDirectory)throws IOException{
        dir=Objects.requireNonNull(trustedExistingDirectory).toAbsolutePath().normalize();
        checkDir();
    }
    private void checkDir()throws IOException{
        // Do not follow directory symlinks. Missing/unreadable paths are not evidence of virgin storage.
        for(Path p=dir;p!=null;p=p.getParent()){
            var a=Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!a.isDirectory()||a.isSymbolicLink())throw new IOException("untrusted journal directory");
        }
    }
    private Path file(){return dir.resolve(FILE);}
    private static byte[] hash(byte[] b){
        try{return MessageDigest.getInstance("SHA-256").digest(b);}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static byte[] encode(Snapshot s)throws IOException{
        var bytes=new ByteArrayOutputStream();
        try(var o=new DataOutputStream(bytes)){
            o.writeInt(MAGIC);o.writeInt(NexusMigrationJournal.FORMAT);
            o.writeUTF(s.world().toString());o.writeUTF(s.nonce().toString());
            o.writeUTF(s.plan().dimension());o.writeInt(s.plan().layout());o.writeUTF(s.plan().digest());o.writeInt(s.plan().sectors());
            o.writeUTF(s.origin().name());o.writeUTF(s.backupDigest());o.writeUTF(s.ledgerDigest());o.writeUTF(s.phase().name());
            o.writeUTF(s.verification().name());o.writeInt(s.committed());o.writeInt(s.verified());o.writeUTF(s.reason().name());
        }
        byte[] body=bytes.toByteArray(),sum=hash(body);
        bytes.write(sum);return bytes.toByteArray();
    }
    private static Snapshot decode(byte[] all)throws IOException{
        if(all.length<=HASH||all.length>LIMIT)throw new IOException("journal size");
        byte[] body=Arrays.copyOf(all,all.length-HASH),sum=Arrays.copyOfRange(all,all.length-HASH,all.length);
        if(!MessageDigest.isEqual(hash(body),sum))throw new IOException("journal checksum");
        try(var i=new DataInputStream(new ByteArrayInputStream(body))){
            if(i.readInt()!=MAGIC||i.readInt()!=NexusMigrationJournal.FORMAT)throw new IOException("journal format");
            UUID world=uuid(i.readUTF()),nonce=uuid(i.readUTF());
            var plan=new Plan(i.readUTF(),i.readInt(),i.readUTF(),i.readInt());
            var s=new Snapshot(world,nonce,plan,Origin.valueOf(i.readUTF()),i.readUTF(),i.readUTF(),Phase.valueOf(i.readUTF()),
                    Verification.valueOf(i.readUTF()),i.readInt(),i.readInt(),HoldReason.valueOf(i.readUTF()));
            if(i.read()!=-1||!Arrays.equals(all,encode(s)))throw new IOException("noncanonical journal");
            return s;
        }catch(IllegalArgumentException|NullPointerException e){throw new IOException("invalid journal",e);}
    }
    private static UUID uuid(String s){
        UUID id=UUID.fromString(s);if(!id.toString().equals(s))throw new IllegalArgumentException("uuid");return id;
    }
    /** Only truly missing file is ABSENT. A malformed file/unknown format/IO error throws. */
    public Optional<Snapshot> read()throws IOException{
        checkDir();
        Path p=file();
        BasicFileAttributes a;
        try{a=Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);}
        catch(NoSuchFileException e){return Optional.empty();}
        if(!a.isRegularFile()||a.isSymbolicLink()||a.size()<=HASH||a.size()>LIMIT)throw new IOException("untrusted journal file");
        try(var in=Files.newInputStream(p,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){
            byte[] b=in.readNBytes(LIMIT+1);if(b.length>LIMIT)throw new IOException("journal length");return Optional.of(decode(b));
        }
    }
    private static void put(FileChannel out,Snapshot s)throws IOException{
        ByteBuffer buffer=ByteBuffer.wrap(encode(s));while(buffer.hasRemaining())out.write(buffer);out.force(true);
    }
    @FunctionalInterface private interface IO<T>{T run()throws IOException;}
    private <T>T locked(IO<T> f)throws IOException{
        checkDir();
        Path lockFile=dir.resolve(LOCK);
        try{
            var a=Files.readAttributes(lockFile,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!a.isRegularFile()||a.isSymbolicLink())throw new IOException("untrusted lock file");
        }catch(NoSuchFileException absent){ /* create a real lock file */ }
        try(var channel=FileChannel.open(lockFile,StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);
            var lock=channel.tryLock()){
            if(lock==null)throw new IOException("journal writer busy");
            return f.run();
        }catch(OverlappingFileLockException e){throw new IOException("journal writer busy",e);}
    }
    private void verifyWritten(Snapshot expected)throws IOException{
        if(!read().orElseThrow(()->new IOException("missing written journal")).equals(expected))
            throw new IOException("journal readback diverged");
    }
    /** Initial journal created with CREATE_NEW, forced and read back BEFORE world writes.
     * Crash during CREATE_NEW leaves a malformed journal -> HOLD, not a fresh reservation. */
    public Snapshot reserve(NexusWorldContract.Evidence evidence,Plan plan,UUID ownerNonce,DiscoveryMigrationLedger.Source ledger)throws IOException{
        // Do not accept independently constructed records as new reservations.
        Snapshot s=NexusMigrationJournal.reserve(evidence,plan,ownerNonce,ledger);
        return locked(()->{
            if(read().isPresent())throw new FileAlreadyExistsException(FILE);
            try(var out=FileChannel.open(file(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){put(out,s);}
            verifyWritten(s);return s;
        });
    }
    /** Exact CAS; no replacement of an unknown journal, no fallback to non-atomic rename.
     * File content is forced; caller also requires chunk durability and owner-marker proof.
     * Losing a filesystem directory entry on abrupt power loss must yield HOLD when storage is occupied.
     */
    public boolean compareAndSet(Snapshot expected,Snapshot next)throws IOException{
        if(!NexusMigrationJournal.legalTransition(expected,next))throw new IOException("illegal transition");
        return locked(()->{
            Optional<Snapshot> real=read();if(real.isEmpty()||!real.get().equals(expected))return false;
            if(expected.equals(next))return true;
            Path candidate=Files.createTempFile(dir,".mineflux_nexus_journal_",".tmp");
            try{
                try(var out=FileChannel.open(candidate,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING,LinkOption.NOFOLLOW_LINKS)){put(out,next);}
                // Recheck read identity prior to replace; cooperative lock also covers other writers.
                if(!read().orElseThrow(()->new IOException("journal removed")).equals(expected))return false;
                Files.move(candidate,file(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                verifyWritten(next);return true;
            }finally{Files.deleteIfExists(candidate);}
        });
    }
}
