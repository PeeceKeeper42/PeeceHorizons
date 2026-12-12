package com.peecekeeper42.peecehorizons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The whole client configuration. It is deliberately a plain JSON file, so it can be edited by hand
 * without any config library, and a broken file never prevents the game from starting.
 */
public final class PeeceConfig {
    public enum ColorMode { XAERO, DH }

    public static final String FILE_NAME = "peecehorizons.json";
    private static final Logger LOG = LoggerFactory.getLogger(PeeceHorizons.MOD_ID);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static volatile boolean enabled = true;
    private static volatile ColorMode colorMode = ColorMode.XAERO;
    private static volatile double shadeStrength = 1.0;
    private static volatile boolean paintOnlyUnexplored = true;
    private static volatile boolean paintMinimap = true;
    private static volatile boolean paintWorldMap = true;
    private static volatile boolean debugLogging = false;
    private static volatile int cacheRegions = 48;
    private static volatile Path path;
    private static volatile long lastModified;
    private static int pollCounter;

    private PeeceConfig() {
    }

    public static synchronized void load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        path = p;
        if (Files.notExists(p)) {
            save();
            rememberTimestamp(p);
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) {
                throw new IOException("the root JSON value is not an object");
            }
            JsonObject json = element.getAsJsonObject();
            enabled = bool(json, "enabled", enabled);
            colorMode = colorMode(json, "colorMode", colorMode);
            shadeStrength = clamp(number(json, "shadeStrength", shadeStrength), 0.0, 1.0);
            paintOnlyUnexplored = bool(json, "paintOnlyUnexplored", paintOnlyUnexplored);
            paintMinimap = bool(json, "paintMinimap", paintMinimap);
            paintWorldMap = bool(json, "paintWorldMap", paintWorldMap);
            debugLogging = bool(json, "debugLogging", debugLogging);
            cacheRegions = (int) clamp(number(json, "cacheRegions", cacheRegions), 4, 256);
        } catch (Exception e) {
            LOG.warn("[PeeceHorizons] Could not read {}; using the current in-memory settings", p, e);
        }
        rememberTimestamp(p);
    }

    public static synchronized void save() {
        Path p = path;
        if (p == null) {
            p = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
            path = p;
        }
        JsonObject json = new JsonObject();
        json.addProperty("enabled", enabled);
        json.addProperty("colorMode", colorMode.name());
        json.addProperty("shadeStrength", shadeStrength);
        json.addProperty("paintOnlyUnexplored", paintOnlyUnexplored);
        json.addProperty("paintMinimap", paintMinimap);
        json.addProperty("paintWorldMap", paintWorldMap);
        json.addProperty("debugLogging", debugLogging);
        json.addProperty("cacheRegions", cacheRegions);
        try {
            Files.createDirectories(p.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
                GSON.toJson(json, writer);
                writer.newLine();
            }
        } catch (IOException e) {
            LOG.warn("[PeeceHorizons] Could not write {}", p, e);
        }
    }

    /**
     * Client tick: notices an edit to the JSON file and reloads it. Checked roughly once every five seconds
     * so the tick loop does not touch the disk on every frame.
     *
     * @return true when the file changed and was reloaded
     */
    public static synchronized boolean poll() {
        if (++pollCounter < 100) return false;
        pollCounter = 0;
        Path p = path;
        if (p == null) return false;
        try {
            long modified = Files.getLastModifiedTime(p).toMillis();
            if (modified == lastModified) return false;
            load();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static void rememberTimestamp(Path p) {
        try {
            lastModified = Files.getLastModifiedTime(p).toMillis();
        } catch (IOException ignored) {
            // A missing or inaccessible file simply means no reload until it appears again.
        }
    }

    public static Path path() {
        return path;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static ColorMode colorMode() {
        return colorMode;
    }

    public static double shadeStrength() {
        return shadeStrength;
    }

    public static boolean paintOnlyUnexplored() {
        return paintOnlyUnexplored;
    }

    public static boolean paintMinimap() {
        return paintMinimap;
    }

    public static boolean paintWorldMap() {
        return paintWorldMap;
    }

    public static boolean debugLogging() {
        return debugLogging;
    }

    public static int cacheRegions() {
        return cacheRegions;
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        try {
            return json.has(key) ? json.get(key).getAsBoolean() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static double number(JsonObject json, String key, double fallback) {
        try {
            return json.has(key) ? json.get(key).getAsDouble() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static ColorMode colorMode(JsonObject json, String key, ColorMode fallback) {
        try {
            return json.has(key) ? ColorMode.valueOf(json.get(key).getAsString().toUpperCase(Locale.ROOT))
                    : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
