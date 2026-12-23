package br.com.mineflux.core;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;

/** Read-only filesystem predicate: an absent or empty private HUB is distinct from unknown storage. */
public final class HubStorageProtection {
    private HubStorageProtection(){}
    public static boolean virginStorage(Path dir) throws IOException {
        // NOFOLLOW and readAttributes distinguish missing from unreadable; never treat an I/O error as empty.
        if(!directoryOrAbsent(dir) || !directoryOrAbsent(dir.resolve("data")))return false;
        // A zero-valued/malformed state file is not evidence of a new map.
        if(exists(dir.resolve("data").resolve("mineflux_hub.dat")))return false;
        for(String sub:new String[]{"region","entities","poi"}){
            Path d=dir.resolve(sub);
            if(!directoryOrAbsent(d))return false;
            try(var files=Files.newDirectoryStream(d)){ if(files.iterator().hasNext())return false; }
            catch(NoSuchFileException missing){ /* genuinely absent */ }
            catch(DirectoryIteratorException e){throw e.getCause();}
        }
        return true;
    }
    private static boolean directoryOrAbsent(Path p)throws IOException{
        try{return Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).isDirectory();}
        catch(NoSuchFileException absent){return true;}
    }
    private static boolean exists(Path p)throws IOException{
        try{Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);return true;}
        catch(NoSuchFileException absent){return false;}
    }
}
