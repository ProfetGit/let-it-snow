package io.github.profetgit.letitsnow.sky;

import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * On some clear nights in cold places, green and violet light curtains hang overhead, folding and
 * shimmering slowly. Pinned to the sky like the shooting stars; it fades in and out over a minute.
 */
public final class Aurora {
    private static final float DISTANCE = 60;
    private static final int COLUMNS = 180;
    private static RenderType type;
    private static float strength;
    private static long night = Long.MIN_VALUE;
    private static float seed;

    private Aurora() {}

    public static void clear() {
        strength = 0;
        night = Long.MIN_VALUE;
    }

    public static float strength() {
        return strength;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        float want = 0;
        if (Config.get().enabled && Config.get().aurora && level.dimension() == Level.OVERWORLD) {
            long time = level.getOverworldClockTime();
            long day = time % 24000;
            long n = (time + 12000) / 24000;
            if (n != night) {
                night = n;
                seed = RandomSource.create(n * 0x2545F4914F6CDD1DL).nextFloat() * 100;
            }
            boolean tonight = RandomSource.create(n * 0x2545F4914F6CDD1DL + 7).nextInt(Math.max(1, Config.get().auroraNights)) == 0;
            BlockPos at = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
            boolean cold = level.getBiome(at).value().getBaseTemperature() <= Tune.get(Tune.AURORA_TEMP);
            float dark = day > 13800 && day < 22200 ? 1 : 0;
            want = tonight && cold ? dark * (1 - level.getRainLevel(1)) : 0;
        }
        // about a minute to fade fully in or out
        if (force >= 0) {
            strength = force;
            return;
        }
        strength += Math.signum(want - strength) * Math.min(Math.abs(want - strength), 1 / 1200f);
    }

    /** Tests: a fixed strength instead of the night's (below 0 = off). */
    public static float force = -1;

    static RenderType glow() {
        if (type == null) type = glowType();
        return type;
    }

    public static void submit(RenderPass pass) {
        if (strength <= 0.001f || pass.camera == null) return;
        // additive, like lightning: the curtain glows on the night sky instead of tinting it
        if (type == null) type = glowType();
        float t = (float) Clock.now();
        pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> {
            glow(buffer, pose);
            // inside the view distance fog, which fades this type
            float d = Math.max(62, Minecraft.getInstance().options.getEffectiveRenderDistance() * 14);
            curtain(buffer, pose, t, seed + 71, d, -2.4f, 1.7f);
            curtain(buffer, pose, t, seed + 37, d, -0.9f, 2.1f);
            curtain(buffer, pose, t, seed, d, 0.25f, 2.4f);
            curtain(buffer, pose, t, seed + 113, d, 1.7f, 1.5f);
        });
    }

    private static final int ROWS = 12;

    /**
     * Vanilla's lightning look (additive) without writing depth: the curtain folds over itself, and a written fold hid
     * the light behind it as dark patches.
     */
    private static RenderType glowType() {
        var base = com.mojang.blaze3d.pipeline.RenderPipeline.builder()
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.FOG)
            .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath(io.github.profetgit.letitsnow.LetItSnow.ID, "pipeline/aurora"))
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
            .withDepthStencilState(new com.mojang.renderpearl.api.pipeline.DepthStencilState(com.mojang.renderpearl.api.pipeline.CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false);
        var snippet = base.buildSnippet();
        var pipeline = base.withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(com.mojang.renderpearl.api.pipeline.BlendFunction.LIGHTNING)).build();
        try {
            var create = RenderType.class.getDeclaredMethod("create", String.class, net.minecraft.client.renderer.rendertype.RenderSetup.class);
            create.setAccessible(true);
            return (RenderType) create.invoke(null, "let_it_snow_aurora", net.minecraft.client.renderer.rendertype.RenderSetup.builder(io.github.profetgit.letitsnow.fx.Oit.of("aurora", snippet, pipeline, true)).createRenderSetup());
        } catch (ReflectiveOperationException e) {
            return RenderTypes.lightning();
        }
    }

    /** A faint green wash over the northern horizon, under the curtains. */
    private static void glow(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose) {
        int n = 48;
        float d = DISTANCE * 1.5f, lo = d * (float) Math.tan(Math.toRadians(2)), hi = d * (float) Math.tan(Math.toRadians(26));
        for (int i = 0; i < n; i++) {
            float u0 = i / (float) n, u1 = (i + 1) / (float) n;
            double a0 = Math.toRadians(-90 + (u0 - 0.5) * 170), a1 = Math.toRadians(-90 + (u1 - 0.5) * 170);
            float e0 = (float) Math.pow(Math.sin(Math.PI * u0), 2), e1 = (float) Math.pow(Math.sin(Math.PI * u1), 2);
            int c0 = alpha(e0 * strength * 0.16f) << 24 | 0x2AD88A, c1 = alpha(e1 * strength * 0.16f) << 24 | 0x2AD88A;
            quad(buffer, pose, (float) Math.cos(a0) * d, (float) Math.sin(a0) * d, (float) Math.cos(a1) * d, (float) Math.sin(a1) * d,
                lo, hi, lo, hi, c0, c0 & 0xFFFFFF, c1, c1 & 0xFFFFFF);
        }
    }

    /**
     * One curtain hanging in a flat layer overhead (the layer's height is 1): a folded line running east to west,
     * {@code north} giving where it passes (below 0 = north of the player), its rays rising straight up, so from under
     * it they all lean in toward the top of the sky.
     */
    private static void curtain(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float t, float seed, float dist, float north, float gain) {
        float[] px = new float[COLUMNS + 1], pz = new float[COLUMNS + 1], base = new float[COLUMNS + 1], height = new float[COLUMNS + 1], lum = new float[COLUMNS + 1];
        for (int i = 0; i <= COLUMNS; i++) {
            float u = i / (float) COLUMNS;
            px[i] = (u - 0.5f) * 8 + 0.25f * (float) Math.sin(u * 13 + seed - t * 0.002);
            // great slow folds with smaller ones running along them
            pz[i] = north + 0.5f * (float) Math.sin(u * 7 + seed + t * 0.0035) + 0.22f * (float) Math.sin(u * 17 + seed * 2 - t * 0.006)
                + 0.06f * (float) Math.sin(u * 47 + t * 0.011);
            base[i] = 1 + 0.07f * (float) Math.sin(u * 5.3 + seed + t * 0.0018);
            // fine rays drifting sideways, each with its own height
            float ray = 0.5f + 0.5f * (float) (0.5 * Math.sin(u * 131 + seed + t * 0.02) + 0.3 * Math.sin(u * 283 - t * 0.033) + 0.2 * Math.sin(u * 61 + t * 0.011));
            ray = ray * ray;
            height[i] = (1.25f + 0.25f * (float) Math.sin(u * 9 + seed * 1.3 + t * 0.0025)) * (0.6f + 0.8f * ray);
            float edge = (float) Math.pow(Math.sin(Math.PI * u), 0.8);
            float wave = (0.65f + 0.35f * (float) Math.sin(u * 11 - t * 0.025 + seed)) * (0.85f + 0.15f * (float) Math.sin(t * 0.01 + seed));
            // bright knots drifting along the curtain
            float knot = 0;
            for (int k = 0; k < 3; k++) {
                float c = (float) ((t * 0.0007 + k / 3.0 + seed * 0.01) % 1.0);
                knot += (float) Math.exp(-(u - c) * (u - c) / 0.0025);
            }
            float up = base[i] / (float) Math.sqrt(px[i] * px[i] + base[i] * base[i] + pz[i] * pz[i]);
            float haze = Math.max(0, Math.min(1, (up - 0.13f) / 0.3f));
            lum[i] = edge * wave * haze * (0.3f + 0.7f * ray) * (1 + 1.1f * knot) * strength * gain;
        }
        for (int i = 0; i < COLUMNS; i++) {
            // a pink fringe just under the foot
            int p0 = alpha(lum[i] * 0.4f) << 24 | 0xFF5C9E, p1 = alpha(lum[i + 1] * 0.4f) << 24 | 0xFF5C9E;
            sheet(buffer, pose, dist, px[i], pz[i], px[i + 1], pz[i + 1], base[i] - 0.06f, base[i], base[i + 1] - 0.06f, base[i + 1],
                p0 & 0xFFFFFF, p0, p1 & 0xFFFFFF, p1);
            // the soft light spread round its foot, which is what fills the sky from underneath
            int g0 = alpha(lum[i] * 0.2f) << 24 | 0x2CE890, g1 = alpha(lum[i + 1] * 0.2f) << 24 | 0x2CE890;
            for (int side = -1; side <= 1; side += 2) {
                float w = side < 0 ? 0.45f : 0.55f;
                onSky(buffer, pose, dist, px[i], base[i], pz[i], g0);
                onSky(buffer, pose, dist, px[i + 1], base[i + 1], pz[i + 1], g1);
                onSky(buffer, pose, dist, px[i + 1], base[i + 1] + 0.1f, pz[i + 1] + side * w, 0x8A3CFF);
                onSky(buffer, pose, dist, px[i], base[i] + 0.1f, pz[i] + side * w, 0x8A3CFF);
            }
            for (int r = 0; r < ROWS; r++) {
                float h0 = r / (float) ROWS, h1 = (r + 1) / (float) ROWS;
                int c00 = colour(h0, lum[i]), c01 = colour(h1, lum[i]), c10 = colour(h0, lum[i + 1]), c11 = colour(h1, lum[i + 1]);
                if ((c00 | c01 | c10 | c11) >>> 24 == 0) continue;
                sheet(buffer, pose, dist, px[i], pz[i], px[i + 1], pz[i + 1], base[i] + height[i] * h0, base[i] + height[i] * h1,
                    base[i + 1] + height[i + 1] * h0, base[i + 1] + height[i + 1] * h1, c00, c01, c10, c11);
            }
        }
    }

    /** A strip of curtain between two columns, laid onto the sky sphere. */
    private static void sheet(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float dist,
                              float x0, float z0, float x1, float z1, float lo0, float hi0, float lo1, float hi1, int cLo0, int cHi0, int cLo1, int cHi1) {
        onSky(buffer, pose, dist, x0, lo0, z0, cLo0);
        onSky(buffer, pose, dist, x1, lo1, z1, cLo1);
        onSky(buffer, pose, dist, x1, hi1, z1, cHi1);
        onSky(buffer, pose, dist, x0, hi0, z0, cHi0);
    }

    private static void onSky(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float dist, float x, float y, float z, int argb) {
        float k = dist / (float) Math.sqrt(x * x + y * y + z * z);
        vertex(buffer, pose, x * k, y * k, z * k, argb);
    }

    /** A sharp bright foot fading upwards: mint, green, teal, then a faint violet crown. */
    private static int colour(float h, float lum) {
        float f = Math.min(1, h / 0.035f) * (0.42f + 0.58f * (float) Math.exp(-3 * h)) * (float) Math.pow(1 - h, 0.8);
        int rgb;
        if (h < 0.2f) rgb = mix(0xC8FFD8, 0x3CF08A, h / 0.2f);
        else if (h < 0.55f) rgb = mix(0x3CF08A, 0x22B8A0, (h - 0.2f) / 0.35f);
        else rgb = mix(0x22B8A0, 0x8A3CFF, (h - 0.55f) / 0.3f);
        return alpha(f * lum * 1.15f) << 24 | rgb;
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float x0, float z0, float x1, float z1,
                             float lo0, float hi0, float lo1, float hi1, int cLo0, int cHi0, int cLo1, int cHi1) {
        // one winding, the one facing the camera (at the origin): drawing both sides z-fights into dark specks
        float ax = x1 - x0, ay = hi1 - lo0, az = z1 - z0, bx = 0, by = hi0 - lo0, bz = 0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        if (-(nx * x0 + ny * lo0 + nz * z0) >= 0) {
            vertex(buffer, pose, x0, lo0, z0, cLo0);
            vertex(buffer, pose, x1, lo1, z1, cLo1);
            vertex(buffer, pose, x1, hi1, z1, cHi1);
            vertex(buffer, pose, x0, hi0, z0, cHi0);
        } else {
            vertex(buffer, pose, x0, lo0, z0, cLo0);
            vertex(buffer, pose, x0, hi0, z0, cHi0);
            vertex(buffer, pose, x1, hi1, z1, cHi1);
            vertex(buffer, pose, x1, lo1, z1, cLo1);
        }
    }

    private static int mix(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return r << 16 | g << 8 | bl;
    }

    private static int alpha(float a) {
        return Math.max(0, Math.min(255, (int) (a * 255)));
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float x, float y, float z, int argb) {
        buffer.addVertex(pose, x, y, z).setColor(argb);
    }
}
