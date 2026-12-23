package br.com.mineflux.update;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.UUID;

import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

public final class UpdateTransactionPrunerTest {
    private static void need(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Path transaction(Path root, long modified, String result) throws IOException {
        Path tx = Files.createDirectory(root.resolve("txn-" + UUID.randomUUID()));
        UpdateInstallerTest.jar(tx.resolve("previous.jar"), UpdateInstallerTest.OLD);
        if (result != null) Files.writeString(tx.resolve("result.txt"), result);
        Files.setLastModifiedTime(tx, FileTime.fromMillis(modified));
        return tx;
    }

    private static boolean verifiedBackup(Path tx) throws IOException {
        Path backup = tx.resolve("previous.jar");
        if (Files.notExists(backup)) return false;
        UpdateArtifact.validate(backup, UpdateInstallerTest.OLD, Files.size(backup), UpdateArtifact.sha256(backup));
        return true;
    }

    private static void noWorkDoesNotCreateLock(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("no-work"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path lock = root.resolve("install.lock");
        need(UpdateTransactionPruner.prune(game) == 0, "diretório vazio: zero remoções");
        try (var entries = Files.list(root)) {
            need(entries.findAny().isEmpty(), "nenhuma entrada criada na pasta vazia, nem install.lock");
        }

        // An old transaction exists but is pending; the preflight may only observe it.
        Path pending = transaction(root, 1_000, null);
        for (int n = 2; n <= 4; n++) transaction(root, n * 1_000L, "INSTALLED_REOPEN_LAUNCHER\n");
        need(UpdateTransactionPruner.prune(game) == 0 && Files.notExists(lock),
                "nenhuma transação elegível: não cria install.lock");
        need(verifiedBackup(pending), "pré-checagem somente leitura");
    }

    // These are synthetic JARs, with real ZIP structure and mod metadata,
    // not runnable Minecraft mods.
    private static Path pendingWithoutBackup(Path root, long modified, String result) throws IOException {
        Path tx = transaction(root, modified, result);
        Files.delete(tx.resolve("previous.jar"));
        Files.setLastModifiedTime(tx, FileTime.fromMillis(modified));
        return tx;
    }

    private static void protectsOnlyBackup(Path base) throws IOException {
        for (String status : new String[] {"INSTALLED_REOPEN_LAUNCHER\n", "FAILED_NO_RELAUNCH\n"}) {
            Path game = Files.createTempDirectory(base, "only-backup-");
            Path root = Files.createDirectory(game.resolve(".mineflux-update"));
            Path oldest = transaction(root, 1_000, status);
            if (status.startsWith("FAILED_")) Files.createFile(oldest.resolve("seen"));
            Files.setLastModifiedTime(oldest, FileTime.fromMillis(1_000));
            for (int n = 2; n <= 4; n++) pendingWithoutBackup(root, n * 1_000L, null);
            need(UpdateTransactionPruner.prune(game) == 0, "preserva backup único mesmo com três pendências recentes");
            need(verifiedBackup(oldest),
                    "backup único preservado: " + status);
            need(Files.notExists(root.resolve("install.lock")), "proteção do backup único não cria lock");
        }
    }

    private static void incompleteBackupsDoNotCount(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("incomplete-backups"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path only = transaction(root, 1_000, "INSTALLED_SENT_TO_PRISM\n");
        Path unknown = transaction(root, 2_000, "INSTALLED_UNKNOWN\n");
        Path empty = transaction(root, 3_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Files.writeString(empty.resolve("previous.jar"), "");
        Files.setLastModifiedTime(empty, FileTime.fromMillis(3_000));
        pendingWithoutBackup(root, 4_000, "INSTALLED_REOPEN_LAUNCHER\n");
        need(UpdateTransactionPruner.prune(game) == 0, "status desconhecido, backup vazio e inexistente não contam");
        need(Files.exists(only.resolve("previous.jar")) && Files.exists(unknown), "protege backup com evidência insuficiente");
        need(Files.notExists(root.resolve("install.lock")), "pré-checagem respeita reserva");
    }

    private static void corruptArchivesDoNotCount(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("corrupt-archives"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path oldest = transaction(root, 1_000, "INSTALLED_REOPEN_LAUNCHER\n");
        String original = UpdateArtifact.sha256(oldest.resolve("previous.jar"));
        for (int n = 2; n <= 4; n++) {
            Path tx = transaction(root, n * 1_000L, "INSTALLED_REOPEN_LAUNCHER\n");
            byte[] bytes = Files.readAllBytes(tx.resolve("previous.jar"));
            Files.write(tx.resolve("previous.jar"), java.util.Arrays.copyOf(bytes, bytes.length / 2));
            Files.setLastModifiedTime(tx, FileTime.fromMillis(n * 1_000L));
        }
        need(UpdateTransactionPruner.prune(game) == 0,
                "três arquivos truncados não são backups recuperáveis");
        need(verifiedBackup(oldest) && UpdateArtifact.sha256(oldest.resolve("previous.jar")).equals(original),
                "único JAR íntegro continua preservado");
        need(Files.notExists(root.resolve("install.lock")), "nenhuma poda nem criação de lock");
    }

    private static void inconsistentHelperDoesNotCount(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("different-helper"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path oldest = transaction(root, 1_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path inconsistent = transaction(root, 2_000, "INSTALLED_SENT_TO_PRISM\n");
        UpdateInstallerTest.jar(inconsistent.resolve("installed-helper.jar"), UpdateInstallerTest.V);
        Files.setLastModifiedTime(inconsistent, FileTime.fromMillis(2_000));
        transaction(root, 3_000, "INSTALLED_REOPEN_LAUNCHER\n");
        transaction(root, 4_000, "INSTALLED_SENT_TO_PRISM\n");
        need(UpdateTransactionPruner.prune(game) == 0 && verifiedBackup(oldest),
                "uma cópia do instalador divergente não autoriza descartar um backup íntegro");
        need(Files.notExists(root.resolve("install.lock")), "pré-checagem protege a terceira cópia íntegra");
    }

    private static void retainsThreeSuccessBackupsDespiteNewPending(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("three-saved"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path oldest = transaction(root, 1_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path first = transaction(root, 2_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path second = transaction(root, 3_000, "INSTALLED_SENT_TO_PRISM\n");
        Path third = transaction(root, 4_000, "INSTALLED_SENT_TO_PRISM\n");
        for (int n = 5; n <= 7; n++) pendingWithoutBackup(root, n * 1_000L, null);
        need(UpdateTransactionPruner.prune(game) == 1, "poda só o quarto backup concluído, mesmo com pendências mais novas");
        need(Files.notExists(oldest) && Files.exists(first.resolve("previous.jar"))
                && Files.exists(second.resolve("previous.jar")) && Files.exists(third.resolve("previous.jar")),
                "três backups mais recentes preservados");
        need(UpdateTransactionPruner.prune(game) == 0, "segunda poda não remove a reserva");
    }

    private static void exactlyFourSuccesses(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("four-successes"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        Path old = transaction(root, 1000, "INSTALLED_REOPEN_LAUNCHER\n");
        for (int n=2;n<=4;n++) transaction(root,n*1000L,"INSTALLED_REOPEN_LAUNCHER\n");
        need(UpdateTransactionPruner.prune(game)==1 && Files.notExists(old),
                "quatro sucessos: poda exatamente o mais antigo");
    }

    private static void completedOldTransactionsOnly(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("completed-case"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        long now = System.currentTimeMillis();
        Path newest = transaction(root, now, "INSTALLED_REOPEN_LAUNCHER\n");
        Path recent = transaction(root, now - 10_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path third = transaction(root, now - 20_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path pending = transaction(root, now - 30_000, "FAILED_NO_RELAUNCH\n");
        Path oldest = transaction(root, now - 40_000, "INSTALLED_REOPEN_LAUNCHER\n");
        int removed = UpdateTransactionPruner.prune(game);
        need(removed == 1, "remove exatamente a transação antiga concluída: " + removed);
        need(Files.isDirectory(newest) && Files.isDirectory(recent) && Files.isDirectory(third),
                "preserva as três transações mais recentes");
        need(Files.isDirectory(pending) && Files.exists(pending.resolve("result.txt")),
                "preserva o resultado de falha ainda não reconhecido");
        need(!Files.exists(oldest) && !Files.exists(oldest.resolve("previous.jar")),
                "remove somente o backup da transação antiga concluída");
    }

    private static void protectsActiveAndLockedTransactions(Path base) throws IOException {
        Path game = Files.createDirectory(base.resolve("locked-case"));
        Path root = Files.createDirectory(game.resolve(".mineflux-update"));
        long now = System.currentTimeMillis();
        transaction(root, now, "INSTALLED_REOPEN_LAUNCHER\n");
        transaction(root, now - 10_000, "INSTALLED_REOPEN_LAUNCHER\n");
        transaction(root, now - 20_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path active = transaction(root, now - 30_000, null);
        Files.writeString(active.resolve("incoming.jar"), "staged");
        Files.setLastModifiedTime(active, FileTime.fromMillis(now - 30_000));
        Path old = transaction(root, now - 40_000, "INSTALLED_REOPEN_LAUNCHER\n");
        Path lockPath = root.resolve("install.lock");
        try (FileChannel channel = FileChannel.open(lockPath, CREATE, WRITE);
             var held = channel.lock()) {
            need(UpdateTransactionPruner.prune(game) == 0, "lock do instalador impede a poda concorrente");
            need(Files.isDirectory(active) && Files.exists(active.resolve("incoming.jar")),
                    "preserva transação ativa sem resultado");
            need(Files.isDirectory(old), "não remove backup enquanto outro processo mantém o lock");
        }
        need(UpdateTransactionPruner.prune(game) == 1, "retoma poda após liberar o lock");
        need(Files.isDirectory(active) && !Files.exists(old), "remove a concluída, preserva a ativa");
    }

    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("mineflux-pruner-test-").toRealPath();
        try {
            noWorkDoesNotCreateLock(base);
            protectsOnlyBackup(base);
            incompleteBackupsDoNotCount(base);
            corruptArchivesDoNotCount(base);
            inconsistentHelperDoesNotCount(base);
            retainsThreeSuccessBackupsDespiteNewPending(base);
            exactlyFourSuccesses(base);
            completedOldTransactionsOnly(base);
            protectsActiveAndLockedTransactions(base);
            System.out.println("Atualizador: pasta vazia intacta, sem lock desnecessário; reserva estrutural de backups, falhas, pendências e lock concorrente OK.");
        } finally {
            try (var paths = Files.walk(base)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }
}
