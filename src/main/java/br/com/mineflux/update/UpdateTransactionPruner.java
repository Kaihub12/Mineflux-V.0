package br.com.mineflux.update;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

/** Removes only completed, old update transactions while holding the installer lock. */
public final class UpdateTransactionPruner {
    private UpdateTransactionPruner() {}

    public static int prune(Path game) throws IOException {
        Path root = game.resolve(".mineflux-update");
        if (!Files.isDirectory(root, NOFOLLOW_LINKS) || !root.toRealPath().equals(root)) return 0;
        Path lockPath = root.resolve("install.lock");
        // A read-only eligibility check avoids leaving a lock file when there is no work.
        // It never authorizes a deletion: re-read the directory after acquiring the actual installer lock.
        if (Files.notExists(lockPath, NOFOLLOW_LINKS) && eligibleTransactions(root).isEmpty()) return 0;
        try (FileChannel channel = FileChannel.open(lockPath, CREATE, WRITE, NOFOLLOW_LINKS)) {
            var lock = channel.tryLock();
            if (lock == null) return 0;
            try (lock) {
                return pruneLocked(root);
            }
        } catch (OverlappingFileLockException inUse) {
            return 0;
        }
    }

    private static List<Transaction> transactions(Path root) throws IOException {
        var transactions = new ArrayList<Transaction>();
        try (var entries = Files.newDirectoryStream(root, "txn-*")) {
            for (Path tx : entries) {
                if (!tx.getFileName().toString().matches("txn-[a-fA-F0-9-]{36}")
                        || !Files.isDirectory(tx, NOFOLLOW_LINKS) || !tx.toRealPath().equals(tx)) continue;
                transactions.add(new Transaction(tx, Files.getLastModifiedTime(tx, NOFOLLOW_LINKS)));
            }
        }
        transactions.sort(Comparator.comparing(Transaction::modified).reversed());
        return transactions;
    }

    // This is only an extra retention gate, not a new definition of "completed".
    // The newest three transaction directories still cannot be removed, and additionally
    // we keep three recent success records with structurally present backups, if available.
    // A nonempty file alone is not enough: a truncated archive cannot replace a good backup.
    private static Set<Path> retainedBackups(List<Transaction> transactions) throws IOException {
        Set<Path> retained = new HashSet<>();
        int inspected = 0;
        for (Transaction entry : transactions) {
            Path tx = entry.path();
            Path backup = tx.resolve("previous.jar");
            String status = resultStatus(tx);
            if (("INSTALLED_REOPEN_LAUNCHER".equals(status) || "INSTALLED_SENT_TO_PRISM".equals(status))
                    && Files.isRegularFile(backup, NOFOLLOW_LINKS) && backup.toRealPath().equals(backup)
                    && Files.size(backup) > 0 && safeContents(tx)) {
                // Bound startup I/O even if dozens of older backups are damaged. If we cannot
                // confirm three within the budget, the retention gate refuses backup deletion.
                if (++inspected > 8) break;
                try {
                    String hash = UpdateArtifact.sha256(backup);
                    UpdateInstaller.installedVersion(backup, hash);
                    Path helper = tx.resolve("installed-helper.jar");
                    // Where still present, the installer copy must agree with the backup.
                    if (!Files.notExists(helper, NOFOLLOW_LINKS)
                            && !UpdateArtifact.sha256(helper).equals(hash)) continue;
                } catch (IOException invalidBackup) {
                    continue;
                }
                retained.add(tx);
                if (retained.size() == 3) break;
            }
        }
        return retained;
    }

    private static List<Transaction> eligibleTransactions(Path root) throws IOException {
        List<Transaction> transactions = transactions(root);
        if (transactions.size() <= 3) return List.of();
        Set<Path> retained = retainedBackups(transactions);
        List<Transaction> eligible = new ArrayList<>();
        for (int i = 3; i < transactions.size(); i++) {
            Transaction old = transactions.get(i);
            Path tx = old.path();
            if (!completed(tx) || !safeContents(tx)) continue;
            // Fail closed on inconclusive file existence and protect failure backups too.
            if (!Files.notExists(tx.resolve("previous.jar"), NOFOLLOW_LINKS)
                    && (retained.size() < 3 || retained.contains(tx))) continue;
            eligible.add(old);
        }
        return eligible;
    }

    private static int pruneLocked(Path root) throws IOException {
        int removed = 0;
        for (Transaction old : eligibleTransactions(root)) {
            Path tx = old.path();
            if (!completed(tx) || !safeContents(tx)) continue;
            for (String name : List.of("previous.jar", "incoming.jar", "installed-helper.jar", "result.txt", "seen")) {
                Path file = tx.resolve(name);
                if (Files.exists(file, NOFOLLOW_LINKS)) Files.delete(file);
            }
            Files.delete(tx);
            removed++;
        }
        return removed;
    }

    private static String resultStatus(Path tx) throws IOException {
        Path result = tx.resolve("result.txt");
        if (!Files.isRegularFile(result, NOFOLLOW_LINKS) || !result.toRealPath().equals(result)
                || Files.size(result) > 64) return null;
        return Files.readString(result, StandardCharsets.US_ASCII).strip();
    }

    private static boolean completed(Path tx) throws IOException {
        String status = resultStatus(tx);
        if (status == null) return false;
        if (status.startsWith("INSTALLED_")) return true;
        return status.equals("FAILED_NO_RELAUNCH")
                && Files.isRegularFile(tx.resolve("seen"), NOFOLLOW_LINKS)
                && tx.resolve("seen").toRealPath().equals(tx.resolve("seen"));
    }

    private static boolean safeContents(Path tx) throws IOException {
        try (var entries = Files.newDirectoryStream(tx)) {
            for (Path entry : entries) {
                if (!List.of("previous.jar", "incoming.jar", "installed-helper.jar", "result.txt", "seen")
                        .contains(entry.getFileName().toString())) return false;
                if (!Files.isRegularFile(entry, NOFOLLOW_LINKS) || !entry.toRealPath().equals(entry)) return false;
            }
        }
        return true;
    }

    private record Transaction(Path path, FileTime modified) {}
}
