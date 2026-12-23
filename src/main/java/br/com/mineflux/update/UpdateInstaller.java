package br.com.mineflux.update;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.jar.Manifest;
import java.util.zip.ZipFile;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

/** Standalone JDK-only swap helper. It runs a copy of the already installed mod, never the download. */
public final class UpdateInstaller {
    private static final String ROOT = ".mineflux-update", INCOMING = "incoming.jar", HELPER = "installed-helper.jar";
    private static final String TX = "txn-[0-9a-fA-F-]{36}";
    private UpdateInstaller() {}
    private static void require(boolean ok) throws IOException { if (!ok) throw new IOException("Unsafe or unavailable update transaction"); }

    private static Path checked(Path p) throws IOException {
        for (Path part : p) require(!part.toString().equals(".."));
        p = p.toAbsolutePath().normalize();
        require(p.toRealPath().equals(p)); // Also excludes symlink/junction ancestors; never resolve through them to install.
        return p;
    }
    private static Path directory(Path p) throws IOException {
        p = checked(p); require(Files.isDirectory(p, NOFOLLOW_LINKS)); return p;
    }
    private static Path file(Path p) throws IOException {
        p = checked(p); require(Files.isRegularFile(p, NOFOLLOW_LINKS)); return p;
    }
    private static Path root(Path gameDir) throws IOException {
        Path root = directory(gameDir).resolve(ROOT);
        try { Files.createDirectory(root); } catch (FileAlreadyExistsException ignored) {}
        return directory(root);
    }
    public static Path stagedDestination(Path gameDir) throws IOException {
        return Files.createDirectory(root(gameDir).resolve("txn-" + UUID.randomUUID())).resolve(INCOMING);
    }
    private static Path transaction(Path game, Path staged) throws IOException {
        Path tx = directory(file(staged).getParent());
        require(staged.getFileName().toString().equals(INCOMING) && tx.getFileName().toString().matches(TX)
                && tx.getParent().equals(root(game)));
        return tx;
    }
    private static Path target(Path game, Path current) throws IOException {
        Path mods = directory(directory(game).resolve("mods"));
        current = file(current);
        require(current.getParent().equals(mods) && current.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"));
        return current;
    }

    // Shared with the retention guard to recognize a structurally valid MineFlux backup.
    // A digest computed from a backup is not evidence of its original provenance.
    static String installedVersion(Path current, String oldHash) throws IOException {
        long size = Files.size(file(current)); require(size > 0 && size <= UpdateArtifact.MAX_BYTES);
        String version;
        try (ZipFile jar = new ZipFile(current.toFile())) {
            var e=jar.getEntry("META-INF/MANIFEST.MF"); require(e!=null && e.getSize()>0 && e.getSize()<=128*1024);
            try(var in=jar.getInputStream(e)) {
                byte[] bytes=in.readNBytes(128*1024+1); require(bytes.length==e.getSize());
                version=new Manifest(new ByteArrayInputStream(bytes)).getMainAttributes().getValue("Implementation-Version");
            }
        }
        require(version != null && version.matches("[0-9]{1,9}(?:\\.[0-9]{1,9}){2}"));
        UpdateArtifact.validate(current, version, size, oldHash);
        return version;
    }
    private static boolean newer(String next, String old) {
        if (!next.matches("[0-9]{1,9}(?:\\.[0-9]{1,9}){2}")) return false;
        String[] a = next.split("\\."), b = old.split("\\.");
        for (int i=0; i<3; i++) {
            int c = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
            if (c != 0) return c > 0;
        }
        return false;
    }
    private static void sync(Path p) throws IOException {
        try (FileChannel ch = FileChannel.open(p, WRITE, NOFOLLOW_LINKS)) { ch.force(true); }
    }
    // Some platforms cannot fsync directories. Failure here must not undo an already atomic replacement.
    private static void syncDir(Path p) {
        try (FileChannel ch = FileChannel.open(p, READ, NOFOLLOW_LINKS)) { ch.force(true); } catch (IOException | UnsupportedOperationException ignored) {}
    }

    /** The worker prepares; the UI explicitly commits only if still in the safe title-screen state. */
    public static final class Prepared {
        private final Process child;
        private final boolean relaunch;
        private boolean done;
        private Prepared(Process p,boolean auto) { this.child=p; this.relaunch=auto; }
        public boolean relaunch() { return relaunch; }
        public synchronized void commit() throws IOException {
            require(!done && child.isAlive()); done=true;
            try {
                child.getOutputStream().write('C'); child.getOutputStream().flush();
            } catch(IOException e) { child.destroyForcibly(); throw e; }
            try { child.getOutputStream().close(); } catch(IOException ignored) {}
        }
        public synchronized void abort() {
            if(done) return;
            done=true;
            try { child.getOutputStream().close(); } catch(IOException ignored) {}
            child.destroy();
        }
    }
    /** Background worker only; READY is not permission to install. */
    public static Prepared prepare(Path game, Path current, Path staged, String version, long size, String hash) throws IOException {
        game = directory(game); current = target(game, current); staged = file(staged);
        Path tx = transaction(game, staged);
        String oldHash = UpdateArtifact.sha256(current);
        require(newer(version, installedVersion(current, oldHash)));
        UpdateArtifact.validate(staged, version, size, hash);
        Path helper = tx.resolve(HELPER);
        Files.copy(current, helper); require(UpdateArtifact.sha256(file(helper)).equals(oldHash));
        String exe = System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows") ? "java.exe" : "java";
        Path java = Path.of(System.getProperty("java.home"), "bin", exe);
        require(Files.isRegularFile(java) && Files.isExecutable(java));
        ProcessHandle parent = ProcessHandle.current();
        var command = List.of(java.toString(), "-cp", helper.toString(), UpdateInstaller.class.getName(),
                Long.toString(parent.pid()), game.toString(), current.getFileName().toString(), tx.getFileName().toString(),
                version, Long.toString(size), hash, oldHash);
        ProcessBuilder pb = new ProcessBuilder(command).directory(tx.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
        for (String key : List.of("JDK_JAVA_OPTIONS","JAVA_TOOL_OPTIONS","_JAVA_OPTIONS","CLASSPATH")) pb.environment().remove(key);
        Process child = pb.start();
        try {
            var ready = CompletableFuture.supplyAsync(() -> {
                try (var r = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.US_ASCII))) { return r.readLine(); }
                catch (IOException e) { return null; }
            });
            String status = ready.get(30, TimeUnit.SECONDS);
            require("READY_PRISM".equals(status) || "READY_MANUAL".equals(status));
            return new Prepared(child, "READY_PRISM".equals(status));
        } catch (InterruptedException e) { child.destroyForcibly(); Thread.currentThread().interrupt(); throw new IOException("Interrupted before update",e); }
          catch (TimeoutException | ExecutionException | IOException e) { child.destroyForcibly(); throw new IOException("Update helper did not become ready",e); }
    }

    public static boolean launch(Path game, Path current, Path staged, String version, long size, String hash) throws IOException {
        Prepared ready=prepare(game,current,staged,version,size,hash);
        ready.commit(); return ready.relaunch();
    }

    // Backup never leaves the transaction. A crash during the swap leaves exactly the old OR the new .jar in mods.
    // A filesystem without an atomic overwrite does not get an unsafe delete-then-rename fallback.
    static void install(Path game, Path current, Path staged, String version, long size, String hash, String oldHash) throws IOException {
        Path tx = transaction(game, staged); current = target(game,current);
        require(newer(version, installedVersion(current, oldHash)));
        UpdateArtifact.validate(staged, version, size, hash);
        Path backup = tx.resolve("previous.jar"); Files.copy(current, backup); sync(backup);
        require(UpdateArtifact.sha256(file(backup)).equals(oldHash)); syncDir(tx);
        Path incoming = Files.createTempFile(current.getParent(), ".mineflux-new-", ".tmp");
        try {
            Files.copy(staged, incoming, REPLACE_EXISTING); sync(incoming);
            UpdateArtifact.validate(incoming, version, size, hash);
            require(UpdateArtifact.sha256(target(game,current)).equals(oldHash));
            Files.move(incoming, current, ATOMIC_MOVE, REPLACE_EXISTING);
            // All bytes were validated immediately before the single atomic operation. Restore backup on a failed recheck.
            try { UpdateArtifact.validate(current, version, size, hash); }
            catch (IOException verification) {
                Path undo = Files.createTempFile(current.getParent(), ".mineflux-undo-", ".tmp");
                try {
                    Files.copy(file(backup), undo, REPLACE_EXISTING); sync(undo);
                    require(UpdateArtifact.sha256(file(undo)).equals(oldHash)); target(game,current);
                    Files.move(undo,current,ATOMIC_MOVE,REPLACE_EXISTING); syncDir(current.getParent());
                } finally { Files.deleteIfExists(undo); }
                throw verification;
            }
            syncDir(current.getParent());
        } finally { Files.deleteIfExists(incoming); }
    }

    private record Prism(Path exe,Path root,String id) {
        Process start() throws IOException {
            return new ProcessBuilder(exe.toString(),"--dir",root.toString(),"--launch",id)
                    .redirectInput(ProcessBuilder.Redirect.from(new File(System.getProperty("os.name","").startsWith("Windows") ? "NUL" : "/dev/null")))
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        }
    }
    /** Only an actual Prism ancestor plus its unambiguous instance layout allows automatic launch. No JVM arguments/tokens. */
    private static Optional<Prism> prism(Path gameDir, ProcessHandle minecraft) {
        try {
            Path mc = directory(gameDir), inst = mc.getParent();
            if (inst == null || !(mc.endsWith(".minecraft") || mc.endsWith("minecraft"))) return Optional.empty();
            Path instances = inst.getParent(); if (instances == null || !instances.endsWith("instances")) return Optional.empty();
            String id = inst.getFileName().toString();
            if (!id.matches("[\\p{L}0-9_][\\p{L}0-9_. -]{0,127}")) return Optional.empty();
            file(inst.resolve("instance.cfg"));
            Path prismRoot = directory(instances.getParent()), config = file(prismRoot.resolve("prismlauncher.cfg"));
            if (Files.size(config)>1024*1024) return Optional.empty();
            try (var lines=Files.lines(config)) {
                if (lines.map(String::trim).anyMatch(s -> {
                    int eq=s.indexOf('='); if(eq<0) return false;
                    String key=s.substring(0,eq).trim(), value=s.substring(eq+1).trim();
                    return key.equalsIgnoreCase("InstanceDir") && !value.equals("instances")
                            || key.equalsIgnoreCase("AdditionalInstanceDirs") && !(value.isEmpty() || value.equals("[]"));
                })) return Optional.empty();
            }
            Optional<ProcessHandle> ancestor=minecraft.parent();
            for(int n=0;n<5 && ancestor.isPresent();n++) {
                var proc=ancestor.get(); var command=proc.info().command();
                if(command.isPresent()) {
                    Path exe=Path.of(command.get());
                    if (exe.isAbsolute() && Set.of("prismlauncher","prismlauncher.exe").contains(exe.getFileName().toString().toLowerCase(Locale.ROOT))) {
                        exe=file(exe);
                        if(Files.isExecutable(exe)) return Optional.of(new Prism(exe,prismRoot,id));
                    }
                }
                ancestor=proc.parent();
            }
        } catch(Exception ignored) {}
        return Optional.empty();
    }
    public static boolean supportsRelaunch(Path gameDir) { return prism(gameDir,ProcessHandle.current()).isPresent(); }

    private static void result(Path tx,String text) throws IOException {
        Files.writeString(directory(tx).resolve("result.txt"),text+"\n",StandardCharsets.UTF_8, CREATE_NEW, WRITE);
    }
    public static void main(String[] a) {
        Path tx=null; String result=null;
        try {
            require(a.length==8 && a[3].matches(TX));
            ProcessHandle minecraft=ProcessHandle.current().parent().orElseThrow();
            require(minecraft.pid()==Long.parseLong(a[0]));
            Path game=directory(Path.of(a[1]));
            Path base=Path.of(a[2]); require(!base.isAbsolute() && base.getNameCount()==1);
            Path current=target(game, game.resolve("mods").resolve(base));
            Path staged=root(game).resolve(a[3]).resolve(INCOMING);
            tx=transaction(game,staged);
            Path self=Path.of(UpdateInstaller.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            require(file(self).equals(file(tx.resolve(HELPER))) && UpdateArtifact.sha256(self).equals(a[7]));
            long size=Long.parseLong(a[5]);
            try (FileChannel ch=FileChannel.open(root(game).resolve("install.lock"),CREATE,WRITE,NOFOLLOW_LINKS);
                 var lock=ch.tryLock()) {
                require(lock!=null && lock.isValid());
                require(newer(a[4],installedVersion(current,a[7])));
                UpdateArtifact.validate(staged,a[4],size,a[6]);
                var relaunch=prism(game,minecraft);
                System.out.println(relaunch.isPresent() ? "READY_PRISM" : "READY_MANUAL"); System.out.flush();
                // EOF, lost UI or timeout before explicit consent never arms the update.
                int commit=CompletableFuture.supplyAsync(() -> {
                    try { return System.in.read(); } catch(IOException ignored) { return -1; }
                }).get(90,TimeUnit.SECONDS);
                if(commit!='C') return;
                result="FAILED_NO_RELAUNCH";
                minecraft.onExit().get(5,TimeUnit.MINUTES);
                install(game,current,staged,a[4],size,a[6],a[7]);
                result="INSTALLED_REOPEN_LAUNCHER";
                // Only the exact already-verified incoming payload is discarded. Preserve the backup.
                try { if (UpdateArtifact.sha256(file(staged)).equals(a[6])) Files.delete(staged); } catch(IOException ignored) {}
                if(relaunch.isPresent()) { relaunch.get().start(); result="INSTALLED_SENT_TO_PRISM"; }
            }
        } catch(Exception ignored) { /* Deliberately never log JVM arguments, paths or auth state. */ }
        if(tx!=null && result!=null) try { result(tx,result); } catch(IOException ignored) {}
    }
}
