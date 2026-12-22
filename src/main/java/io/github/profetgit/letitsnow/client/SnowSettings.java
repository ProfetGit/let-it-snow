package io.github.profetgit.letitsnow.client;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.profetsettings.ModDef;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.Setting;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Let it snow! on the shared Profet settings screen (tools/ProfetSettings), bound to config/let_it_snow.json. */
public final class SnowSettings {
    private SnowSettings() {}

    public static void register() {
        ProfetSettings.register(LetItSnow.ID, SnowSettings::create);
    }

    private static Setting bool(String k, String label, String desc, Function<Config, Boolean> get, BiConsumer<Config, Boolean> set) {
        return Setting.bool(k, label, desc, () -> get.apply(Config.get()), v -> set.accept(Config.get(), v), get.apply(new Config()));
    }

    public static ModDef create() {
        ModDef m = new ModDef(LetItSnow.ID, "Let it snow!", "Snow", ProfetSettings.modVersion(LetItSnow.ID),
            "Snow that settles on everything.", "let_it_snow:icon.png")
            .issues("ProfetGit/let-it-snow");
        m.onChange = Config::save;
        m.group("Everything",
            bool("enabled", "Let it snow!", "Turns every effect of the mod on or off.", c -> c.enabled, (c, v) -> c.enabled = v).preview("enabled"));
        m.group("Snow",
            bool("snowFill", "Snow around things", "Fences, flowers, grass and other thin blocks standing in snow get snow around them.", c -> c.snowFill, (c, v) -> c.snowFill = v).preview("snowFill"),
            bool("icicles", "Icicles", "In cold places icicles grow under roof edges, and fall and shatter when the roof is broken.", c -> c.icicles, (c, v) -> c.icicles = v).preview("icicles"),
            bool("snowBacks", "Snowy animals and players", "Cows, sheep, horses and players out in snowfall slowly collect snow on backs, hats and shoulders, then shake it off.", c -> c.snowBacks, (c, v) -> c.snowBacks = v).preview("snowBacks"),
            bool("snowballSplats", "Snowball splats", "Thrown snowballs leave a splat of snow on walls, windows, animals and players that slowly slides off.", c -> c.snowballSplats, (c, v) -> c.snowballSplats = v).preview("snowballSplats"),
            bool("glassFrost", "Snowy windows", "In snowy places windows get a snow frame and snow on the sill.", c -> c.glassFrost, (c, v) -> c.glassFrost = v).preview("glassFrost"));
        m.group("Winter",
            bool("snowKick", "Kicked-up snow", "Snow sprays behind anyone sprinting through it and puffs up where they land.", c -> c.snowKick, (c, v) -> c.snowKick = v),
            bool("warmth", "Warm fires", "Lit campfires, furnaces and fires melt the thin snow around them, leaving damp ground; icicles nearby drip.", c -> c.warmth, (c, v) -> c.warmth = v),
            bool("snowfall", "Cozy snowfall", "Falling snow is single soft flakes that drift and sway, near and far, in place of the game's flat sheets.", c -> c.snowfall, (c, v) -> c.snowfall = v).preview("snowfall"),
            bool("blizzard", "Blizzards", "In a thunderstorm in snowy places the snow streaks sideways on the wind, loose snow skims the ground and the view whites out.", c -> c.blizzard, (c, v) -> c.blizzard = v));
        m.group("Sky",
            bool("aurora", "Northern lights", "On some clear nights in snowy places, green light curtains ripple over the northern sky.", c -> c.aurora, (c, v) -> c.aurora = v),
            Setting.range("auroraNights", "How often the northern lights come", "How many clear nights in snowy places have northern lights: every night, or one night in so many.", 1, 20,
                () -> Config.get().auroraNights, v -> Config.get().auroraNights = v, new Config().auroraNights)
                .format(v -> v <= 1 ? "Every night" : "1 night in " + v),
            bool("nightSky", "Deeper night sky", "A faint Milky Way, extra stars and a soft halo round the moon, with a thin ring on some bright nights.", c -> c.nightSky, (c, v) -> c.nightSky = v));
        m.group("Sound",
            bool("hush", "Snowy hush", "While snow falls on snowy ground, far-off sounds turn soft and muffled. Sounds inside your house stay clear.", c -> c.hush, (c, v) -> c.hush = v).preview("hush"));
        m.group("Cold",
            bool("footprints", "Footprints", "Feet leave prints in snow, sand and soft ground.", c -> c.footprints, (c, v) -> c.footprints = v).preview("footprints"),
            bool("breath", "Cold breath", "Breath fogs where it is cold. Off when Particles is set to Minimal.", c -> c.breath, (c, v) -> c.breath = v).preview("breath"),
            bool("breathFog", "Breath on glass", "Breath that reaches a window mists it, then the mist clears from the edges inwards.", c -> c.breathFog, (c, v) -> c.breathFog = v),
            bool("ownBreath", "Your own breath", "See your own breath in first person.", c -> c.ownBreath, (c, v) -> c.ownBreath = v).preview("ownBreath"));
        //? if >=26.3
        io.github.profetgit.letitsnow.ui.Scenes.add(m);
        m.preset("Default");
        return m;
    }
}
