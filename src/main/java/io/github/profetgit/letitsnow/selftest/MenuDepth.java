package io.github.profetgit.letitsnow.selftest;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.ProfetSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Scene {@code menudepth} (GitHub #5): the settings in a pack with many HUD overlays. NeoForge 1.21.1 pushes screens
 * deeper the more overlays there are, and the menu blur hides them if another mod left the depth test on.
 */
final class MenuDepth {
    private MenuDepth() {}

    private static boolean depthOn;
    private static boolean listening;
    private static String seen;

    static void build(Script s) {
        step(s, "few overlays", 0, true, false);
        step(s, "50 more overlays", 50, true, false);
        step(s, "100 more overlays, depth off", 50, false, false);
        step(s, "100 more overlays", 0, true, false);
        step(s, "100 more overlays, game options", 0, true, true);
        s.run(mc -> {
            depthOn = false;
            mc.gui.setScreen(null);
        });
    }

    private static void step(Script s, String name, int more, boolean depth, boolean vanilla) {
        s.run(mc -> {
            overlays(mc, more);
            depthOn = depth;
            Screen screen = vanilla ? options(mc) : ProfetSettings.screen(null, "let_it_snow");
            mc.gui.setScreen(screen);
        }).waitTicks(20);
        if (!vanilla) s.run(mc -> {
            seen = null;
            int[] p = ((ProfetSettingsScreen) mc.gui.screen()).debugDone();
            int gs = (int) mc.getWindow().getGuiScale();
            TestCompat.screenshot(mc.gameRenderer.mainRenderTarget(), img -> seen = orange(img, p[0] * gs, p[1] * gs));
        }).until("menudepth picture", 100, mc -> seen != null)
            .check("settings show: " + name, mc -> seen.isEmpty() ? null : seen);
        String file = "menudepth-" + name.replaceAll("[^a-z0-9]+", "-");
        s.capture(file, 1).until("menudepth frame written", 200, mc -> !SelfTest.capturing());
    }

    private static Screen options(Minecraft mc) {
        //? if >=1.21 {
        return new net.minecraft.client.gui.screens.options.OptionsScreen(null, mc.options);
        //?} else {
        /*return new net.minecraft.client.gui.screens.OptionsScreen(null, mc.options);
        *///?}
    }

    // the Done button is the only big orange thing on screen
    private static String orange(NativeImage img, int cx, int cy) {
        int n = 0;
        for (int y = cy - 12; y < cy + 12; y++) {
            for (int x = cx - 30; x < cx + 30; x++) {
                if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
                //? if >=1.21.2 {
                int c = img.getPixel(x, y), r = c >> 16 & 255, b = c & 255;
                //?} else {
                /*int c = img.getPixelRGBA(x, y), r = c & 255, b = c >> 16 & 255;
                *///?}
                if (r > 170 && b < 90) n++;
            }
        }
        img.close();
        return n > 300 ? "" : "no Done button on screen (" + n + " orange pixels)";
    }

    private static void overlays(Minecraft mc, int more) {
        //? if neoforge && <1.21.2 {
        /*try {
            var f = net.minecraft.client.gui.Gui.class.getDeclaredField("layerManager");
            f.setAccessible(true);
            var layers = (net.neoforged.neoforge.client.gui.GuiLayerManager) f.get(mc.gui);
            for (int i = 0; i < more; i++) {
                layers.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("let_it_snow", "test" + layers.getLayerCount()), (g, t) -> {});
            }
            System.out.println("[menudepth] overlays " + layers.getLayerCount());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        if (!listening) {
            listening = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Pre e) -> {
                if (depthOn) com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            });
        }
        *///?}
    }
}
