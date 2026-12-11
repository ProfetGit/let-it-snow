package io.github.profetgit.letitsnow.selftest;

import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.ProfetSettingsScreen;
import io.github.profetgit.letitsnow.Config;
import net.minecraft.client.Minecraft;

/** Scene {@code ui}: every settings preview frozen at its beats, on and off. Run it at 1920x1080. */
final class UiScenes {
    private UiScenes() {}

    static void ui(Script s) {
        // one preview at 60 fps, for a clip: --var pvdense=<setting>
        String one = System.getProperty("let_it_snow.selftest.pvdense", "false");
        if (!one.equals("false") && !one.equals("true")) {
            // "<setting>-off": the same with that switch off
            String key = one.replace("-off", "");
            if (!key.equals(one)) s.run(mc -> {
                try {
                    Config.class.getField(key).setBoolean(Config.get(), false);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            dense(s, key, key, key.equals("icicles") ? 4500 : 4000);
            s.run(mc -> {
                Preview.debugTime = -1;
                mc.gui.setScreen(null);
            });
            return;
        }
        preview(s, "icicles", "icicles", "", 200, 700, 2000, 2500, 2560, 2650, 3200, 3380, 3500, 3750, 4350);
        s.run(mc -> Config.get().icicles = false);
        preview(s, "icicles", "icicles", "-off", 2000, 3380, 3750);
        for (String kind : new String[] {"enabled", "snowFill", "snowBacks", "snowballSplats", "glassFrost", "snowfall", "hush", "footprints", "breath", "ownBreath"})
            preview(s, kind, kind, "", 800, 2000, 3200);
        s.run(mc -> Config.get().enabled = false);
        preview(s, "enabled", "enabled", "-off", 2000);
        preview(s, "snowfall", "snowfall", "-off", 2000);
        preview(s, "snowballSplats", "snowballSplats", "-off", 3200);
        s.run(mc -> Config.get().enabled = true);
        s.run(mc -> {
            Config.get().icicles = true;
            Preview.debugTime = -1;
            mc.gui.setScreen(null);
        });
        if (Boolean.getBoolean("let_it_snow.selftest.pvdense")) dense(s, "icicles", "icicles", 4500);
    }

    private static ProfetSettingsScreen hub(Minecraft mc) {
        return (ProfetSettingsScreen) mc.gui.screen();
    }

    private static void preview(Script s, String key, String kind, String suffix, int... times) {
        s.run(mc -> {
                mc.gui.setScreen(ProfetSettings.screen(null, "let_it_snow"));
                Preview.debugTime = times[0];
            })
            .waitTicks(20)
            .run(mc -> hub(mc).debugRevealRow(key))
            .waitTicks(4)
            .run(mc -> {
                int[] p = hub(mc).debugPoint(key, -1f);
                hub(mc).debugHover(p[0], p[1]);
            })
            .waitTicks(12)
            .check("ui: " + key + " shows the " + kind + " preview" + suffix, mc -> kind.equals(hub(mc).debugPreviewKind()) ? null : "preview " + hub(mc).debugPreviewKind());
        for (int t : times) {
            s.run(mc -> Preview.debugTime = t).waitTicks(3);
            shot(s, "ui-pv-" + kind + suffix + "-" + t);
        }
    }

    private static void dense(Script s, String key, String kind, int period) {
        preview(s, key, kind, "-dense", 0);
        for (int i = 0; i < period * 60 / 1000; i++) {
            int t = i * 1000 / 60;
            s.run(mc -> {
                    Preview.debugTime = t;
                    SelfTest.startCapture(String.format("ui-dense-%s-%04d", kind, t), 1);
                })
                .until("ui: dense frame written", 40, mc -> !SelfTest.capturing());
        }
    }

    private static void shot(Script s, String name) {
        s.capture(name, 1).until("ui: frame written", 100, mc -> !SelfTest.capturing());
    }
}
