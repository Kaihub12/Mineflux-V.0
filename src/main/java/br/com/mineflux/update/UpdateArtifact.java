package br.com.mineflux.update;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Validation for the official MineFlux release format. Never extracts or executes the candidate. */
public final class UpdateArtifact {
    public static final long MAX_BYTES = 32L << 20;
    private static final long MAX_INFLATED = 160L << 20;
    private static final int MAX_ENTRIES = 16384, MAX_METADATA = 128 << 10;
    private static final String DESCRIPTOR = "META-INF/neoforge.mods.toml";
    private static final String MANIFEST = "META-INF/MANIFEST.MF";
    private static final String ENTRY = "br/com/mineflux/MineFlux.class";
    private static final String COMPONENT = "(?:0|[1-9][0-9]{0,8})";
    private static final Pattern RELEASE = Pattern.compile(COMPONENT + "(?:\\." + COMPONENT + "){2}");
    private static final Pattern NUMERIC = Pattern.compile(COMPONENT + "(?:\\." + COMPONENT + "){0,3}");
    // Deliberately narrow, fail-closed subset written by MineFlux's processResources task.
    private static final Pattern FIELD = Pattern.compile("([A-Za-z][A-Za-z0-9_-]*)\\s*=\\s*([\"'])([^\"'\\\\]*)\\2(?:\\s*#.*)?");

    private UpdateArtifact() {}

    public static String sha256(Path path) throws IOException {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) <= MAX_BYTES,
                "Arquivo ausente, não regular ou grande demais.");
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        try (InputStream in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[32768];
            long read = 0;
            for (int n; (n = in.read(buffer)) != -1;) {
                require((read += n) <= MAX_BYTES, "Arquivo excede o limite.");
                digest.update(buffer, 0, n);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    public static void validate(Path path, String expectedVersion, long expectedSize, String expectedSha256)
            throws IOException {
        require(expectedVersion != null && RELEASE.matcher(expectedVersion).matches(), "Versão inválida.");
        require(expectedSha256 != null && expectedSha256.matches("[A-Fa-f0-9]{64}"), "SHA-256 ausente ou inválido.");
        require(expectedSize > 0 && expectedSize <= MAX_BYTES && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                && Files.size(path) == expectedSize, "Tamanho do JAR inesperado.");
        require(sha256(path).equalsIgnoreCase(expectedSha256), "SHA-256 do JAR não confere.");
        boolean manifest = false, descriptor = false, main = false;
        Set<String> names = new HashSet<>();
        long total = 0;
        byte[] buffer = new byte[32768];
        try (ZipFile zip = new ZipFile(path.toFile(), StandardCharsets.UTF_8)) {
            require(zip.size() > 0 && zip.size() <= MAX_ENTRIES, "Número de entradas do JAR inválido.");
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                String normalized = entry.isDirectory() ? name.substring(0, name.length() - 1) : name;
                require(normalized.length() <= 512 && !normalized.contains("\\") && !normalized.contains(":")
                        && normalized.chars().noneMatch(c -> c < 32 || c == 127), "Caminho inválido no JAR.");
                for (String part : normalized.split("/", -1))
                    require(!part.isEmpty() && !part.equals(".") && !part.equals(".."), "Caminho ambíguo no JAR.");
                String folded = normalized.toLowerCase(Locale.ROOT);
                require(names.add(folded), "Entrada duplicada no JAR.");
                // The first-party release is a single mod, not a Jar-in-Jar mod collection.
                require(!folded.endsWith(".jar") && !folded.equals("meta-inf/jarjar/metadata.json"),
                        "Um pacote oficial não deve conter mods incorporados.");
                boolean metadata = name.equals(MANIFEST) || name.equals(DESCRIPTOR);
                long size = entry.getSize();
                require(size >= 0 && size <= (metadata ? MAX_METADATA : MAX_BYTES)
                        && total + size <= MAX_INFLATED, "Entrada descompactada excede o limite.");
                require(!entry.isDirectory() || size == 0, "Diretório inválido no JAR.");
                ByteArrayOutputStream content = metadata ? new ByteArrayOutputStream((int) size) : null;
                int header = 0;
                long count = 0;
                CRC32 crc = new CRC32();
                try (InputStream in = zip.getInputStream(entry)) {
                    for (int n; (n = in.read(buffer)) != -1;) {
                        require(count + n <= size, "Tamanho da entrada divergente.");
                        if (name.equals(ENTRY) && count < 4)
                            for (int i = 0; i < n && count + i < 4; i++) header = (header << 8) | (buffer[i] & 0xff);
                        count += n;
                        crc.update(buffer, 0, n);
                        if (content != null) content.write(buffer, 0, n);
                    }
                }
                require(count == size && crc.getValue() == entry.getCrc(), "Entrada incompleta ou corrompida.");
                total += count;
                if (name.equals(MANIFEST)) {
                    Manifest mf = new Manifest(new ByteArrayInputStream(content.toByteArray()));
                    require(expectedVersion.equals(mf.getMainAttributes().getValue("Implementation-Version")),
                            "Versão incorreta no manifesto.");
                    manifest = true;
                } else if (name.equals(DESCRIPTOR)) {
                    validateDescriptor(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content.toByteArray())).toString(),
                            expectedVersion);
                    descriptor = true;
                } else if (name.equals(ENTRY)) {
                    require(size > 8 && header == 0xcafebabe, "Classe principal inválida.");
                    main = true;
                }
            }
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Estrutura do JAR inválida.", malformed);
        }
        require(descriptor && manifest && main, "O JAR não contém o MineFlux completo.");
    }

    private static void validateDescriptor(String toml, String version) throws IOException {
        Map<String, String> global = new HashMap<>(), mod = null, current = global;
        var deps = new java.util.ArrayList<Map<String, String>>();
        for (String raw : toml.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[")) {
                String table = line.split("#", 2)[0].strip();
                current = new HashMap<>();
                switch (table) {
                    case "[[mods]]" -> {
                        require(mod == null, "O JAR deve conter somente o MineFlux.");
                        mod = current;
                    }
                    case "[[dependencies.mineflux]]" -> deps.add(current);
                    case "[[mixins]]" -> { /* data only, not loaded here */ }
                    default -> throw new IOException("Formato do descritor não reconhecido.");
                }
            } else {
                Matcher m = FIELD.matcher(line);
                require(m.matches(), "Campo do descritor não reconhecido.");
                require(current.putIfAbsent(m.group(1), m.group(3)) == null, "Campo do descritor duplicado.");
            }
        }
        require("javafml".equals(global.get("modLoader")) && includes(global.get("loaderVersion"), "4"),
                "Carregador incompatível.");
        require(mod != null && "mineflux".equals(mod.get("modId")) && version.equals(mod.get("version")),
                "Identidade ou versão do mod incorreta.");
        Set<String> seen = new HashSet<>();
        for (var dep : deps) {
            String id = dep.get("modId");
            require(id != null && seen.add(id), "Dependência ausente ou duplicada.");
            String supported = switch (id) {
                case "minecraft" -> "1.21.1";
                case "neoforge" -> "21.1.244"; // baseline this client was built for
                default -> throw new IOException("Dependência não reconhecida.");
            };
            require("required".equals(dep.get("type")) && "BOTH".equals(dep.get("side"))
                    && includes(dep.get("versionRange"), supported), "Dependência incompatível: " + id);
        }
        require(seen.contains("minecraft") && seen.contains("neoforge"), "Dependências obrigatórias ausentes.");
    }

    private static boolean includes(String range, String version) {
        if (range == null || range.length() < 3 || range.length() > 96) return false;
        char start = range.charAt(0), end = range.charAt(range.length() - 1);
        if ((start != '[' && start != '(') || (end != ']' && end != ')')) return false;
        String[] bounds = range.substring(1, range.length() - 1).split(",", -1);
        if (bounds.length == 1)
            return start == '[' && end == ']' && NUMERIC.matcher(bounds[0]).matches() && compare(version, bounds[0]) == 0;
        if (bounds.length != 2 || !NUMERIC.matcher(bounds[0]).matches()) return false;
        int low = compare(version, bounds[0]);
        if (low < 0 || low == 0 && start != '[') return false;
        if (bounds[1].isEmpty()) return end == ')';
        if (!NUMERIC.matcher(bounds[1]).matches()) return false;
        int high = compare(version, bounds[1]);
        return high < 0 || high == 0 && end == ']';
    }

    private static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int diff = Integer.compare(i < x.length ? Integer.parseInt(x[i]) : 0, i < y.length ? Integer.parseInt(y[i]) : 0);
            if (diff != 0) return diff;
        }
        return 0;
    }

    private static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }
}
