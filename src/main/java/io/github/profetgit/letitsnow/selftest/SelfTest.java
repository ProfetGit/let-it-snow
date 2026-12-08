package io.github.profetgit.letitsnow.selftest;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.letitsnow.client.LetItSnowClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * In-game test runner, inert unless -Dlet_it_snow.selftest=&lt;out dir&gt; is set (ModTest sets it). Mode "boot" only
 * checks that the title screen is reached; "full" creates a world and runs {@link Scenarios}. Results go to
 * results.json, captured frames to frames/&lt;name&gt;/, then the game quits. With -Dmodtest.warm (tools/ModTest/warm.py)
 * it stays open instead and runs the next request (scene, vars, out dir) when one arrives.
 */
public final class SelfTest {
    private static String out = System.getProperty("let_it_snow.selftest");
    private static String mode = System.getProperty("let_it_snow.selftest.mode", "full");
    private static final List<String> RESULTS = new ArrayList<>();
    private static final boolean WARM = ModTestHook.warm();
    private static ExecutorService writer = Executors.newFixedThreadPool(2);

    private static boolean finished = WARM;
    private static boolean leaving, keepWorld;
    private static int guiScale = -1;
    private static int titleTicks, ticks;
    private static List<Script.Step> steps;
    private static int index;
    private static String captureName;
    private static int captureLeft, captureFrame;
    private static final AtomicInteger PENDING = new AtomicInteger();

    private SelfTest() {}

    public static boolean active() {
        return out != null || WARM;
    }

    public static void onClientTick(Minecraft mc) {
        if (finished) {
            if (WARM) pollRequest(mc);
            return;
        }
        if (++ticks % 400 == 0) {
            LetItSnowClient.LOG.info("[selftest] step {}/{} screen={}", index, steps == null ? 0 : steps.size(),
                mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName());
        }
        if (steps == null) {
            if (WARM && keepWorld && mc.level != null) {
                record("boot", true, "warm client, world kept");
            } else {
                if (WARM && !leftWorld(mc)) return;
                boolean inWorld = !WARM && mc.level != null && mc.player != null;
                if (inWorld ? ++titleTicks < 100 : (!mc.isGameLoadFinished() || !(mc.gui.screen() instanceof TitleScreen) || ++titleTicks < 20)) return;
                ModTestHook.audit();
                record("boot", true, inWorld ? "quick-play world loaded" : "title screen reached");
            }
            if (mode.equals("boot")) {
                finish(mc);
                return;
            }
            steps = Scenarios.build().steps;
        }
        try {
            while (index < steps.size() && steps.get(index).tick(mc)) index++;
        } catch (Throwable t) {
            LetItSnowClient.LOG.error("[selftest] step {} failed", index, t);
            record("step " + index, false, t.toString());
            index = steps.size();
        }
        if (index >= steps.size()) finish(mc);
    }

    /** Keep one rendered frame in this many: a long capture of every frame runs out of memory. */
    static int captureStride = 1;
    private static int strided;

    /** Frame gaps in ms while a scene measures; null otherwise. */
    static java.util.List<Float> meter;
    private static long meterLast;

    public static void onFrame(Minecraft mc) {
        if (finished) return;
        if (meter != null) {
            long now = System.nanoTime();
            if (meterLast != 0) meter.add((now - meterLast) / 1e6f);
            meterLast = now;
        } else meterLast = 0;
        if (captureLeft <= 0 || captureStride > 1 && strided++ % captureStride != 0) return;
        Path file = Path.of(out, "frames", captureName, String.format("f%04d.png", captureFrame++));
        captureLeft--;
        PENDING.incrementAndGet();
        TestCompat.screenshot(mc.gameRenderer.mainRenderTarget(), (NativeImage img) -> writer.execute(() -> {
            try (img) {
                Files.createDirectories(file.getParent());
                img.writeToFile(file);
            } catch (IOException e) {
                LetItSnowClient.LOG.warn("[selftest] frame write failed: {}", e.toString());
            } finally {
                PENDING.decrementAndGet();
            }
        }));
    }

    static int captureFrame() {
        return captureFrame;
    }

    static boolean framesWritten() {
        return PENDING.get() == 0;
    }


    static boolean capturing() {
        return captureLeft > 0;
    }

    static void startCapture(String name, int frames) {
        aim();
        captureName = name;
        captureLeft = frames;
        captureFrame = 0;
    }

    /**
     * Camera override for any scene: {@code --var cam=dx:dy:dz:yaw:pitch} (blocks from the scene origin 0, Y, 0). The
     * player turns spectator (no hand, flies through blocks) and is put there when a capture starts.
     */
    private static void aim() {
        String cam = System.getProperty("let_it_snow.selftest.cam", "");
        net.minecraft.client.server.IntegratedServer srv = Minecraft.getInstance().getSingleplayerServer();
        if (cam.isEmpty() || srv == null) return;
        String[] v = cam.split("[:,]");
        double x = Double.parseDouble(v[0]), y = Scenarios.Y + Double.parseDouble(v[1]), z = Double.parseDouble(v[2]);
        String rot = v.length >= 5 ? " " + v[3] + " " + v[4] : "";
        srv.execute(() -> {
            Scenarios.cmd(srv, "gamemode spectator @a");
            Scenarios.cmd(srv, "tp @a " + x + " " + y + " " + z + rot);
        });
    }

    public static void record(String name, boolean pass, String detail) {
        RESULTS.add(String.format("{\"name\":\"%s\",\"pass\":%s,\"detail\":\"%s\"}",
            name, pass, detail.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")));
        LetItSnowClient.LOG.info("[selftest] {} {} {}", pass ? "PASS" : "FAIL", name, detail);
    }

    private static void finish(Minecraft mc) {
        finished = true;
        writer.shutdown();
        try {
            writer.awaitTermination(30, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        String json = String.format("{\"loader\":\"%s\",\"mc\":\"%s\",\"results\":[%s]}%n",
            "fabric", TestCompat.versionName(), String.join(",", RESULTS));
        try {
            Files.createDirectories(Path.of(out));
            Files.writeString(Path.of(out, "results.json"), json);
        } catch (IOException e) {
            LetItSnowClient.LOG.error("[selftest] could not write results", e);
        }
        if (WARM) ModTestHook.done();
        else mc.stop();
    }

    /** Warm client: starts the next request, or quits the game after 30 idle minutes. */
    private static void pollRequest(Minecraft mc) {
        Map<String, String> request = ModTestHook.nextRequest();
        if (request == null) {
            if (ModTestHook.idleExpired()) {
                LetItSnowClient.LOG.info("[selftest] warm client idle for too long, quitting");
                mc.stop();
            }
            return;
        }
        ModTestHook.applyProps(request);
        out = request.get("out");
        mode = System.getProperty("let_it_snow.selftest.mode", "full");
        keepWorld = "1".equals(request.get("keep_world"));
        if (guiScale < 0) guiScale = mc.options.guiScale().get();
        else if (mc.options.guiScale().get() != guiScale) {
            mc.options.guiScale().set(guiScale);
            mc.resizeGui();
        }
        RESULTS.clear();
        writer = Executors.newFixedThreadPool(2);
        steps = null;
        index = 0;
        titleTicks = 0;
        captureName = null;
        captureLeft = captureFrame = 0;
        leaving = false;
        finished = false;
        LetItSnowClient.LOG.info("[selftest] warm request {} out={}", request.get("id"), out);
    }

    /** Warm client: false while the world of the last run is still closing (the next run starts from the title screen). */
    private static boolean leftWorld(Minecraft mc) {
        if (mc.level != null || mc.getSingleplayerServer() != null) {
            if (!leaving) {
                leaving = true;
                TestCompat.leaveWorld(mc);
            }
            return false;
        }
        if (!(mc.gui.screen() instanceof TitleScreen)) mc.gui.setScreen(new TitleScreen());
        return true;
    }
}
