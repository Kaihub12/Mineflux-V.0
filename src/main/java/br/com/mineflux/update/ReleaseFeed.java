package br.com.mineflux.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import java.util.regex.Pattern;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

/** Blocking I/O; call from the client worker, never the render or server thread. */
public final class ReleaseFeed {
    private static final String REPO = "Kaihub12/Mineflux-V.0";
    private static final URI FEED = URI.create("https://api.github.com/repos/" + REPO + "/releases/latest");
    private static final Pattern VERSION = Pattern.compile("(?:0|[1-9][0-9]{0,8})(?:\\.(?:0|[1-9][0-9]{0,8})){2}");
    private static final Pattern HASH = Pattern.compile("[a-f0-9]{64}");
    private static final int META_LIMIT = 1024 * 1024;
    private static final long JAR_LIMIT = 32L * 1024 * 1024;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private static final ScheduledThreadPoolExecutor DEADLINE = new ScheduledThreadPoolExecutor(1,
            Thread.ofPlatform().name("MineFlux-Update-Deadline").daemon().factory());
    static { DEADLINE.setRemoveOnCancelPolicy(true); }
    private ReleaseFeed() {}

    public record Candidate(String version, URI download, long size, String sha256) {
        public Candidate {
            if (version == null || !VERSION.matcher(version).matches() || !assetUri(version).equals(download)
                    || size < 1 || size > JAR_LIMIT || sha256 == null || !HASH.matcher(sha256).matches())
                throw new IllegalArgumentException("Invalid MineFlux release identity");
        }
    }

    private static URI assetUri(String v) {
        return URI.create("https://github.com/" + REPO + "/releases/download/v" + v + "/mineflux-" + v + ".jar");
    }

    public static Optional<Candidate> check(String installedVersion) throws IOException, InterruptedException {
        if (installedVersion == null || !VERSION.matcher(installedVersion).matches()) return Optional.empty();
        // The metadata endpoint is pinned: a repository rename/transfer is NOT followed.
        var res = HTTP.send(HttpRequest.newBuilder(FEED).timeout(Duration.ofSeconds(12))
                .header("Accept", "application/vnd.github+json").header("User-Agent", "MineFlux-Updater")
                .GET().build(), HttpResponse.BodyHandlers.ofInputStream());
        try (var body = res.body()) {
            if (res.statusCode() == 404) return Optional.empty();
            if (res.statusCode() != 200) throw new IOException("Release metadata HTTP " + res.statusCode());
            try (var deadline = timeout(body, 12)) {
                var bytes = body.readNBytes(META_LIMIT + 1);
                if (bytes.length > META_LIMIT) throw new IOException("Release metadata too large");
                return parse(installedVersion, new String(bytes, StandardCharsets.UTF_8));
            }
        }
    }

    static Optional<Candidate> parse(String installedVersion, String json) throws IOException {
        if (installedVersion == null || !VERSION.matcher(installedVersion).matches()) return Optional.empty();
        if (json == null || json.length() > META_LIMIT) throw new IOException("Invalid release metadata");
        try {
            var root = JsonParser.parseString(json).getAsJsonObject();
            if (!isFalse(root, "draft") || !isFalse(root, "prerelease")) return Optional.empty();
            String tag = string(root, "tag_name");
            if (!tag.startsWith("v")) return Optional.empty();
            String v = tag.substring(1);
            if (!VERSION.matcher(v).matches() || compare(v, installedVersion) <= 0) return Optional.empty();
            var assets = root.get("assets");
            if (assets == null || !assets.isJsonArray()) return Optional.empty();
            Candidate found = null;
            for (JsonElement e : assets.getAsJsonArray()) {
                if (!e.isJsonObject()) continue;
                var a = e.getAsJsonObject();
                if (!("mineflux-" + v + ".jar").equals(string(a, "name"))) continue;
                if (found != null || !"uploaded".equals(string(a, "state"))
                        || !assetUri(v).toString().equals(string(a, "browser_download_url"))) return Optional.empty();
                String digest = string(a, "digest");
                var size = a.get("size");
                if (size == null || !size.isJsonPrimitive() || !size.getAsJsonPrimitive().isNumber()
                        || !size.getAsString().matches("[1-9][0-9]{0,7}") || size.getAsLong() > JAR_LIMIT
                        || !digest.matches("sha256:[a-fA-F0-9]{64}")) return Optional.empty();
                found = new Candidate(v, assetUri(v), size.getAsLong(), digest.substring(7).toLowerCase(Locale.ROOT));
            }
            return Optional.ofNullable(found);
        } catch (RuntimeException malformed) {
            throw new IOException("Invalid release metadata", malformed);
        }
    }

    private static boolean isFalse(JsonObject o, String key) {
        var val = o.get(key);
        return val != null && val.isJsonPrimitive() && val.getAsJsonPrimitive().isBoolean() && !val.getAsBoolean();
    }

    private static String string(JsonObject o, String key) {
        var v = o.get(key);
        return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString() ? v.getAsString() : "";
    }

    private static int compare(String a, String b) {
        var left = a.split("\\."); var right = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int cmp = Integer.compare(Integer.parseInt(left[i]), Integer.parseInt(right[i]));
            if (cmp != 0) return cmp;
        }
        return 0;
    }

    private static final Set<String> BINARY_HOSTS =
            Set.of("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com");

    static boolean allowedRedirect(URI uri) {
        return !uri.isOpaque() && "https".equals(uri.getScheme()) && uri.getRawUserInfo() == null
                && uri.getRawFragment() == null && uri.getPort() == -1 && uri.getHost() != null
                && uri.getHost().equals(uri.getRawAuthority()) && BINARY_HOSTS.contains(uri.getHost());
    }

    /** Only after explicit player consent. Writes a new, verified staging file; never installs or runs it. */
    public static void download(Candidate c, Path destination) throws IOException, InterruptedException {
        download(c, destination, bytes -> {});
    }

    /** The callback receives cumulative bytes on the worker thread, not on Minecraft's main thread. */
    public static void download(Candidate c, Path destination, LongConsumer onReceived) throws IOException, InterruptedException {
        Objects.requireNonNull(onReceived);
        URI next = c.download();
        for (int i = 0; i <= 3; i++) {
            var request = HttpRequest.newBuilder(next).timeout(Duration.ofSeconds(15)).header("Accept",
                    "application/octet-stream").header("User-Agent", "MineFlux-Updater").GET().build();
            var res = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = res.body()) {
                if (Set.of(301, 302, 303, 307, 308).contains(res.statusCode())) {
                    var location = res.headers().firstValue("Location").orElseThrow(() -> new IOException("Missing redirect"));
                    try { next = next.resolve(location); }
                    catch (IllegalArgumentException bad) { throw new IOException("Invalid release redirect"); }
                    if (!allowedRedirect(next)) throw new IOException("Release redirect rejected");
                    continue;
                }
                if (res.statusCode() != 200) throw new IOException("Release download HTTP " + res.statusCode());
                var length = res.headers().firstValue("Content-Length");
                if (length.isPresent() && !Long.toString(c.size()).equals(length.get()))
                    throw new IOException("Release content length mismatch");
                try (var deadline = timeout(body, 120)) { writeVerified(body, c, destination, onReceived); }
                return;
            }
        }
        throw new IOException("Too many release redirects");
    }

    static void writeVerified(InputStream in, Candidate c, Path dest, LongConsumer onReceived) throws IOException {
        MessageDigest sha;
        try { sha = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        // CREATE_NEW fails before we acquire ownership; never delete or overwrite a pre-existing file.
        OutputStream sink = Files.newOutputStream(dest, CREATE_NEW, WRITE);
        boolean ok = false;
        try {
            try (sink) {
                long received = 0;
                byte[] buf = new byte[16 * 1024];
                for (int n; (n = in.read(buf)) != -1;) {
                    received += n;
                    if (received > c.size()) throw new IOException("Release exceeded declared size");
                    sink.write(buf, 0, n);
                    sha.update(buf, 0, n);
                    onReceived.accept(received);
                }
                if (received != c.size() || !HexFormat.of().formatHex(sha.digest()).equals(c.sha256()))
                    throw new IOException("Release truncated or digest mismatch");
            }
            ok = true;
        } finally { if (!ok) Files.deleteIfExists(dest); }
    }

    // HttpRequest.timeout covers headers; closing BodyHandlers.ofInputStream also bounds a stalled body.
    private interface Deadline extends AutoCloseable { @Override void close(); }
    private static Deadline timeout(InputStream stream, long seconds) {
        var alarm = DEADLINE.schedule(() -> { try { stream.close(); } catch (IOException ignored) {} },
                seconds, TimeUnit.SECONDS);
        return () -> alarm.cancel(false);
    }
}
