import br.com.mineflux.update.UpdateArtifact;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Independent offline acceptance tests for the official update package. */
public final class UpdateArtifactTest {
    private static final String MOD = "META-INF/neoforge.mods.toml", MF = "META-INF/MANIFEST.MF",
            CORE = "br/com/mineflux/MineFlux.class", V = "0.49.0";
    private static int cases;

    public static void main(String[] args) throws Exception {
        var dir = Files.createTempDirectory("mineflux-artifact-test-");
        Path jar = dir.resolve("candidate.jar"), link = dir.resolve("link.jar");
        try {
            var entries = new LinkedHashMap<String, byte[]>();
            String toml = """
                    modLoader="javafml"
                    loaderVersion="[4,)"
                    [[mods]]
                    modId="mineflux"
                    version="0.49.0"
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
                    [[mixins]]
                    config="mineflux.client.mixins.json"
                    """;
            entries.put(MOD, bytes(toml));
            entries.put(MF, bytes("Manifest-Version: 1.0\r\nImplementation-Version: " + V + "\r\n\r\n"));
            try (var in = UpdateArtifactTest.class.getResourceAsStream("/UpdateArtifactTest.class")) {
                entries.put(CORE, Objects.requireNonNull(in).readAllBytes());
            }
            write(jar, entries);
            long validSize = Files.size(jar);
            String good = UpdateArtifact.sha256(jar);
            verify(jar);
            UpdateArtifact.validate(jar, V, validSize, good.toUpperCase(Locale.ROOT));
            cases += 2;
            reject(() -> UpdateArtifact.validate(jar, V, validSize, "0".repeat(64)));
            reject(() -> UpdateArtifact.validate(jar, V, validSize, "missing"));
            reject(() -> UpdateArtifact.validate(jar, V, validSize + 1, good));
            reject(() -> UpdateArtifact.validate(jar, V, UpdateArtifact.MAX_BYTES + 1, good));
            reject(() -> UpdateArtifact.validate(jar, "0.49.1", validSize, good));
            reject(() -> UpdateArtifact.validate(jar, "v0.49.0", validSize, good));
            reject(() -> UpdateArtifact.validate(jar, "00.49.0", validSize, good));
            for (String other : List.of(
                    toml.replace("modId=\"mineflux\"", "modId=\"other\""),
                    toml.replace("version=\"0.49.0\"", "version=\"0.49.1\""),
                    toml.replace("[1.21.1,1.21.2)", "[1.21.2,1.21.3)"),
                    toml.replace("[1.21.1,1.21.2)", "(1.21.1,1.21.2)"),
                    toml.replace("[21.1,)", "[21.2,)"),
                    toml.replace("type=\"required\"", "type=\"optional\""),
                    toml.replace("modId=\"minecraft\"", "modId=\"neoforge\""),
                    toml.replace("modLoader=\"javafml\"", "modLoader=\"javafml'"),
                    toml.replace("[[mods]]", "# [[mods]]"),
                    toml + "[[mods]]\nmodId=\"anothertestmod\"\nversion=\"1.2.3\"\n",
                    toml + "[[ \"mods\" ]]\nmodId=\"anothertestmod\"\n",
                    "#" + "x".repeat(128 * 1024) + "\n" + toml)) {
                changed(jar, entries, MOD, bytes(other));
            }
            changed(jar, entries, MF, bytes("Manifest-Version: 1.0\r\nImplementation-Version: 0.48.0\r\n\r\n"));
            changed(jar, entries, MF, null);
            changed(jar, entries, CORE, null);
            changed(jar, entries, CORE, bytes("not a class file"));
            changed(jar, entries, "META-INF/jarjar/secondary.jar", bytes("unexpected nested mod"));
            changed(jar, entries, "docs/../test.txt", bytes("fixture"));
            changed(jar, entries, "docs\\test.txt", bytes("fixture"));
            changed(jar, entries, "meta-inf/manifest.mf", bytes("duplicate for case-insensitive file systems"));
            var withStored = new LinkedHashMap<>(entries);
            String marker = "mineflux-stored-fixture";
            withStored.put("fixture.txt", bytes(marker));
            write(jar, withStored);
            byte[] corrupt = Files.readAllBytes(jar);
            int markerAt = new String(corrupt, StandardCharsets.ISO_8859_1).indexOf(marker);
            if (markerAt < 0) throw new AssertionError("Missing fixture data");
            corrupt[markerAt] ^= 1;
            Files.write(jar, corrupt);
            reject(() -> verify(jar)); // a recomputed digest cannot make a damaged ZIP valid
            Files.write(jar, new byte[] {0, 1, 2, 3});
            reject(() -> verify(jar));
            // Integrity is checked even when the altered ZIP is independently readable.
            write(jar, entries);
            long size = Files.size(jar);
            byte[] changed = Files.readAllBytes(jar);
            changed[10] ^= 1;
            Files.write(jar, changed);
            reject(() -> UpdateArtifact.validate(jar, V, size, good));
            try {
                Files.createSymbolicLink(link, jar);
                reject(() -> UpdateArtifact.sha256(link));
            } catch (UnsupportedOperationException | FileSystemException symlinkUnavailable) {
                System.out.println("symlink test unavailable");
            }
            System.out.println("UpdateArtifactTest: " + cases + " verificações OK");
        } finally {
            Files.deleteIfExists(link);
            Files.deleteIfExists(jar);
            Files.deleteIfExists(dir);
        }
    }

    private static void changed(Path jar, Map<String,byte[]> base, String name, byte[] data) throws Exception {
        var next = new LinkedHashMap<>(base);
        if (data == null) next.remove(name); else next.put(name, data);
        write(jar, next);
        reject(() -> verify(jar));
    }

    private static void verify(Path p) throws IOException {
        UpdateArtifact.validate(p, V, Files.size(p), UpdateArtifact.sha256(p));
    }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    private static void write(Path p, Map<String,byte[]> entries) throws IOException {
        try (var out = new ZipOutputStream(Files.newOutputStream(p))) {
            for (var ent : entries.entrySet()) {
                ZipEntry entry = new ZipEntry(ent.getKey());
                entry.setTime(1700000000000L);
                if (ent.getKey().equals("fixture.txt")) {
                    CRC32 crc = new CRC32();
                    crc.update(ent.getValue());
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(ent.getValue().length);
                    entry.setCrc(crc.getValue());
                }
                out.putNextEntry(entry);
                out.write(ent.getValue());
                out.closeEntry();
            }
        }
    }
    interface Check { void run() throws Exception; }
    private static void reject(Check f) throws Exception {
        try { f.run(); }
        catch (IOException expected) { cases++; return; }
        throw new AssertionError("Invalid fixture unexpectedly accepted");
    }
}
