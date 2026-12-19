package com.pinnacle.pop.client.music;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Resolves custom planet music sources in the background: local files, direct {@code .ogg}/{@code .wav} HTTP links,
 * and YouTube video URLs (bootstrapping {@code yt-dlp} + {@code ffmpeg} on demand into the mod's tools folder
 * and caching extracted Vorbis {@code .ogg} files locally).
 */
public final class YouTubeAudioFetcher {
    private static final Logger LOG = LoggerFactory.getLogger("pinnacleofpower");
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    private static final String YT_DLP_WIN_URL = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe";
    private static final String YT_DLP_UNIX_URL = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp";
    private static final String FFMPEG_WIN_ZIP_URL = "https://github.com/yt-dlp/FFmpeg-Builds/releases/latest/download/ffmpeg-master-latest-win64-gpl.zip";

    private static final ConcurrentHashMap<String, String> STATUS = new ConcurrentHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PoP-Music-Fetcher");
        t.setDaemon(true);
        return t;
    });

    private YouTubeAudioFetcher() {}

    public static boolean isYouTubeUrl(String source) {
        if (source == null) return false;
        String low = source.trim().toLowerCase(Locale.ROOT);
        if (!low.startsWith("http://") && !low.startsWith("https://")) return false;
        try {
            URI uri = URI.create(source.trim());
            String host = uri.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            if (host.equals("youtu.be") || host.endsWith(".youtu.be")) {
                return uri.getPath() != null && uri.getPath().length() > 1;
            }
            if (host.equals("youtube.com") || host.endsWith(".youtube.com") || host.equals("youtube-nocookie.com") || host.endsWith(".youtube-nocookie.com")) {
                String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
                return path.startsWith("/watch") || path.startsWith("/shorts/") || path.startsWith("/embed/");
            }
        } catch (IllegalArgumentException ignored) {
            return false;
        }
        return false;
    }

    public static boolean isDirectHttpUrl(String source) {
        if (source == null) return false;
        String low = source.trim().toLowerCase(Locale.ROOT);
        if (!low.startsWith("http://") && !low.startsWith("https://")) return false;
        try {
            URI uri = URI.create(source.trim());
            String path = uri.getPath();
            if (path == null) return false;
            String p = path.toLowerCase(Locale.ROOT);
            return p.endsWith(".ogg") || p.endsWith(".wav");
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    public static String cacheKey(String source) {
        String clean = source == null ? "" : source.trim();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(clean.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                sb.append(String.format(Locale.ROOT, "%02x", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Path cachedFile(String source) {
        String ext = (source != null && source.trim().toLowerCase(Locale.ROOT).contains(".wav") && isDirectHttpUrl(source))
                ? ".wav" : ".ogg";
        return PlanetMusicConfig.cacheDir().resolve(cacheKey(source) + ext);
    }

    public static Path resolveLocalPath(String source) {
        if (source == null) return null;
        String clean = source.trim();
        if (clean.isEmpty() || clean.startsWith("http://") || clean.startsWith("https://")) return null;
        try {
            if (clean.toLowerCase(Locale.ROOT).startsWith("file:")) {
                return Path.of(URI.create(clean));
            }
            return Path.of(clean);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String status(String source) {
        if (source == null || source.isBlank()) return "Not set";
        String s = STATUS.get(source.trim());
        if (s != null) return s;
        Path local = resolveLocalPath(source);
        if (local != null) return Files.isRegularFile(local) ? "Local file ready" : "Local file missing";
        Path cached = cachedFile(source);
        try {
            if (Files.isRegularFile(cached) && Files.size(cached) > 1024) return "Cached";
        } catch (IOException ignored) {}
        return isYouTubeUrl(source) ? "Ready to fetch from YouTube"
                : isDirectHttpUrl(source) ? "Ready to download" : "Unknown source";
    }

    public static void resolveAsync(String source, Consumer<Path> onReady, Consumer<String> onError) {
        String clean = source == null ? "" : source.trim();
        if (clean.isEmpty()) {
            if (onError != null) onError.accept("Empty audio source");
            return;
        }

        // Fast-path synchronous checks on local/cached files
        Path local = resolveLocalPath(clean);
        if (local != null) {
            if (Files.isRegularFile(local)) {
                STATUS.put(clean, "Local file ready");
                if (onReady != null) onReady.accept(local);
            } else {
                String msg = "File not found: " + local.getFileName();
                STATUS.put(clean, "Error: " + msg);
                if (onError != null) onError.accept(msg);
            }
            return;
        }

        Path cached = cachedFile(clean);
        try {
            if (Files.isRegularFile(cached) && Files.size(cached) > 1024) {
                STATUS.put(clean, "Cached");
                if (onReady != null) onReady.accept(cached);
                return;
            }
        } catch (IOException ignored) {}

        STATUS.put(clean, isYouTubeUrl(clean) ? "Queued for YouTube fetch..." : "Downloading audio...");
        WORKER.submit(() -> {
            try {
                Path result;
                if (isYouTubeUrl(clean)) {
                    result = fetchYouTube(clean, cached);
                } else if (isDirectHttpUrl(clean)) {
                    result = downloadDirect(clean, cached);
                } else {
                    throw new IllegalArgumentException("Unsupported URL (use YouTube link or .ogg/.wav path)");
                }
                STATUS.put(clean, "Cached");
                if (onReady != null) onReady.accept(result);
            } catch (Exception ex) {
                String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                if (msg.length() > 110) msg = msg.substring(0, 107) + "...";
                STATUS.put(clean, "Error: " + msg);
                LOG.warn("Failed to resolve planet music '{}': {}", clean, ex.getMessage());
                if (onError != null) onError.accept(msg);
            }
        });
    }

    private static Path downloadDirect(String url, Path target) throws Exception {
        STATUS.put(url, "Downloading audio file...");
        Files.createDirectories(target.getParent());
        Path tmp = Files.createTempFile(target.getParent(), "dl-", ".tmp");
        try {
            downloadFile(url, tmp);
            if (Files.size(tmp) <= 1024) throw new IOException("Downloaded audio is empty");
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static Path fetchYouTube(String url, Path target) throws Exception {
        Path toolsDir = PlanetMusicConfig.toolsDir();
        Files.createDirectories(toolsDir);
        Files.createDirectories(target.getParent());

        Path ytDlp = ensureYtDlp(url, toolsDir);
        Path ffmpeg = ensureFfmpeg(url, toolsDir);

        STATUS.put(url, "Fetching audio from YouTube...");
        String key = cacheKey(url);
        Path tempOutDir = Files.createTempDirectory(target.getParent(), "yt-");
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(ytDlp.toString());
            cmd.add("--no-playlist");
            cmd.add("--no-warnings");
            cmd.add("-x");
            cmd.add("--audio-format");
            cmd.add("vorbis");
            cmd.add("--audio-quality");
            cmd.add("5");
            if (ffmpeg != null) {
                cmd.add("--ffmpeg-location");
                cmd.add(ffmpeg.getParent().toString());
            }
            cmd.add("-o");
            cmd.add(tempOutDir.resolve(key + ".%(ext)s").toString());
            cmd.add(url);

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean finished = proc.waitFor(4, TimeUnit.MINUTES);
            if (!finished) {
                proc.destroyForcibly();
                throw new IOException("YouTube download timed out");
            }
            if (proc.exitValue() != 0) {
                String tail = lastNonBlankLine(output);
                throw new IOException(tail.isEmpty() ? ("yt-dlp exited with " + proc.exitValue()) : tail);
            }

            Path produced = tempOutDir.resolve(key + ".ogg");
            if (!Files.isRegularFile(produced)) {
                try (var stream = Files.list(tempOutDir)) {
                    produced = stream.filter(p -> p.getFileName().toString().endsWith(".ogg"))
                            .findFirst().orElse(produced);
                }
            }
            if (!Files.isRegularFile(produced) || Files.size(produced) <= 1024) {
                throw new IOException("No valid .ogg audio produced by yt-dlp");
            }
            Files.move(produced, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } finally {
            deleteRecursively(tempOutDir);
        }
    }

    private static Path ensureYtDlp(String key, Path toolsDir) throws Exception {
        String exeName = WINDOWS ? "yt-dlp.exe" : "yt-dlp";
        Path local = toolsDir.resolve(exeName);
        if (Files.isRegularFile(local)) return local;
        Path onPath = findOnPath(exeName);
        if (onPath != null) return onPath;

        STATUS.put(key, "Downloading yt-dlp...");
        Path tmp = Files.createTempFile(toolsDir, "ytdlp-", ".tmp");
        try {
            downloadFile(WINDOWS ? YT_DLP_WIN_URL : YT_DLP_UNIX_URL, tmp);
            Files.move(tmp, local, StandardCopyOption.REPLACE_EXISTING);
            local.toFile().setExecutable(true);
            return local;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static Path ensureFfmpeg(String key, Path toolsDir) throws Exception {
        String exeName = WINDOWS ? "ffmpeg.exe" : "ffmpeg";
        Path local = toolsDir.resolve(exeName);
        if (Files.isRegularFile(local)) return local;
        Path onPath = findOnPath(exeName);
        if (onPath != null) return onPath;
        if (!WINDOWS) {
            throw new IOException("ffmpeg not found in PATH or config/pinnacleofpower/tools/");
        }

        STATUS.put(key, "Downloading ffmpeg...");
        Path zipTmp = Files.createTempFile(toolsDir, "ffmpeg-", ".zip");
        try {
            downloadFile(FFMPEG_WIN_ZIP_URL, zipTmp);
            try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipTmp))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String name = entry.getName().toLowerCase(Locale.ROOT);
                    if (name.endsWith("/bin/ffmpeg.exe") || name.equals("ffmpeg.exe")) {
                        Files.copy(zis, local, StandardCopyOption.REPLACE_EXISTING);
                    } else if (name.endsWith("/bin/ffprobe.exe") || name.equals("ffprobe.exe")) {
                        Files.copy(zis, toolsDir.resolve("ffprobe.exe"), StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            if (!Files.isRegularFile(local)) {
                throw new IOException("ffmpeg.exe not found inside archive");
            }
            return local;
        } finally {
            Files.deleteIfExists(zipTmp);
        }
    }

    private static Path findOnPath(String executable) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null || pathEnv.isBlank()) return null;
        String sep = WINDOWS ? ";" : ":";
        for (String entry : pathEnv.split(sep)) {
            if (entry.isBlank()) continue;
            try {
                Path candidate = Path.of(entry.trim()).resolve(executable);
                if (Files.isRegularFile(candidate)) return candidate;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static void downloadFile(String url, Path dest) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "PinnacleOfPower-Mod")
                .timeout(Duration.ofMinutes(4))
                .GET().build();
        HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException("HTTP " + resp.statusCode() + " from " + url);
        }
        try (InputStream in = resp.body()) {
            Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String lastNonBlankLine(String text) {
        String[] lines = text.split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (!line.isEmpty()) return line;
        }
        return "";
    }

    private static void deleteRecursively(Path dir) {
        try (var walk = Files.walk(dir)) {
            walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        } catch (IOException ignored) {}
    }
}
