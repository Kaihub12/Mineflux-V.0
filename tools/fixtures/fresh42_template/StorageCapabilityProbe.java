import java.io.*;import java.nio.*;import java.nio.file.*;import java.nio.file.attribute.*;import java.nio.channels.*;import java.util.*;
/** Java 21 standalone, no Minecraft installation or admin rights. Tests the CURRENT NIO primitives
 * on this checkout's actual FileStore in a new empty disposable sibling directory only.
 * Windows junction/reparse handling and true power-loss durability are NOT proven by successful calls.
 * Exit 3 on unsupported primitives, never downgrade/fabricate durable storage. */
public class StorageCapabilityProbe {
 interface Probe{void run()throws Exception;} static int failures;
 static void probe(String id,Probe p){try{p.run();System.out.println("PASS "+id);}catch(Exception e){failures++;System.out.println("HOLD "+id+" "+e.getClass().getSimpleName()+" "+e.getMessage());}}
 static void need(boolean x)throws IOException{if(!x)throw new IOException("expected primitive unavailable");}
 static void force(Path path)throws Exception{try(var c=FileChannel.open(path,StandardOpenOption.READ)){c.force(true);}}
 public static void main(String[] args)throws Exception{
  Path parent=Path.of(args[0]).toAbsolutePath().normalize();if(!Files.isDirectory(parent)||Files.isSymbolicLink(parent))throw new IOException("explicit existing CI scratch directory required");
  Path root=Files.createTempDirectory(parent,"mineflux-storage-probe-");Path world=Files.createDirectory(root.resolve("new")),vault=Files.createDirectory(root.resolve("vault"));
  System.out.println("MINEFLUX_STORAGE os="+System.getProperty("os.name")+" java="+System.getProperty("java.version")+" fs="+Files.getFileStore(root).type());
  probe("stableDirectoryIdentity",()->{var a=Files.readAttributes(world,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).fileKey();var b=Files.readAttributes(world,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).fileKey();need(a!=null&&a.equals(b));var renamed=root.resolve("moved");Files.move(world,renamed);try{need(a.equals(Files.readAttributes(renamed,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).fileKey()));}finally{Files.move(renamed,world);}});
  probe("directoryFlush",()->{force(world);force(vault);force(root);});
  Path f=vault.resolve("fresh");probe("CREATE_NEW_positive_and_reject",()->{try(var c=FileChannel.open(f,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){c.write(ByteBuffer.wrap(new byte[]{11,23}));c.force(true);}try{Files.createFile(f);throw new IOException("file unexpectedly overwritten");}catch(FileAlreadyExistsException expected){}need(Arrays.equals(Files.readAllBytes(f),new byte[]{11,23}));});
  probe("hardLinkNoReplaceSameVolume",()->{var to=world.resolve("link");Files.createLink(to,f);try{need(Files.isSameFile(to,f));try{Files.createLink(to,f);throw new IOException("target unexpectedly overwritten");}catch(FileAlreadyExistsException expected){}}finally{Files.deleteIfExists(to);}});
  probe("exclusiveNativeFileLock",()->{var guard=world.resolve("session.lock");try(var one=FileChannel.open(guard,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);var l=one.tryLock();var two=FileChannel.open(guard,StandardOpenOption.WRITE)){need(l!=null&&l.isValid());try{var other=two.tryLock();need(other==null);}catch(OverlappingFileLockException expected){}}});
  for(Path x:List.of(world.resolve("session.lock"),f,world,vault,root))Files.deleteIfExists(x);
  System.out.println("FRESH42_STORAGE "+(failures==0?"PRIMITIVES_AVAILABLE_NOT_FULL_DURABILITY":"UNSUPPORTED_QUARANTINE")+" unmet="+failures);
  if(failures>0)System.exit(3);
 }
}
