package io.github.profetgit.letitsnow;

import io.github.profetgit.letitsnow.breath.Breath;
import io.github.profetgit.letitsnow.platform.Platform;
import io.github.profetgit.letitsnow.prints.Prints;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.snow.SnowFill;
import io.github.profetgit.letitsnow.snow.WindowGlass;
import io.github.profetgit.letitsnow.sound.Hush;
import io.github.profetgit.letitsnow.winter.Winter;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entry point. Everything the mod does is visual and client-side. */
public final class LetItSnow {
    public static final String ID = "let_it_snow";
    public static final Logger LOG = LoggerFactory.getLogger("Let it snow!");

    private static Platform platform;

    private LetItSnow() {}

    public static Platform platform() {
        return platform;
    }

    /** Called by the loader's entry class. */
    public static void init(Platform p) {
        platform = p;
        Config.load();
        LOG.info("Let it snow! loaded on {}", p.loader());
    }

    /** End of every client tick (paused or not). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Config.pollReload();
        Clock.tick(mc);
        WindowGlass.tick();
        Breath.tick();
        Prints.tick();
        Winter.tick(mc);
        SnowFill.tick(mc);
        SnowCaps.tick(mc);
        SnowBacks.tick(mc);
        Icicles.tick(mc);
        Hush.tick(mc);
    }

    /** The client level is about to change (join, dimension change, respawn into a new level, disconnect). */
    public static void levelChanged() {
        Clock.reset();
        WindowGlass.clear();
        Breath.clear();
        Prints.clear();
        Winter.clear();
        SnowCaps.clear();
        SnowBacks.clear();
        Icicles.clear();
    }
}
