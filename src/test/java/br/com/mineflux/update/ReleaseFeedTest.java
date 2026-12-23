package br.com.mineflux.update;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;

/** Offline contract tests: never contacts GitHub; run main with Java 21 + Gson. */
public final class ReleaseFeedTest {
    private static final byte[] SAMPLE = "candidate bytes".getBytes(StandardCharsets.UTF_8);
    private static final String URL = "https://github.com/Kaihub12/Mineflux-V.0/releases/download/v1.10.0/mineflux-1.10.0.jar";
    private static String release, asset;
    private static void test(boolean yes) { if (!yes) throw new AssertionError(); }
    private static void invalid(String body) throws IOException { test(ReleaseFeed.parse("1.9.99", body).isEmpty()); }

    public static void main(String[] args) throws Exception {
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(SAMPLE));
        asset = """
                {"name":"mineflux-1.10.0.jar","state":"uploaded","browser_download_url":"%s","size":%d,"digest":"sha256:%s"}
                """.formatted(URL, SAMPLE.length, sha);
        release = """
                {"draft":false,"prerelease":false,"tag_name":"v1.10.0","assets":[%s]}
                """.formatted(asset);
        var c = ReleaseFeed.parse("1.9.99", release).orElseThrow();
        test(c.version().equals("1.10.0") && c.sha256().equals(sha));
        for (var installed : new String[]{"1.10.0","1.10.1","2.0.0","unknown","1.2","01.2.3","1.2.3-SNAPSHOT"})
            test(ReleaseFeed.parse(installed, release).isEmpty());
        for (var key : new String[]{"draft","prerelease"}) {
            invalid(release.replace("\"" + key + "\":false", "\"" + key + "\":true"));
            invalid(release.replace("\"" + key + "\":false", "\"" + key + "\":\"false\""));
        }
        invalid(release.replace("v1.10.0","v1.10.0-test"));
        invalid(release.replace(URL, URL + "?mirror=test"));
        invalid(release.replace(URL, URL.replace("github.com", "other.example")));
        invalid(release.replace("mineflux-1.10.0.jar", "mineflux-1.10.0-sources.jar"));
        try { ReleaseFeed.parse("1.9.99", "{"); throw new AssertionError("malformed accepted"); }
        catch (IOException expected) { /* invalid metadata is not trusted */ }
        invalid(release.replace(URL, URL.replace("Kaihub12", "Other")));
        invalid(release.replace("sha256:" + sha,""));
        invalid(release.replace("uploaded","incomplete"));
        invalid(release.replace("\"size\":" + SAMPLE.length,"\"size\":33554433"));
        invalid(release.replace(asset, asset + "," + asset));
        for (var url : new String[]{"http://github.com/x","https://evil.test/x","https://github.com.evil.test/x",
                "https://t@github.com/x","https://objects.githubusercontent.com:444/x","https://github.com/path#frag"})
            test(!ReleaseFeed.allowedRedirect(URI.create(url)));
        test(ReleaseFeed.allowedRedirect(URI.create("https://release-assets.githubusercontent.com/a?sig=ok")));
        var dir = Files.createTempDirectory("mf-feed-test-");
        var part = dir.resolve("candidate.part");
        var progress = new java.util.concurrent.atomic.AtomicLong();
        try {
            for (var payload : new byte[][]{new byte[]{0}, new byte[SAMPLE.length], new byte[SAMPLE.length + 1]}) {
                try {
                    ReleaseFeed.writeVerified(new ByteArrayInputStream(payload), c, part, progress::set);
                    throw new AssertionError("storage should have failed");
                } catch (IOException expected) { test(!Files.exists(part)); }
            }
            ReleaseFeed.writeVerified(new ByteArrayInputStream(SAMPLE), c, part, progress::set);
            test(Arrays.equals(SAMPLE, Files.readAllBytes(part)) && progress.get() == SAMPLE.length);
            try {
                ReleaseFeed.writeVerified(new ByteArrayInputStream(new byte[]{0}), c, part, progress::set);
                throw new AssertionError("must not overwrite");
            } catch (IOException expected) { test(Arrays.equals(SAMPLE, Files.readAllBytes(part))); }
        } finally { Files.deleteIfExists(part); Files.deleteIfExists(dir); }
        System.out.println("ReleaseFeedTest OK: stable upgrades, official URLs, bounded integrity and no overwrite");
    }
}
