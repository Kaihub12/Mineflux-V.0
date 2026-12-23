import br.com.mineflux.core.HubStorageProtection;
import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;

/** Filesystem-only fixtures. No server, save, or Minecraft/NeoForge runtime is involved. */
public final class HubStorageProtectionTest {
    static void check(boolean yes,String detail){if(!yes)throw new AssertionError(detail);}
    public static void main(String[] args)throws IOException {
        Path temp=Files.createTempDirectory("mineflux-storage-probe").toRealPath();
        try {
            Path missing=temp.resolve("absent");
            check(HubStorageProtection.virginStorage(missing)&&Files.notExists(missing),"absent path was not pristine or was created");
            Path empty=Files.createDirectory(temp.resolve("empty"));
            check(HubStorageProtection.virginStorage(empty),"empty directory was not pristine");
            for(String d:new String[]{"data","region","entities","poi"})Files.createDirectory(empty.resolve(d));
            check(HubStorageProtection.virginStorage(empty),"empty storage folders were not pristine");
            // Existence alone is enough to reject metadata; its NBT validity/value is immaterial.
            Path state=empty.resolve("data/mineflux_hub.dat");
            Files.createFile(state);
            check(!HubStorageProtection.virginStorage(empty)&&Files.size(state)==0,"empty/unknown metadata failed closed");
            Files.delete(state);
            Files.writeString(state,"synthetic unreadable metadata");
            check(!HubStorageProtection.virginStorage(empty)&&Files.readString(state).equals("synthetic unreadable metadata"),
                    "unreadable metadata was treated as pristine or changed");
            Files.delete(state);
            for(String kind:new String[]{"region","entities","poi"}){
                Path contents=Files.writeString(empty.resolve(kind).resolve("r.0.0.mca"),"synthetic "+kind);
                check(!HubStorageProtection.virginStorage(empty)&&Files.readString(contents).equals("synthetic "+kind),
                        kind+" storage alone was treated as pristine or changed");
                Files.delete(contents);
            }
            check(HubStorageProtection.virginStorage(empty),"empty directories after returning fixtures to empty");
            Path nonDirectory=Files.writeString(temp.resolve("not-a-dir"),"unrelated");
            check(!HubStorageProtection.virginStorage(nonDirectory)&&Files.readString(nonDirectory).equals("unrelated"),"non-directory root accepted");
            for(String kind:new String[]{"data","region","entities","poi"}){
                Path candidate=empty.resolve(kind);
                Files.delete(candidate);
                Files.writeString(candidate,"not a directory");
                check(!HubStorageProtection.virginStorage(empty)&&Files.readString(candidate).equals("not a directory"),kind+" wrong type accepted");
                Files.delete(candidate);Files.createDirectory(candidate);
            }

            Path linkedDir=temp.resolve("symlink-root"),outside=Files.createDirectory(temp.resolve("outside"));
            boolean links=false;
            try{Files.createSymbolicLink(linkedDir,outside);links=true;}
            catch(UnsupportedOperationException|FileSystemException unsupported){
                System.out.println("HubStorageProtectionTest: symlink cases NOT EXECUTED: filesystem/permissions unavailable.");
            }
            if(links){
                check(!HubStorageProtection.virginStorage(linkedDir),"directory symlink root accepted");
                for(String kind:new String[]{"data","region","entities","poi"}){
                    Path candidate=empty.resolve(kind);
                    Files.delete(candidate);Files.createSymbolicLink(candidate,outside);
                    check(!HubStorageProtection.virginStorage(empty)&&Files.isSymbolicLink(candidate),kind+" directory symlink accepted");
                    Files.delete(candidate);Files.createDirectory(candidate);
                }
                Files.createSymbolicLink(state,temp.resolve("does-not-exist"));
                check(!HubStorageProtection.virginStorage(empty)&&Files.isSymbolicLink(state),"dangling metadata symlink accepted");
                Files.delete(state);
                try(var files=Files.list(outside)){check(files.findAny().isEmpty(),"external target touched");}
            }
            System.out.println("HubStorageProtectionTest OK: missing, empty, metadata, isolated region/entities/poi, file types"+(links?", symlinks":"")+".");
        } finally {
            try(var walk=Files.walk(temp)){for(Path f:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}
        }
    }
}
