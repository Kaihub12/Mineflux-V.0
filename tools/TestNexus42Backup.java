import br.com.mineflux.core.world.Nexus42Backup;
import java.nio.file.*;import java.nio.channels.FileChannel;import java.io.IOException;import java.util.Arrays;
import static java.nio.file.StandardOpenOption.*;
public class TestNexus42Backup{
 public static int checks=0; static void check(boolean x){checks++;if(!x)throw new AssertionError(checks);}
 interface IO{void call()throws IOException;} static void fail(IO a)throws IOException{try{a.call();}catch(IOException e){checks++;return;}throw new AssertionError("unexpected success");}
 static Path world(Path r,String name)throws IOException{Path w=r.resolve(name);Files.createDirectories(w.resolve("data"));Files.createDirectories(w.resolve("region"));
  Files.writeString(w.resolve("level.dat"),"synthetic test");Files.writeString(w.resolve("session.lock"),"lock");Files.write(w.resolve("region/r.0.0.mca"),new byte[]{1,2,3});return w;}
 public static void main(String[] args)throws IOException{
  Path root=Files.createTempDirectory(Path.of(args[0]),"backup-fixture-"),w=world(root,"world");
  byte[] old=Files.readAllBytes(w.resolve("region/r.0.0.mca"));fail(()->Nexus42Backup.verify(w));check(!Files.exists(w.resolve("data/mineflux_nexus42.prepare")));
  try(var c=FileChannel.open(w.resolve("session.lock"),WRITE);var lock=c.lock()){fail(()->Nexus42Backup.createOffline(w));check(!Files.exists(w.resolve("data/mineflux_nexus42.prepare")));}
  var v=Nexus42Backup.createOffline(w);check(v.files()==3);check(v.digest().length()==64);check(Arrays.equals(old,Files.readAllBytes(w.resolve("region/r.0.0.mca"))));
  check(Arrays.equals(old,Files.readAllBytes(v.snapshot().resolve("region/r.0.0.mca"))));check(Nexus42Backup.verify(w).equals(v));fail(()->Nexus42Backup.createOffline(w));
  Path other=world(root,"other");fail(()->Nexus42Backup.verify(other));Files.writeString(v.snapshot().resolve("region/r.0.0.mca"),"bad");fail(()->Nexus42Backup.verify(w));
  check(Arrays.equals(old,Files.readAllBytes(w.resolve("region/r.0.0.mca"))));Path linked=world(root,"linked");Files.createSymbolicLink(linked.resolve("region/foreign"),other.resolve("region/r.0.0.mca"));
  fail(()->Nexus42Backup.createOffline(linked));fail(()->Nexus42Backup.verify(linked));check(Files.readString(other.resolve("level.dat")).equals("synthetic test"));
  System.out.println("NEXUS42_BACKUP_OK "+checks+" checks; synthetic files; real OS lock/force/copy/hash");
 }
}
