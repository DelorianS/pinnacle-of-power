package com.pinnacle.pop.client.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent configuration mapping dimension IDs (e.g. {@code pinnacleofpower:coruscant}) to custom music sources
 * (YouTube URLs or local {@code .ogg}/{@code .wav} paths).
 */
public final class PlanetMusicConfig {
    private static final Logger LOG = LoggerFactory.getLogger("pinnacleofpower");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static float volume = 0.85f;
    private static final LinkedHashMap<String, String> TRACKS = new LinkedHashMap<>();
    private static boolean loaded;

    private PlanetMusicConfig() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("pinnacleofpower");
    }

    public static Path defaultFile() {
        return configDir().resolve("planet_music.json");
    }

    public static Path cacheDir() {
        return configDir().resolve("music").resolve("cache");
    }

    public static Path toolsDir() {
        return configDir().resolve("tools");
    }

    public static synchronized void ensureLoaded() {
        if (!loaded) load();
    }

    public static synchronized void load() {
        load(defaultFile());
        loaded = true;
    }

    public static synchronized void load(Path file) {
        TRACKS.clear();
        volume = 0.85f;
        if (!Files.isRegularFile(file)) return;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) return;
            JsonObject obj = parsed.getAsJsonObject();
            if (obj.has("volume") && obj.get("volume").isJsonPrimitive()) {
                volume = Mth.clamp(obj.get("volume").getAsFloat(), 0f, 1f);
            }
            if (obj.has("tracks") && obj.get("tracks").isJsonObject()) {
                JsonObject map = obj.getAsJsonObject("tracks");
                for (var entry : map.entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) {
                        String dim = entry.getKey().trim();
                        String src = entry.getValue().getAsString().trim();
                        if (!dim.isEmpty() && !src.isEmpty()) {
                            TRACKS.put(dim, src);
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG.warn("Failed to read planet music config {}", file, e);
        }
    }

    public static synchronized void save() {
        save(defaultFile());
    }

    public static synchronized void save(Path file) {
        try {
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            JsonObject root = new JsonObject();
            root.addProperty("volume", volume);
            JsonObject tracksObj = new JsonObject();
            for (var entry : TRACKS.entrySet()) {
                tracksObj.addProperty(entry.getKey(), entry.getValue());
            }
            root.add("tracks", tracksObj);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Failed to save planet music config {}", file, e);
        }
    }

    public static synchronized float volume() {
        return volume;
    }

    public static synchronized void setVolume(float v) {
        volume = Mth.clamp(v, 0f, 1f);
    }

    public static synchronized String getTrack(String dimension) {
        if (dimension == null) return null;
        return TRACKS.get(dimension);
    }

    public static synchronized void setTrack(String dimension, String source) {
        if (dimension == null || dimension.isBlank()) return;
        String clean = source == null ? "" : source.trim();
        if (clean.isEmpty()) TRACKS.remove(dimension.trim());
        else TRACKS.put(dimension.trim(), clean);
    }

    public static synchronized boolean removeTrack(String dimension) {
        if (dimension == null) return false;
        return TRACKS.remove(dimension.trim()) != null;
    }

    public static synchronized Map<String, String> allTracks() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(TRACKS));
    }

    public static synchronized void clearAll() {
        TRACKS.clear();
        volume = 0.85f;
    }
}
