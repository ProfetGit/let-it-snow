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

    /**
     * One night's look. {@code ramp}: colours from foot to crown. {@code curtains}: seed offset, where it passes (below 0 =
     * north), brightness. {@code fold}, {@code tall}, {@code rays}, {@code speed} scale the folds, height, streaking and
     * movement. {@code light}: what it adds to the sky's light on the land.
     */
    private record Style(String name, int[] ramp, int fringe, int wash, float[][] curtains, float fold, float tall, float rays, float speed, float[] light) {}

    private static final Style[] STYLES = {
        new Style("emerald curtains", new int[] {0xC8FFD8, 0x3CF08A, 0x22B8A0, 0x8A3CFF}, 0xFF5C9E, 0x2AD88A,
            new float[][] {{71, -2.4f, 1.7f}, {37, -0.9f, 2.1f}, {0, 0.25f, 2.4f}, {113, 1.7f, 1.5f}}, 1, 1, 1, 1, new float[] {-0.04f, 0.42f, 0.2f}),
        new Style("quiet arc", new int[] {0xE8FFE0, 0x7CF59A, 0x35C878, 0x1E8C70}, 0xB0FFC0, 0x50D880,
            new float[][] {{0, -2.1f, 3.0f}, {37, -2.7f, 1.6f}}, 0.3f, 0.5f, 0.2f, 0.5f, new float[] {0, 0.34f, 0.1f}),
        new Style("red storm", new int[] {0xD8FFC8, 0x50F070, 0xF0406A, 0x981830}, 0xFF70B0, 0xC03858,
            new float[][] {{71, -1.8f, 2.0f}, {0, -0.5f, 2.6f}, {37, 0.7f, 2.0f}, {113, 1.9f, 1.4f}}, 1.2f, 1.6f, 1.15f, 2, new float[] {0.4f, 0.12f, 0.1f}),
        new Style("violet ribbons", new int[] {0xE8DCFF, 0x9A6CFF, 0x4858E8, 0xC040C0}, 0x40D8FF, 0x6A50E0,
            new float[][] {{0, 0.5f, 2.8f}, {113, -1.5f, 2.4f}}, 1.9f, 0.75f, 0.6f, 1.2f, new float[] {0.18f, 0.06f, 0.46f}),
        new Style("ice fan", new int[] {0xF0FFFF, 0x48E8E8, 0x3888E0, 0x5048B0}, 0xA0E8FF, 0x38B8D8,
            new float[][] {{11, -2.3f, 1.5f}, {29, -1.75f, 1.6f}, {47, -1.25f, 1.8f}, {83, -0.75f, 1.5f}, {131, -0.25f, 1.2f}}, 0.55f, 1.25f, 0.85f, 0.8f, new float[] {0, 0.25f, 0.42f}),
    };
    private static Style style = STYLES[0];
    /** Tests: a fixed look (below 0 = the night's). */
    public static int forceStyle = -1;

    public static float[] light() {
        return style.light;
    }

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
            // every night another look than the one before, all of them in five nights
            style = STYLES[forceStyle >= 0 ? forceStyle % STYLES.length : (int) Math.floorMod(n * 2, (long) STYLES.length)];
            if (n != night) {
                night = n;
                seed = RandomSource.create(n * 0x2545F4914F6CDD1DL).nextFloat() * 100;
            }
            boolean tonight = RandomSource.create(n * 0x2545F4914F6CDD1DL + 7).nextInt(Math.max(1, Config.get().auroraNights)) == 0;
            BlockPos at = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
            boolean cold = level.getBiome(at).value().getBaseTemperature() <= Tune.get(Tune.AURORA_TEMP);
            float dark = day > 13800 && day < 22200 ? 1 : 0;
            // plain snowfall leaves some of it showing; a storm hides it
            want = tonight && cold ? dark * (1 - 0.55f * level.getRainLevel(1)) * (1 - level.getThunderLevel(1)) : 0;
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
        if (strength <= 0.001f || pass.camera == null || SkyPass.used()) return;
        // additive, like lightning: the curtain glows on the night sky instead of tinting it
        if (type == null) type = glowType();
        // inside the view distance fog, which fades this type
        float d = Math.max(62, Minecraft.getInstance().options.getEffectiveRenderDistance() * 14);
        pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> lights(pose, buffer, d));
    }

    private static void lights(com.mojang.blaze3d.vertex.PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, float d) {
        float t = (float) Clock.now();
        glow(buffer, pose);
        Style look = style;
        for (float[] c : look.curtains) curtain(buffer, pose, t * look.speed, seed + c[0], d, c[1], c[2]);
    }

//? if >=26.1 {
    /** The lights behind all land, in the game's sky pass. */
    public static void drawLights(com.mojang.renderpearl.api.commands.RenderPass pass) {
        if (strength <= 0.001f || !SkyPass.used()) return;
        SkyPass.draw(pass, NightSky.pipeline(), (pose, buffer) -> lights(pose, buffer, SkyPass.RADIUS));
    }
//?}

    private static final int ROWS = 12;

//? if >=26.1 {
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
//?} else {
/*    // Vanilla's lightning look (additive) without writing depth.
    private static RenderType glowType() {
        return new RenderType("let_it_snow_aurora", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, false, false, () -> {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.blendFunc(770, 1);
            com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            com.mojang.blaze3d.systems.RenderSystem.disableCull();
            com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getRendertypeLightningShader);
        }, () -> {
            com.mojang.blaze3d.systems.RenderSystem.enableCull();
            com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }) {};
    }
*///?}

    /** A faint green wash over the northern horizon, under the curtains. */
    private static void glow(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose) {
        int n = 48;
        // faded out at both ends: an edge anywhere near the horizon draws a line across the sky
        float d = DISTANCE * 1.5f, lo = d * (float) Math.tan(Math.toRadians(-14)), mid = d * (float) Math.tan(Math.toRadians(9)), hi = d * (float) Math.tan(Math.toRadians(30));
        for (int i = 0; i < n; i++) {
            float u0 = i / (float) n, u1 = (i + 1) / (float) n;
            double a0 = Math.toRadians(-90 + (u0 - 0.5) * 170), a1 = Math.toRadians(-90 + (u1 - 0.5) * 170);
            float e0 = (float) Math.pow(Math.sin(Math.PI * u0), 2), e1 = (float) Math.pow(Math.sin(Math.PI * u1), 2);
            int c0 = alpha(e0 * strength * 0.12f) << 24 | style.wash, c1 = alpha(e1 * strength * 0.12f) << 24 | style.wash;
            float x0 = (float) Math.cos(a0) * d, z0 = (float) Math.sin(a0) * d, x1 = (float) Math.cos(a1) * d, z1 = (float) Math.sin(a1) * d;
            quad(buffer, pose, x0, z0, x1, z1, lo, mid, lo, mid, c0 & 0xFFFFFF, c0, c1 & 0xFFFFFF, c1);
            quad(buffer, pose, x0, z0, x1, z1, mid, hi, mid, hi, c0, c0 & 0xFFFFFF, c1, c1 & 0xFFFFFF);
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
            pz[i] = north + style.fold * (0.5f * (float) Math.sin(u * 7 + seed + t * 0.0035) + 0.22f * (float) Math.sin(u * 17 + seed * 2 - t * 0.006)
                + 0.06f * (float) Math.sin(u * 47 + t * 0.011));
            base[i] = 1 + 0.07f * (float) Math.sin(u * 5.3 + seed + t * 0.0018);
            // fine rays drifting sideways, each with its own height
            float ray = 0.5f + 0.5f * (float) (0.5 * Math.sin(u * 131 + seed + t * 0.02) + 0.3 * Math.sin(u * 283 - t * 0.033) + 0.2 * Math.sin(u * 61 + t * 0.011));
            ray = Math.max(0, 0.45f + (ray * ray - 0.45f) * style.rays);
            height[i] = style.tall * (1.25f + 0.25f * (float) Math.sin(u * 9 + seed * 1.3 + t * 0.0025)) * (0.6f + 0.8f * ray);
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
            int p0 = alpha(lum[i] * 0.4f) << 24 | style.fringe, p1 = alpha(lum[i + 1] * 0.4f) << 24 | style.fringe;
            sheet(buffer, pose, dist, px[i], pz[i], px[i + 1], pz[i + 1], base[i] - 0.06f, base[i], base[i + 1] - 0.06f, base[i + 1],
                p0 & 0xFFFFFF, p0, p1 & 0xFFFFFF, p1);
            // the soft light spread round its foot, which is what fills the sky from underneath
            int g0 = alpha(lum[i] * 0.2f) << 24 | style.ramp[1], g1 = alpha(lum[i + 1] * 0.2f) << 24 | style.ramp[1];
            for (int side = -1; side <= 1; side += 2) {
                float w = side < 0 ? 0.45f : 0.55f;
                onSky(buffer, pose, dist, px[i], base[i], pz[i], g0);
                onSky(buffer, pose, dist, px[i + 1], base[i + 1], pz[i + 1], g1);
                onSky(buffer, pose, dist, px[i + 1], base[i + 1] + 0.1f, pz[i + 1] + side * w, style.ramp[3]);
                onSky(buffer, pose, dist, px[i], base[i] + 0.1f, pz[i] + side * w, style.ramp[3]);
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
        if (h < 0.2f) rgb = mix(style.ramp[0], style.ramp[1], h / 0.2f);
        else if (h < 0.55f) rgb = mix(style.ramp[1], style.ramp[2], (h - 0.2f) / 0.35f);
        else rgb = mix(style.ramp[2], style.ramp[3], (h - 0.55f) / 0.3f);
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
