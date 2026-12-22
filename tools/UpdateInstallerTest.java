package br.com.mineflux.update;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.*;

/** No launcher, game, network or real installation is used. Only temporary fixtures and a disposable Java process. */
public final class UpdateInstallerTest {
    static final String V = "0.49.0", OLD = "0.48.0";
    static void require(boolean ok) { if(!ok) throw new AssertionError(); }
    interface IO { void run() throws Exception; }
    static void reject(IO f) throws Exception {
        try { f.run(); } catch(IOException expected) { return; }
        throw new AssertionError("Invalid update accepted");
    }
    static void put(JarOutputStream out,String name,byte[] data) throws IOException {
        out.putNextEntry(new JarEntry(name)); out.write(data); out.closeEntry();
    }
    static void jar(Path p,String version) throws IOException {
        String toml = """
                modLoader="javafml"
                loaderVersion="[4,)"
                [[mods]]
                modId="mineflux"
                version="%s"
                [[dependencies.mineflux]]
                modId="minecraft"
                type="required"
                versionRange="[1.21.1,1.21.2)"
                side="BOTH"
                [[dependencies.mineflux]]
                modId="neoforge"
                type="required"
                versionRange="[21.1,)"
                side="BOTH"
                """.formatted(version);
        var mf=new Manifest(); mf.getMainAttributes().putValue("Manifest-Version","1.0");
        mf.getMainAttributes().putValue("Implementation-Version",version);
        try(var out=new JarOutputStream(Files.newOutputStream(p,StandardOpenOption.CREATE_NEW),mf)) {
            put(out,"META-INF/neoforge.mods.toml",toml.getBytes(StandardCharsets.UTF_8));
            String path="br/com/mineflux/update/";
            for(String cl: List.of("UpdateInstaller","UpdateInstaller$Prism","UpdateInstaller$Prepared","UpdateArtifact")) {
                String resource=path+cl+".class";
                try(var in=Objects.requireNonNull(UpdateInstaller.class.getResourceAsStream("/"+resource))) {
                    byte[] bytes=in.readAllBytes();
                    put(out,resource,bytes);
                    if(cl.equals("UpdateArtifact")) put(out,"br/com/mineflux/MineFlux.class",bytes);
                }
            }
        }
    }
    record Fixture(Path game,Path current,Path staged,String old,String hash,long size) {
        static Fixture make(Path home) throws IOException {
            Path game=Files.createTempDirectory(home,"game "); Path current=Files.createDirectory(game.resolve("mods")).resolve("mineflux-first.jar");
            Path staged=UpdateInstaller.stagedDestination(game);
            jar(current,OLD); jar(staged,V);
            return new Fixture(game,current,staged,UpdateArtifact.sha256(current),UpdateArtifact.sha256(staged),Files.size(staged));
        }
        void go(String oldHash,String hash) throws IOException { UpdateInstaller.install(game,current,staged,V,size,hash,oldHash); }
        void unchanged() throws IOException { require(UpdateArtifact.sha256(current).equals(old)); }
        void applied() throws IOException {
            require(UpdateArtifact.sha256(current).equals(hash)); require(UpdateArtifact.sha256(staged.resolveSibling("previous.jar")).equals(old));
            try(var files=Files.list(game.resolve("mods"))) { require(files.count()==1); }
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length>0) {
            Path game=Path.of(args[0]), current=Path.of(args[1]), staged=Path.of(args[2]);
            String old=UpdateArtifact.sha256(current);
            var prepared=UpdateInstaller.prepare(game,current,staged,V,Files.size(staged),UpdateArtifact.sha256(staged));
            require(!prepared.relaunch());
            if(args.length>3) {
                if(args[3].equals("abort")) prepared.abort();
                return; // "eof" also exercises loss of parent before consent
            }
            prepared.commit();
            require(UpdateArtifact.sha256(current).equals(old)); // helper is live but cannot swap while parent is running
            return;
        }
        Path home=Files.createTempDirectory("MineFlux installer QA ").toRealPath();
        try {
            var good=Fixture.make(home); good.go(good.old,good.hash); good.applied();
            var bad=Fixture.make(home);
            reject(()->bad.go("0".repeat(64),bad.hash)); bad.unchanged();
            reject(()->bad.go(bad.old,"0".repeat(64))); bad.unchanged();
            reject(()->UpdateInstaller.install(bad.game,bad.current,bad.staged,OLD,bad.size,bad.hash,bad.old)); bad.unchanged();
            Path elsewhere=Files.copy(bad.current,home.resolve("outside.jar"));
            reject(()->UpdateInstaller.install(bad.game,elsewhere,bad.staged,V,bad.size,bad.hash,bad.old)); bad.unchanged();
            reject(()->UpdateInstaller.install(bad.game,bad.game.resolve("mods/../mods").resolve(bad.current.getFileName()),bad.staged,V,bad.size,bad.hash,bad.old));
            Path wrongStage=Files.copy(bad.staged,home.resolve("incoming.jar"));
            reject(()->UpdateInstaller.install(bad.game,bad.current,wrongStage,V,bad.size,bad.hash,bad.old));bad.unchanged();
            // A reserved backup must never be replaced or deleted just because an install is retried.
            Path reserved=bad.staged.resolveSibling("previous.jar"); Files.writeString(reserved,"keep");
            reject(()->bad.go(bad.old,bad.hash)); bad.unchanged(); require(Files.readString(reserved).equals("keep"));
            try {
                Path link=Files.createSymbolicLink(bad.current.resolveSibling("linked.jar"),elsewhere);
                reject(()->UpdateInstaller.install(bad.game,link,bad.staged,V,bad.size,bad.hash,bad.old));
                Path game=Files.createTempDirectory(home,"linked stage ");
                Files.createSymbolicLink(game.resolve(".mineflux-update"),home);
                reject(()->UpdateInstaller.stagedDestination(game));
            } catch(UnsupportedOperationException|FileSystemException noSymlinks) { System.out.println("Symlink fixtures unavailable"); }
            var process=Fixture.make(home);
            String javaExec=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name","").startsWith("Windows")?"java.exe":"java").toString();
            for(String cancel:List.of("abort","eof")) {
                var skip=Fixture.make(home);
                Process p=new ProcessBuilder(javaExec,"-ea","-cp",System.getProperty("java.class.path"),UpdateInstallerTest.class.getName(),
                        skip.game.toString(),skip.current.toString(),skip.staged.toString(),cancel).inheritIO().start();
                require(p.waitFor(45,TimeUnit.SECONDS) && p.exitValue()==0);
                // Wait for the copy/helper to relinquish its transaction lock, proving it has seen EOF.
                try(var lock=java.nio.channels.FileChannel.open(skip.game.resolve(".mineflux-update/install.lock"),StandardOpenOption.WRITE)) {
                    boolean free=false;
                    for(int n=0;n<100 && !free;n++) {
                        try(var testLock=lock.tryLock()) { free=testLock!=null; }
                        if(!free) Thread.sleep(40);
                    }
                    require(free);
                }
                skip.unchanged(); require(Files.notExists(skip.staged.resolveSibling("previous.jar"))
                        && Files.notExists(skip.staged.resolveSibling("result.txt")));
            }
            Process fake=new ProcessBuilder(javaExec,"-ea","-cp",System.getProperty("java.class.path"),UpdateInstallerTest.class.getName(),
                    process.game.toString(),process.current.toString(),process.staged.toString()).inheritIO().start();
            require(fake.waitFor(45,TimeUnit.SECONDS) && fake.exitValue()==0);
            Path status=process.staged.resolveSibling("result.txt");
            for(int n=0;n<100 && (!Files.exists(status) || Files.size(status)==0);n++) Thread.sleep(100);
            require(Files.readString(status).trim().equals("INSTALLED_REOPEN_LAUNCHER")); process.applied();
            System.out.println("UpdateInstallerTest OK: atomic install, backup, refusal, READY/COMMIT, cancel & EOF, parent/helper handoff, manual reopening.");
        } finally {
            try(var paths=Files.walk(home)) { for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); }
        }
    }
}
