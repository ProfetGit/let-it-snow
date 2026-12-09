package io.github.profetgit.letitsnow.breath;

import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.fx.Texels;
import io.github.profetgit.letitsnow.snow.WindowGlass;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Breath that reaches glass settles on it as a patch of mist, drawn in the glass's own texel grid. It grows quickly, stays a
 * while, then clears from the thin rim inwards, the thickest middle last, like a breath on a cold pane. Breathing again on the
 * same spot makes it larger and thicker.
 */
public final class Fog {
    private static final int GRID = 16;
    private static final double MAX = 0.5;
    private static final int CELLS = (int) (MAX * 2 * GRID) + 2;
    private static final int CAP = 48;

    private static final class Patch {
        final boolean alongX;
        final double plane, cu, cv;
        final int sign, seed;
        final boolean[] glass = new boolean[CELLS * CELLS];
        final int u0, v0;
        double r0, r1, strength;
        double grown, touched;

        Patch(boolean alongX, double plane, int sign, double cu, double cv, int seed) {
            this.alongX = alongX;
            this.plane = plane;
            this.sign = sign;
            this.cu = cu;
            this.cv = cv;
            this.seed = seed;
            u0 = (int) Math.floor(cu * GRID) - CELLS / 2;
            v0 = (int) Math.floor(cv * GRID) - CELLS / 2;
        }
    }

    private static final List<Patch> PATCHES = new ArrayList<>();
    private static RenderType glow;
    private static int seeds;
    /** Patches made since the game started, for the test scenes. */
    public static int made;

    private Fog() {}

    public static int count() {
        return PATCHES.size();
    }

    public static void clear() {
        PATCHES.clear();
    }

    private static boolean on() {
        Config c = Config.get();
        return c.enabled && c.breath && c.breathFog;
    }

    /**
     * A puff of breath that was moving along {@code alongX} (towards +, when {@code forward}) found a block in its way at
     * {@code (px, py, pz)}; if that is glass, mist settles on the face it hit.
     */
    static boolean touch(ClientLevel level, boolean alongX, boolean forward, double px, double py, double pz, double size, float alpha) {
        if (!on()) return false;
        BlockPos pos = BlockPos.containing(px, py, pz);
        BlockState state = level.getBlockState(pos);
        if (!WindowGlass.glass(state)) return false;
        VoxelShape shape = state.getCollisionShape(level, pos);
        double lx = px - pos.getX(), ly = py - pos.getY(), lz = pz - pos.getZ();
        AABB hit = null;
        for (AABB box : shape.toAabbs()) if (box.contains(lx, ly, lz)) hit = box;
        if (hit == null) return false;
        double plane = alongX ? (forward ? hit.minX : hit.maxX) + pos.getX() : (forward ? hit.minZ : hit.maxZ) + pos.getZ();
        double cu = alongX ? pz : px;
        double add = Math.clamp(size * 11 * Tune.get(Tune.FOG_SIZE), 0.06, 0.3);
        int sign = forward ? -1 : 1;
        double now = Clock.ticks();
        Patch p = null;
        for (Patch o : PATCHES)
            if (o.alongX == alongX && o.sign == sign && Math.abs(o.plane - plane) < 0.02 && Math.abs(o.cv - py) < 0.07 + 0.6 * o.r1
                && Math.abs(o.cu - cu) < 0.07 + 0.6 * o.r1) {
                p = o;
                break;
            }
        if (p == null) {
            if (PATCHES.size() >= CAP) PATCHES.remove(0);
            p = new Patch(alongX, plane, sign, cu, py, seeds++ * 7919 + 13);
            fillGlass(level, p, alongX, forward);
            p.r1 = 0.4 * add;
            p.r0 = 0;
            p.strength = 0;
            PATCHES.add(p);
            made++;
        }
        p.r0 = radius(p, now);
        p.strength = Math.min(2.5, p.strength + Math.clamp(alpha, 0.3f, 1f));
        p.r1 = Math.min(MAX, add * Math.sqrt(Math.max(1, p.strength)));
        p.grown = p.touched = now;
        return true;
    }

    /** Which cells of the patch's frame have glass behind them, so mist never spills over the wall beside a window. */
    private static void fillGlass(ClientLevel level, Patch p, boolean alongX, boolean forward) {
        double depth = forward ? 0.01 : -0.01;
        for (int i = 0; i < CELLS; i++)
            for (int j = 0; j < CELLS; j++) {
                double u = (p.u0 + i + 0.5) / GRID, v = (p.v0 + j + 0.5) / GRID;
                double x = alongX ? p.plane + depth : u, z = alongX ? u : p.plane + depth;
                BlockPos pos = BlockPos.containing(x, v, z);
                BlockState s = level.getBlockState(pos);
                boolean inside = false;
                if (WindowGlass.glass(s)) {
                    double lx = x - pos.getX(), ly = v - pos.getY(), lz = z - pos.getZ();
                    for (AABB box : s.getCollisionShape(level, pos).toAabbs()) if (box.contains(lx, ly, lz)) inside = true;
                }
                p.glass[i * CELLS + j] = inside;
            }
    }

    private static double radius(Patch p, double now) {
        double k = Math.clamp((now - p.grown) / 10, 0, 1);
        return Mth.lerp(1 - (1 - k) * (1 - k), p.r0, p.r1);
    }

    public static void tick() {
        if (PATCHES.isEmpty()) return;
        double now = Clock.ticks();
        double gone = Tune.get(Tune.FOG_HOLD) + Tune.get(Tune.FOG_FADE) + 14;
        PATCHES.removeIf(p -> now - p.touched > gone);
    }

    private static double noise(int seed, int i, int j) {
        int h = seed * 374761393 + i * 668265263 + j * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535.0;
    }

    public static void submit(RenderPass pass) {
        if (PATCHES.isEmpty() || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (glow == null) glow = RenderTypes.entityTranslucentEmissive(Texels.white());
        double now = Clock.now(), hold = Tune.get(Tune.FOG_HOLD), fade = Tune.get(Tune.FOG_FADE), base = Tune.get(Tune.FOG_ALPHA);
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        List<Patch> live = List.copyOf(PATCHES);
        Texels.afterWater(pass, glow, (pose, buffer) -> {
            for (Patch p : live) {
                double age = now - p.touched, r = radius(p, now);
                if (r <= 0.01) continue;
                BlockPos front = BlockPos.containing(p.alongX ? p.plane + p.sign * 0.3 : p.cu, p.cv, p.alongX ? p.cu : p.plane + p.sign * 0.3);
                int sky = level.getBrightness(LightLayer.SKY, front) - level.getSkyDarken();
                float shade = 0.2f + 0.7f * Math.max(0, Math.max(sky, level.getBrightness(LightLayer.BLOCK, front))) / 15f;
                double body = Math.min(0.55, base * (0.7 + 0.3 * p.strength));
                double off = p.plane + p.sign * 0.004;
                for (int i = 0; i < CELLS; i++)
                    for (int j = 0; j < CELLS; j++) {
                        if (!p.glass[i * CELLS + j]) continue;
                        double u = (p.u0 + i + 0.5) / GRID, v = (p.v0 + j + 0.5) / GRID;
                        double d = Math.hypot(u - p.cu, v - p.cv), n = noise(p.seed, i, j);
                        if (d > r * (0.88 + 0.24 * n)) continue;
                        // the rim goes first, the middle last
                        double ends = hold + fade * Math.pow(Math.max(0, 1 - d / p.r1), 0.8) + (n - 0.5) * 0.3 * fade;
                        if (age > ends + 12) continue;
                        double a = body * (d > r * 0.75 ? 0.65 : 1) * (age > ends ? 0.5 : 1);
                        int argb = ARGB.colorFromFloat((float) a, 0.93f * shade, 0.96f * shade, shade);
                        float u0 = (float) ((p.u0 + i) / (double) GRID - (p.alongX ? cz : cx)), u1 = u0 + 1f / GRID;
                        float v0 = (float) ((p.v0 + j) / (double) GRID - cy), v1 = v0 + 1f / GRID;
                        float w = (float) (off - (p.alongX ? cx : cz));
                        for (int k = 0; k < 4; k++) {
                            float uu = k == 0 || k == 3 ? u0 : u1, vv = k < 2 ? v0 : v1;
                            if (p.alongX) buffer.addVertex(pose, w, vv, uu);
                            else buffer.addVertex(pose, uu, vv, w);
                            buffer.setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880)
                                .setNormal(pose, 0, 1, 0);
                        }
                    }
            }
        });
    }
}
