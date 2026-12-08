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
            "Snow that settles on everything.", "let_it_snow:icon.png");
        m.onChange = Config::save;
        m.group("Everything",
            bool("enabled", "Let it snow!", "Turns every effect of the mod on or off.", c -> c.enabled, (c, v) -> c.enabled = v));
        m.group("Snow",
            bool("snowFill", "Snow around things", "Fences, flowers, grass and other thin blocks standing in snow get snow around them.", c -> c.snowFill, (c, v) -> c.snowFill = v),
            bool("icicles", "Icicles", "In cold places icicles grow under roof edges, and fall and shatter when the roof is broken.", c -> c.icicles, (c, v) -> c.icicles = v).preview("icicles"),
            bool("snowBacks", "Snowy animal backs", "Cows, sheep and horses out in snowfall slowly collect snow on their backs, then shake it off.", c -> c.snowBacks, (c, v) -> c.snowBacks = v),
            bool("glassFrost", "Snowy windows", "In snowy places windows get a snow frame and snow on the sill.", c -> c.glassFrost, (c, v) -> c.glassFrost = v));
        m.group("Winter",
            bool("winter", "Winter everywhere", "Snow comes down over natural ground everywhere, and leaves again when switched off.", c -> c.winter, (c, v) -> c.winter = v));
        m.group("Sound",
            bool("hush", "Snowy hush", "While snow falls on snowy ground, far-off sounds turn soft and muffled. Sounds inside your house stay clear.", c -> c.hush, (c, v) -> c.hush = v));
        m.group("Cold",
            bool("footprints", "Footprints", "Feet leave prints in snow, sand and soft ground.", c -> c.footprints, (c, v) -> c.footprints = v),
            bool("breath", "Cold breath", "Breath fogs where it is cold. Off when Particles is set to Minimal.", c -> c.breath, (c, v) -> c.breath = v),
            bool("ownBreath", "Your own breath", "See your own breath in first person.", c -> c.ownBreath, (c, v) -> c.ownBreath = v));
        //? if >=26.3
        io.github.profetgit.letitsnow.ui.Scenes.add(m);
        m.preset("Default");
        return m;
    }
}
