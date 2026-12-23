package br.com.mineflux.client;

import br.com.mineflux.MineFlux;
import br.com.mineflux.update.ReleaseFeed;
import br.com.mineflux.update.UpdateArtifact;
import br.com.mineflux.update.UpdateInstaller;
import br.com.mineflux.update.UpdateTransactionPruner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

/** Client-only. Checks metadata once per launch. Only the confirmation button can start a download. */
final class MineFluxUpdater {
    private static final System.Logger LOG = System.getLogger("MineFlux/Updater");
    private static boolean checked;
    // Main-thread state. A response received during play waits quietly for a safe title screen.
    private static Offer pending;
    private static Path failedTransaction;
    private static boolean acknowledgedFailure;
    private MineFluxUpdater() {}

    record Local(Path game, Path jar, String version) {}
    record Offer(Local local, ReleaseFeed.Candidate release, boolean relaunch) {}

    static void tick(Minecraft mc) {
        if (checked && pending == null && failedTransaction == null) return;
        if (!(mc.screen instanceof TitleScreen title) || !atMenu(mc)) return;
        if (failedTransaction != null) {
            Path transaction = failedTransaction;
            failedTransaction = null;
            mc.setScreen(new AlertScreen(() -> {
                acknowledgedFailure = true;
                Thread.ofPlatform().daemon().name("MineFlux-Update-Notice").start(() -> markSeen(transaction));
                mc.setScreen(title);
            }, Component.translatable("update.mineflux.previous_title"),
                    Component.translatable("update.mineflux.previous_failed")));
            return;
        }
        if (pending != null) {
            Offer offered = pending;
            pending = null;
            mc.setScreen(new UpdateScreen(title, offered));
            return;
        }
        checked = true;
        if (!FMLEnvironment.production) return;
        Path directory = mc.gameDirectory.toPath();
        Thread.ofPlatform().daemon().name("MineFlux-Check").start(() -> {
            try {
                Local local = installed(directory);
                if (local == null) return;
                Path failed = previousFailure(local.game());
                if (failed != null) mc.execute(() -> { if (!acknowledgedFailure) failedTransaction = failed; });
                var candidate = ReleaseFeed.check(local.version());
                if (candidate.isEmpty()) {
                    // Cleanup is optional and must never delay an available update or compete with its download.
                    try {
                        UpdateTransactionPruner.prune(local.game());
                    } catch (IOException e) {
                        log("Transaction cleanup unavailable", e);
                    }
                    return;
                }
                if (!singleJar(local)) return;
                var offer = new Offer(local, candidate.get(), UpdateInstaller.supportsRelaunch(local.game()));
                mc.execute(() -> pending = offer);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException e) {
                log("Check unavailable", e);
            }
        });
    }

    static boolean atMenu(Minecraft mc) {
        return mc.isRunning() && mc.level == null && mc.player == null && mc.getSingleplayerServer() == null
                && mc.getConnection() == null && mc.getOverlay() == null;
    }

    private static Local installed(Path directory) throws IOException {
        var modsList = ModList.get();
        // Release JARs are validated against this exact runtime baseline, not an arbitrary 21.1.x.
        if (!"1.21.1".equals(versionOf(modsList, "minecraft"))
                || !"21.1.244".equals(versionOf(modsList, "neoforge"))) return null;
        var info = modsList.getModFileById(MineFlux.MODID);
        // Reject jars containing other mods, embedded/JarJar mods and exploded dev directories.
        if (info == null || info.getMods().size() != 1) return null;
        var mod = info.getMods().getFirst();
        if (!MineFlux.MODID.equals(mod.getModId())) return null;
        Path reported = info.getFile().getFilePath();
        if (!reported.getFileSystem().equals(java.nio.file.FileSystems.getDefault())) return null;
        Path game = directory.toRealPath(), mods = game.resolve("mods");
        Path jar = reported.toAbsolutePath().normalize();
        if (!Files.isDirectory(mods, LinkOption.NOFOLLOW_LINKS) || !Files.isRegularFile(jar, LinkOption.NOFOLLOW_LINKS)
                || !jar.toRealPath().equals(jar) || !mods.equals(jar.getParent())
                || !Files.isWritable(mods) || !Files.isWritable(jar)) return null;
        String name = jar.getFileName().toString();
        if (!name.matches("mineflux(?:-[0-9]+[.][0-9]+[.][0-9]+)?[.]jar")) return null;
        return new Local(game, jar, mod.getVersion().toString());
    }

    private static String versionOf(ModList list, String id) {
        return list.getModContainerById(id).map(c -> c.getModInfo().getVersion().toString()).orElse("");
    }

    private static Path previousFailure(Path game) {
        Path root = game.resolve(".mineflux-update");
        try {
            if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS) || !root.toRealPath().equals(root)) return null;
            Path newest = null;
            FileTime time = null;
            int examined = 0;
            try (var entries = Files.newDirectoryStream(root, "txn-*")) {
                for (var tx : entries) {
                    if (++examined > 256) return null;
                    if (!tx.getFileName().toString().matches("txn-[a-fA-F0-9-]{36}")
                            || !Files.isDirectory(tx, LinkOption.NOFOLLOW_LINKS) || !tx.toRealPath().equals(tx)) continue;
                    Path result = tx.resolve("result.txt");
                    if (!Files.isRegularFile(result, LinkOption.NOFOLLOW_LINKS)) continue;
                    var data = Files.readAttributes(result, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                    if (data.size() > 64 || !result.toRealPath().equals(result)) continue;
                    if (time == null || data.lastModifiedTime().compareTo(time) > 0) {
                        newest = tx;
                        time = data.lastModifiedTime();
                    }
                }
            }
            if (newest == null || Files.exists(newest.resolve("seen"), LinkOption.NOFOLLOW_LINKS)) return null;
            try (var in = Files.newInputStream(newest.resolve("result.txt"), LinkOption.NOFOLLOW_LINKS)) {
                var status = in.readNBytes(65);
                return status.length <= 64 && "FAILED_NO_RELAUNCH".equals(new String(status, StandardCharsets.US_ASCII).strip())
                        ? newest : null;
            }
        } catch (IOException | RuntimeException ignored) { return null; }
    }
    private static void markSeen(Path tx) {
        try {
            if (tx.toRealPath().equals(tx))
                Files.write(tx.resolve("seen"), new byte[0], StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException ignored) { /* Failure notification may be shown again on a future launch. */ }
    }

    private static boolean singleJar(Local local) throws IOException {
        try (var jars = Files.newDirectoryStream(local.jar().getParent())) {
            for (Path p : jars) {
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (p.equals(local.jar()) || !name.endsWith(".jar")) continue;
                if (name.startsWith("mineflux-") || name.equals("mineflux.jar")
                        || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) return false;
                // NeoForge already rejects duplicate loaded mod IDs. Also detect a renamed copy
                // added on disk after this process started. Do not decompress unrelated mod files.
                try (ZipFile zip = new ZipFile(p.toFile())) {
                    if (zip.getEntry("br/com/mineflux/MineFlux.class") != null) return false;
                }
            }
        }
        return true;
    }

    static Thread download(Minecraft mc, UpdateScreen screen, Offer offer) {
        return Thread.ofPlatform().daemon().name("MineFlux-Download").start(() -> {
            Path staged = null;
            try {
                var local = offer.local();
                var candidate = offer.release();
                if (!local.equals(installed(local.game())) || !singleJar(local)) throw new IOException("Ambiguous install");
                screen.checkCancelled();
                staged = UpdateInstaller.stagedDestination(local.game());
                ReleaseFeed.download(candidate, staged, bytes -> {
                    screen.checkCancelled();
                    screen.received = bytes;
                });
                screen.checkCancelled();
                mc.execute(() -> { if (mc.screen == screen && !screen.cancelled) screen.verifying(); });
                UpdateArtifact.validate(staged, candidate.version(), candidate.size(), candidate.sha256());
                screen.checkCancelled();
                mc.execute(() -> { if (mc.screen == screen && !screen.cancelled) screen.preparing(); });
                var helper = UpdateInstaller.prepare(local.game(), local.jar(), staged, candidate.version(),
                        candidate.size(), candidate.sha256());
                Path verified = staged;
                mc.execute(() -> {
                    if (mc.screen != screen || screen.cancelled || !atMenu(mc) || helper.relaunch() != offer.relaunch()) {
                        helper.abort();
                        discard(verified);
                        if (mc.screen == screen) screen.failed();
                        return;
                    }
                    try {
                        // Commit on the client thread so an intervening world load cannot race shutdown.
                        helper.commit(); // Only a one-byte gate, no archive operations or waiting for a process.
                    } catch (IOException | RuntimeException e) {
                        helper.abort();
                        discard(verified);
                        log("Could not prepare installation", e);
                        screen.failed();
                        return;
                    }
                    mc.stop(); // Normal client shutdown; the helper waits for actual process exit.
                });
                staged = null; // Ownership passed to the client callback.
            } catch (InterruptedException | CancellationException cancelled) {
                if (cancelled instanceof InterruptedException) Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException e) {
                if (!screen.cancelled) {
                    log("Download or verification failed", e);
                    mc.execute(() -> { if (mc.screen == screen && !screen.cancelled) screen.failed(); });
                }
            } finally {
                if (staged != null) discard(staged);
            }
        });
    }

    private static void discard(Path file) {
        // The installer allocated this private transaction; delete only its own exact partial.
        // A nonempty transaction (e.g. with a status log) is deliberately preserved.
        try {
            Path dir = file.getParent();
            if (!dir.toRealPath().equals(dir) || Files.isSymbolicLink(file)) return;
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        } catch (IOException ignored) { /* Never purge recursively. */ }
    }

    private static void log(String phase, Exception failure) {
        LOG.log(System.Logger.Level.INFO, phase + " (" + failure.getClass().getSimpleName() + ")");
    }
}
