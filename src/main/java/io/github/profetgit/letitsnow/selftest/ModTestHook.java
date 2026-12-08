package io.github.profetgit.letitsnow.selftest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev-only hook of the shared ModTest harness (template: ModTest/java/ModTestHook.java, copied into each mod's test
 * package by `ModTest/sync_hook.py`; don't edit the copies). Inert unless ModTest's system properties are set.
 */
public final class ModTestHook {
    private static boolean audited;
    private static final String WARM = System.getProperty("modtest.warm");
    private static long lastActive = System.currentTimeMillis();
    private static String requestId = "";

    private ModTestHook() {
    }

    /**
     * -Dmodtest.audit=1: force-load every mixin target that hasn't loaded yet, so a mixin that can't apply shows up now
     * (ModTest turns the log into the mixin_audit check) instead of at the class's first use, or never on a path no
     * scene reaches. Call once the game has loaded (title screen or world), on the render thread.
     */
    public static void audit() {
        if (audited || !"1".equals(System.getProperty("modtest.audit"))) return;
        audited = true;
        System.out.println("[ModTest] mixin audit start");
        try {
            Class<?> env = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment");
            Object current = env.getMethod("getCurrentEnvironment").invoke(null);
            env.getMethod("audit").invoke(current);
            System.out.println("[ModTest] mixin audit done");
        } catch (ReflectiveOperationException | LinkageError e) {
            System.out.println("[ModTest] mixin audit unavailable: " + e);
        }
    }

    /**
     * Extra setup commands for the test world: -Dmodtest.tickrate=N runs the game at N ticks per second, =sprint as fast
     * as the server can (`/tick sprint`; for server-logic checks, not frame timing). Both need 1.20.3+ (`/tick`).
     */
    public static List<String> commands() {
        List<String> out = new ArrayList<>();
        String rate = System.getProperty("modtest.tickrate", "");
        if (rate.equals("sprint")) out.add("tick sprint 1000000");
        else if (!rate.isEmpty()) out.add("tick rate " + rate);
        return out;
    }

    /**
     * Warm test client (tools/ModTest/warm.py): -Dmodtest.warm=&lt;control dir&gt; keeps the game open between test runs.
     * The runner writes &lt;dir&gt;/request (atomic rename; key=value lines: id, out, prop.&lt;name&gt;=&lt;value&gt;, keep_world), the
     * driver runs it and calls {@link #done()}.
     */
    public static boolean warm() {
        return WARM != null;
    }

    /** The pending request as key=value pairs (the file is removed), or null. Cheap enough to call every tick. */
    public static Map<String, String> nextRequest() {
        if (WARM == null) return null;
        Path file = Path.of(WARM, "request");
        if (!Files.isRegularFile(file)) return null;
        Map<String, String> out = new LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(file)) {
                int i = line.indexOf('=');
                if (i > 0) out.put(line.substring(0, i), line.substring(i + 1));
            }
            Files.delete(file);
        } catch (IOException e) {
            return null;
        }
        lastActive = System.currentTimeMillis();
        requestId = out.getOrDefault("id", "");
        return out;
    }

    /** Sets every prop.&lt;name&gt; of a request as a system property, so the scenario reads this run's scene and vars. */
    public static void applyProps(Map<String, String> request) {
        request.forEach((k, v) -> {
            if (k.startsWith("prop.")) System.setProperty(k.substring(5), v);
        });
    }

    /** Tells the runner the request is finished (its results.json is written): &lt;dir&gt;/done holds the request id. */
    public static void done() {
        if (WARM == null) return;
        lastActive = System.currentTimeMillis();
        try {
            Path tmp = Path.of(WARM, "done.tmp");
            Files.writeString(tmp, requestId);
            Files.move(tmp, Path.of(WARM, "done"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            System.out.println("[ModTest] warm done not written: " + e);
        }
    }

    /** True once no request came for 30 minutes (-Dmodtest.warm.idle=N minutes): the caller should quit the game. */
    public static boolean idleExpired() {
        long minutes = Long.getLong("modtest.warm.idle", 30);
        return WARM != null && System.currentTimeMillis() - lastActive > minutes * 60_000L;
    }
}
