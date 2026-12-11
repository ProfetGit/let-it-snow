package io.github.profetgit.letitsnow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * `config/let_it_snow.json`, re-read when the file changes. Unknown keys are kept and missing keys get their
 * defaults. `tune` holds only the numbers someone set; `tune_defaults` is rewritten on every load as a reference.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;

    public boolean enabled = true;
    /** Falling snow drawn as single flakes in place of vanilla's columns. */
    public boolean snowfall = true;
    /** Snow drawn around fences, plants and other thin blocks standing in it. */
    public boolean snowFill = true;
    public boolean icicles = true;
    /** Snow sprays from running feet and bursts where something lands. */
    public boolean snowKick = true;
    /** Fires keep the snow around them melted. */
    public boolean warmth = true;
    /** Snow collecting on the backs of cows, sheep and horses out in snowfall. */
    public boolean snowBacks = true;
    /** Thrown snowballs leave a splat of snow where they hit. */
    public boolean snowballSplats = true;
    /** Windows: snow frame and sill snow. */
    public boolean glassFrost = true;
    /** Far-off sounds muffled while snow falls on covered ground. */
    public boolean hush = true;
    /** Snow driven sideways by gusts and thunder. */
    public boolean blizzard = true;
    /** Green light curtains on some clear nights in snowy places. */
    public boolean aurora = true;
    /** Northern lights show on one night in this many (1 = every night, when it is clear and cold). */
    public int auroraNights = 3;
    /** Milky Way, extra twinkling stars, moon halo. */
    public boolean nightSky = true;
    public boolean footprints = true;
    public boolean breath = true;
    /** Breath that reaches glass fogs it. */
    public boolean breathFog = true;
    /** Your own breath in first person. */
    public boolean ownBreath = true;
    /** Entity ids that breathe on top of the built-in list, and ids from the list that should not. */
    public java.util.List<String> breathersExtra = new java.util.ArrayList<>();
    public java.util.List<String> breathersOff = new java.util.ArrayList<>();
    /** Feel numbers set by hand (see {@link Tune}); missing keys take the defaults. */
    public Map<String, Double> tune = new LinkedHashMap<>();

    private static Config current = new Config();
    private static long stamp = -1;
    private static int poll;

    public static Config get() {
        return current;
    }

    private static Path file() {
        if (file == null) file = LetItSnow.platform().configDir().resolve(LetItSnow.ID + ".json");
        return file;
    }

    static void load() {
        JsonObject raw = read();
        Config c;
        try {
            c = GSON.fromJson(raw, Config.class);
        } catch (RuntimeException e) {
            LetItSnow.LOG.warn("Let it snow!: config has a bad value, using defaults ({})", e.toString());
            c = new Config();
        }
        if (c.tune == null) c.tune = new LinkedHashMap<>();
        if (c.breathersExtra == null) c.breathersExtra = new java.util.ArrayList<>();
        if (c.breathersOff == null) c.breathersOff = new java.util.ArrayList<>();
        c.tune.values().removeIf(v -> v == null || v.isNaN() || v.isInfinite());
        current = c;
        write(c, raw);
        LetItSnow.LOG.info("Let it snow!: config loaded");
    }

    private static JsonObject read() {
        try {
            if (Files.exists(file())) {
                JsonElement e = JsonParser.parseString(Files.readString(file()));
                if (e.isJsonObject()) return e.getAsJsonObject();
            }
        } catch (IOException | RuntimeException e) {
            LetItSnow.LOG.warn("Let it snow!: config unreadable, using defaults ({})", e.toString());
        }
        return new JsonObject();
    }

    private static void write(Config c, JsonObject raw) {
        JsonObject merged = GSON.toJsonTree(c).getAsJsonObject();
        for (String k : raw.keySet()) if (!merged.has(k)) merged.add(k, raw.get(k));
        merged.add("tune_defaults", GSON.toJsonTree(Tune.DEFAULTS));
        try {
            Files.createDirectories(file().getParent());
            String text = GSON.toJson(merged);
            if (!Files.exists(file()) || !Files.readString(file()).equals(text)) Files.writeString(file(), text);
            stamp = Files.getLastModifiedTime(file()).toMillis();
        } catch (IOException e) {
            LetItSnow.LOG.warn("Let it snow!: could not write the config ({})", e.toString());
        }
    }

    /** The settings screen changed a value. */
    public static void save() {
        write(current, read());
    }

    /** Every 40 client ticks (2 s): reload when the file's modification time changed. */
    static void pollReload() {
        if (++poll < 40) return;
        poll = 0;
        try {
            if (Files.exists(file()) && Files.getLastModifiedTime(file()).toMillis() != stamp) load();
        } catch (IOException ignored) {
        }
    }
}
