package io.github.profetgit.letitsnow;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Feel numbers. They live in the config's "tune" object, which is re-read when the file changes.
 * {@code -Dlet_it_snow.tune.<key>=<value>} overrides one for a test run.
 */
public final class Tune {
    static final Map<String, Double> DEFAULTS = new LinkedHashMap<>();

    /** Ticks of snowfall per phase of the snow on fences and walls. */
    public static final String SNOW_PHASE = def("snow.phase", 900);
    /** Blocks sideways that snow drifts in under a roof or eave from open sky. */
    public static final String SNOW_DRIFT = def("snow.drift", 3);
    /** Ticks of steady snowfall for an animal's back to fill with snow. */
    public static final String BACKS_FILL = def("backs.fill", 1500);

    // arriving winter: seconds to cover or thaw, chunk sections re-meshed per tick
    public static final String WINTER_SECONDS = def("winter.seconds", 120);
    public static final String WINTER_REMESH = def("winter.remesh", 12);

    /** Ticks per icicle phase while it snows; 2.5 times that in dry cold. */
    public static final String ICE_PHASE = def("ice.phase", 1200);

    // footprints: ticks a print lasts, and while rain or snow falls on it
    public static final String PRINT_LIFE = def("prints.life", 1200);
    public static final String PRINT_SNOWING = def("prints.snowing", 400);
    /** Depth of prints in snow under a shader pack (snow-white tint at this share of the plain depth). */
    public static final String PRINT_SHADER_SNOW = def("prints.snow.shaders", 1.2);
    /** Factor on every body's stride. */
    public static final String PRINT_STRIDE = def("prints.stride", 1);
    public static final String PRINT_ALPHA = def("prints.alpha", 1);
    public static final String PRINT_CAP = def("prints.cap", 400);
    public static final String PRINT_RANGE = def("prints.range", 48);

    // cold breath: ticks between puffs, how long after a sprint they come fast
    public static final String BREATH_IDLE = def("breath.idle", 70);
    public static final String BREATH_WALK = def("breath.walk", 40);
    public static final String BREATH_SPRINT = def("breath.sprint", 20);
    public static final String BREATH_PANT = def("breath.pant", 16);
    public static final String BREATH_HEAVY = def("breath.heavy", 100);
    public static final String BREATH_LIFE = def("breath.life", 40);
    public static final String BREATH_SIZE = def("breath.size", 1);
    public static final String BREATH_ALPHA = def("breath.alpha", 0.8);
    /** Opacity of your own first-person breath, relative to the others. */
    public static final String BREATH_OWN = def("breath.own", 0.6);
    public static final String BREATH_RANGE = def("breath.range", 24);
    public static final String BREATH_COUNT = def("breath.count", 20);
    /** Blocks a tick out of the mouth, the share of the breather's own motion it starts with, and its loss each tick. */
    public static final String BREATH_OUT = def("breath.out", 0.085);
    public static final String BREATH_CARRY = def("breath.carry", 1);
    public static final String BREATH_DRAG = def("breath.drag", 0.12);
    /** Blocks a tick it ends up climbing, and drifting in a full gust. */
    public static final String BREATH_RISE = def("breath.rise", 0.008);
    public static final String BREATH_WIND = def("breath.wind", 0.022);
    /** Your own breath: how far in front of the eyes it starts, and the opacity left at the crosshair. */
    public static final String BREATH_OWN_AHEAD = def("breath.own.ahead", 0.34);
    /** Your own breath starts this many ticks of your forward motion further ahead, so you see it before you pass it. */
    public static final String BREATH_OWN_LEAD = def("breath.own.lead", 3);
    public static final String BREATH_CLEAR = def("breath.clear", 0.3);

    // the weather's factor on the wind that drifts breath
    public static final String WIND_RAIN = def("wind.rain", 1.5);
    public static final String WIND_THUNDER = def("wind.thunder", 2.5);
    /** Sky light from which the wind reaches a breath. */
    public static final String BREATH_WIND_SKY = def("breath.wind.sky", 13);

    // snowy hush: blocks within which sounds stay clear and from which they are fully muffled, volume and treble left there
    public static final String HUSH_NEAR = def("hush.near", 4);
    public static final String HUSH_FAR = def("hush.far", 24);
    public static final String HUSH_GAIN = def("hush.gain", 0.25);
    public static final String HUSH_HIGH = def("hush.high", 0.03);

    private Tune() {}

    public static String def(String key, double value) {
        DEFAULTS.put(key, value);
        return key;
    }

    public static double get(String key) {
        String dev = System.getProperty("let_it_snow.tune." + key);
        if (dev != null && !dev.isEmpty()) return Double.parseDouble(dev);
        Double v = Config.get().tune.get(key);
        return v != null ? v : DEFAULTS.get(key);
    }
}
