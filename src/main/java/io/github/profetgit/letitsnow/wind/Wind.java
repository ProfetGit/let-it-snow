package io.github.profetgit.letitsnow.wind;

import io.github.profetgit.letitsnow.Tune;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The built-in wind (drifts the breath): a slowly turning direction and gusts that travel across the land, computed from the
 * level's game time alone, so every client with the mod sees the same wind. Every period divides 48000 ticks, so game
 * time is taken modulo 48000 and old worlds don't stutter.
 */
public final class Wind {
    private static final double TAU = Math.PI * 2;
    static final int CYCLE = 48000;
    /** Blocks per tick a gust front moves (5 blocks per second). */
    static final double GUST_SPEED = 0.25;
    /** Gust fronts travel along the wind's mean heading: measured along the turning one, they raced far from 0, 0. */
    private static final double FRONT_X = Math.cos(0.7), FRONT_Z = Math.sin(0.7);

    private Wind() {}

    /** Game time in ticks (modulo the cycle) with the frame's partial tick. */
    public static double time(ClientLevel level, float partial) {
        return Math.floorMod(level.getGameTime(), CYCLE) + partial;
    }

    /** Wind direction in radians (0 = towards +x). */
    public static double direction(double t) {
        return 0.7 + 0.55 * Math.sin(TAU * t / 4800) + 0.25 * Math.sin(TAU * t / 1200 + 1.1);
    }

    /** Gust strength 0..1 at a place: the same gust arrives downwind a little later. */
    public static double gust(double t, double x, double z) {
        double s = t - along(x, z) / GUST_SPEED;
        double g = 0.5 + 0.28 * Math.sin(TAU * s / 160 + 1.3) + 0.22 * Math.sin(TAU * s / 96 + 0.4) + 0.16 * Math.sin(TAU * s / 250 + 2.1)
            + 0.08 * Math.sin(TAU * s / 40 + 0.7);
        g = Math.clamp(g, 0, 1);
        return g * g * (3 - 2 * g);
    }

    static double along(double x, double z) {
        return x * FRONT_X + z * FRONT_Z;
    }

    /** The weather's factor on the wind: 1 dry, more in rain and thunder (fades with the weather). */
    public static double weather(ClientLevel level, float partial) {
        double rain = level.getRainLevel(partial), thunder = level.getThunderLevel(partial);
        double f = 1 + (Tune.get(Tune.WIND_RAIN) - 1) * rain;
        return f + (Tune.get(Tune.WIND_THUNDER) - Tune.get(Tune.WIND_RAIN)) * thunder;
    }
}
