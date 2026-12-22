package io.github.profetgit.letitsnow.sky;

import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
//? if >=26.1 {
import net.minecraft.world.attribute.EnvironmentAttributes;
//?}
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A deeper night sky that stays vanilla in spirit: a faint Milky Way band (with its dark rift) turning with vanilla's
 * stars, a few hundred extra dim stars that twinkle, mostly along the band, a soft halo round the moon and, on some
 * nights with a bright moon, a thin 22 degree ring. All additive, pinned to the sky, dimmed by rain, daylight and a
 * bright moon.
 */
public final class NightSky {
    /** Distance of the sky sphere: beyond the farthest land, so far hills cannot be painted over (set each frame). */
    private static float D = 62, K = 1;
    private static final int U = 240, V = 24, STAR_COUNT = 34000, CLUSTERS = 70;
    private static final float[] CP = new float[(U + 1) * (V + 1) * 3];
    private static final float[] CI = new float[(U + 1) * (V + 1)], CCORE = new float[(U + 1) * (V + 1)], CEDGE = new float[(U + 1) * (V + 1)], CROSE = new float[(U + 1) * (V + 1)];
    private static final float[] SP = new float[STAR_COUNT * 3], SB = new float[STAR_COUNT], SPHASE = new float[STAR_COUNT], SSPEED = new float[STAR_COUNT];
    private static final int WU = 72, WV = 36;
    private static final float[] WP = new float[(WU + 1) * (WV + 1) * 3], WI = new float[(WU + 1) * (WV + 1)], WH = new float[(WU + 1) * (WV + 1)];
    private static final float[] WWX = new float[(WU + 1) * (WV + 1) * 3];
    private static final int[] WCOL = new int[(WU + 1) * (WV + 1)];
    private static final int[] SCOL = new int[STAR_COUNT];
    private static final Vector3f BA = new Vector3f(), BB = new Vector3f(), BN = new Vector3f(0.30f, 0.82f, 0.48f).normalize();

    private static float galaxy, halo, ring, sa, ca, sr, cr, full, moonUp;
    private static final Vector3f MOON = new Vector3f(0, 1, 0);
    private static long night = Long.MIN_VALUE;
    private static boolean ringNight;
    /** Tests: fixed galaxy strength (below 0 = off) and a forced ring. */
    public static float force = -1;
    public static boolean forceRing;

    static {
        BA.set(BN).cross(0, 0, 1).normalize();
        BB.set(BN).cross(BA).normalize();
        for (int i = 0; i <= U; i++) {
            float u = (float) (i / (double) U * Math.PI * 2);
            float core = core(u);
            float w = 0.30f + 0.18f * core;
            for (int j = 0; j <= V; j++) {
                float v = j / (float) V * 2 - 1;
                float across = v * w * 1.6f;
                int k = i * (V + 1) + j;
                band(u, across, CP, k * 3);
                float d = density(u, across);
                CI[k] = d;
                CEDGE[k] = Math.min(1, Math.abs(v));
                float rose = tile(u, across * 7 + 40, 22, 5);
                CROSE[k] = Math.max(0, (rose - 0.62f) / 0.38f) * (0.4f + 0.6f * core);
                CCORE[k] = Math.min(1, core * 0.9f + 0.25f * tile(u, across * 9, 54, 7));
            }
        }
        for (int i = 0; i <= WU; i++) {
            float az = i / (float) WU * 6.2831855f;
            for (int j = 0; j <= WV; j++) {
                float el = (j / (float) WV - 0.5f) * 3.1415927f;
                int k = i * (WV + 1) + j;
                WP[k * 3] = (float) (Math.cos(az) * Math.cos(el));
                WP[k * 3 + 1] = (float) Math.sin(el);
                WP[k * 3 + 2] = (float) (Math.sin(az) * Math.cos(el));
                // faint drifting clouds of light over the whole sky, a little brighter near the band's plane
                float cloud = 0.6f * tile(az, el * 2.2f + 20, 7, 11) + 0.4f * tile(az, el * 4.5f + 55, 16, 13);
                float nearBand = (float) Math.exp(-sq((WP[k * 3] * BN.x + WP[k * 3 + 1] * BN.y + WP[k * 3 + 2] * BN.z) / 0.5f));
                WI[k] = Math.max(0, (cloud - 0.35f) / 0.65f) * (0.45f + 0.55f * nearBand);
                WH[k] = tile(az, el * 3 + 80, 9, 17);
            }
        }
        RandomSource r = RandomSource.create(0x5EED51CAL);
        float[] tmp = new float[3];
        float[][] knots = new float[CLUSTERS][3];
        for (float[] k : knots) {
            float x, y, z;
            do { x = r.nextFloat() * 2 - 1; y = r.nextFloat() * 2 - 1; z = r.nextFloat() * 2 - 1; } while (x * x + y * y + z * z > 1 || x * x + y * y + z * z < 0.05f);
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            k[0] = x / len; k[1] = y / len; k[2] = z / len;
        }
        for (int i = 0; i < STAR_COUNT; i++) {
            float x, y, z;
            if (i >= 600 && i % 6 == 1) {
                // loose clusters scattered over the sky, so the dark has places to look at
                float[] k = knots[r.nextInt(CLUSTERS)];
                float spread = 0.02f + 0.05f * r.nextFloat();
                x = k[0] + (float) r.nextGaussian() * spread;
                y = k[1] + (float) r.nextGaussian() * spread;
                z = k[2] + (float) r.nextGaussian() * spread;
            } else if (i < 48 || i % 2 == 0) {
                do { x = r.nextFloat() * 2 - 1; y = r.nextFloat() * 2 - 1; z = r.nextFloat() * 2 - 1; } while (x * x + y * y + z * z > 1 || x * x + y * y + z * z < 0.05f);
            } else {
                // rejection sampling against the band's own brightness, so the star dust follows its clouds
                float u, across;
                do {
                    u = r.nextFloat() * 6.2831855f;
                    across = (float) (r.nextGaussian() * 0.3 * (1 + 0.6 * core(u)));
                } while (r.nextFloat() > Math.min(1, density(u, across) * 1.4f) && i >= 48);
                band(u, across, tmp, 0);
                x = tmp[0]; y = tmp[1]; z = tmp[2];
            }
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            SP[i * 3] = x / len; SP[i * 3 + 1] = y / len; SP[i * 3 + 2] = z / len;
            float q = r.nextFloat();
            SB[i] = i < 600 ? 0.75f + 0.25f * q : 0.5f + 0.5f * q * q * q;
            SPHASE[i] = r.nextFloat() * 6.2831855f;
            SSPEED[i] = 0.07f + r.nextFloat() * 0.22f;
            float c = r.nextFloat();
            SCOL[i] = c < 0.55f ? 0xFFFFFF : c < 0.8f ? 0xBFD2FF : c < 0.93f ? 0xFFE6C2 : 0xFFC8A0;
        }
    }

    private static float core(float u) {
        return (float) Math.exp(-sq(wrap(u - 0.6f)) / 0.55f);
    }

    /** A point of the band: along it by u, off its centre line by an angle. */
    private static void band(float u, float across, float[] out, int at) {
        float cu = (float) Math.cos(u), su = (float) Math.sin(u), cv = (float) Math.cos(across), sv = (float) Math.sin(across);
        out[at] = (BA.x * cu + BB.x * su) * cv + BN.x * sv;
        out[at + 1] = (BA.y * cu + BB.y * su) * cv + BN.y * sv;
        out[at + 2] = (BA.z * cu + BB.z * su) * cv + BN.z * sv;
    }

    /** How bright the band is here, 0..1: soft clouds with dark dust lanes, brightest and broadest at the core. */
    private static float density(float u, float across) {
        float core = core(u);
        float width = 0.2f + 0.14f * core;
        float profile = (float) Math.exp(-sq(across / width) * 1.3f);
        float cloud = 0.62f * tile(u, across * 6, 36, 0) + 0.38f * tile(u, across * 14 + 9, 88, 3);
        cloud = Math.max(0, (cloud - 0.22f) / 0.78f);
        float lane = (0.04f + 0.1f * (float) Math.sin(u * 2.3 + 0.5)) + 0.05f * (tile(u, 3, 30, 0) - 0.5f);
        float dust = (float) Math.exp(-sq((across - lane) / 0.045f)) * (0.45f + 0.55f * core);
        return Math.min(1, profile * (0.12f + 1.0f * cloud * cloud) * (1 - 0.8f * dust) * (0.55f + 0.85f * core));
    }

    /** Noise that joins up all the way round the sky: whole cells (cells of them) in u, cell size about 2pi/cells. */
    private static float tile(float u, float y, int cells, int shift) {
        float x = u / 6.2831855f * cells;
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int x0 = Math.floorMod(xi, cells), x1 = Math.floorMod(xi + 1, cells);
        float a = hash(x0 + shift * 97, yi), b = hash(x1 + shift * 97, yi), c = hash(x0 + shift * 97, yi + 1), d = hash(x1 + shift * 97, yi + 1);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    private static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263 + 0x1B873593;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    /** Smooth value noise, about 1 per unit, tiling round the u circle (u units are scaled to whole cells). */
    private static float noise(float x, float y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    private NightSky() {}

    public static void clear() {
        galaxy = halo = ring = 0;
        night = Long.MIN_VALUE;
    }

    public static float strength() {
        return galaxy;
    }

    public static float haloStrength() {
        return halo;
    }

    public static float ringStrength() {
        return ring;
    }

    private static float sunY = 1;

    /** How far the sky has darkened, 0 with the sun at the horizon to 1 once it is well below: stars come out along this. */
    static float depth() {
        return smooth((-sunY - 0.02f) / 0.55f);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        float wantG = 0, wantH = 0, wantR = 0;
        if (Config.get().enabled && Config.get().nightSky && level.dimension() == Level.OVERWORLD) {
            Vec3 cam = mc.player != null ? mc.player.position() : Vec3.ZERO;
//? if >=26.1 {
            var at = level.environmentAttributes();
            float sb = at.getValue(EnvironmentAttributes.STAR_BRIGHTNESS, cam);
            float star = at.getValue(EnvironmentAttributes.STAR_ANGLE, cam) * Mth.DEG_TO_RAD;
            float moon = at.getValue(EnvironmentAttributes.MOON_ANGLE, cam) * Mth.DEG_TO_RAD;
            float sun = at.getValue(EnvironmentAttributes.SUN_ANGLE, cam) * Mth.DEG_TO_RAD;
            int phase = at.getValue(EnvironmentAttributes.MOON_PHASE, cam).index();
//?} else {
/*            float sb = level.getStarBrightness(1);
            float star = level.getTimeOfDay(1) * Mth.TWO_PI;
            float sun = star, moon = star + Mth.PI;
            int phase = level.getMoonPhase();
*///?}
            sa = Mth.sin(star);
            ca = Mth.cos(star);
            float tilt = Sun.tilt();
            sunY = Mth.cos(sun) * Mth.cos(tilt);
            sr = Mth.sin(tilt);
            cr = Mth.cos(tilt);
            full = Math.abs(phase - 4) / 4f;
            // the moon's direction, as Rays finds it
            MOON.set(-Mth.sin(moon), Mth.cos(moon) * cr, -Mth.cos(moon) * sr);
            moonUp = MOON.y;
            float clear = 1 - level.getRainLevel(1);
            float night = Math.clamp(sb * 2, 0, 1);
            wantG = sb * clear * (1 - 0.5f * full * smooth((moonUp + 0.2f) / 0.5f));
            wantH = (0.3f + 0.7f * full) * smooth(moonUp / 0.25f) * clear * night;
            long n = (level.getOverworldClockTime() + 12000) / 24000;
            if (n != NightSky.night) {
                NightSky.night = n;
                ringNight = RandomSource.create(n * 0x7F4A7C159E3779B9L).nextInt(4) == 0;
            }
            wantR = (ringNight || forceRing) && full >= 0.5f ? wantH : 0;
        }
        if (force >= 0) {
            galaxy = force;
            halo = force;
            ring = forceRing ? force : 0;
            return;
        }
        // about 10 seconds to ease in or out
        galaxy += Math.signum(wantG - galaxy) * Math.min(Math.abs(wantG - galaxy), 1 / 200f);
        halo += Math.signum(wantH - halo) * Math.min(Math.abs(wantH - halo), 1 / 200f);
        ring += Math.signum(wantR - ring) * Math.min(Math.abs(wantR - ring), 1 / 400f);
    }

    public static void submit(RenderPass pass) {
        if ((galaxy <= 0.004f && halo <= 0.004f) || pass.camera == null || SkyPass.used()) return;
        int chunks = Minecraft.getInstance().options.getEffectiveRenderDistance();
        D = Math.max(62, chunks * 14);
        K = D / 62;
        RenderType type = Aurora.glow();
        pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> glows(pose, buffer));
    }

    private static void glows(com.mojang.blaze3d.vertex.PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer) {
        float t = (float) Clock.now();
        float gain = (float) Tune.get(Tune.NIGHTSKY_GALAXY), stars = (float) Tune.get(Tune.NIGHTSKY_STARS), haloGain = (float) Tune.get(Tune.NIGHTSKY_HALO);
        if (galaxy > 0.004f) {
            // stars come out brightest first; the Milky Way and the sky's own glow are the last to arrive
            float depth = force >= 0 ? 1 : depth();
            float late = smooth((depth - 0.55f) / 0.45f);
            if (SkyPass.used()) airglow(buffer, pose, galaxy * gain * late);
            wash(buffer, pose, galaxy * gain * late * 1.15f);
            band(buffer, pose, galaxy * gain * late * 1.05f);
            if (!still()) twinkle(buffer, pose, t, galaxy * stars * 1.3f, depth);
        }
        if (halo > 0.004f && haloGain > 0) moonHalo(buffer, pose, haloGain);
    }

    /** Tests: false draws the old twinkling stars. */
    public static boolean stillStars = true;

    /** Shader packs draw their own sky pass and drop foreign stars there, so they keep the per-frame ones. */
    private static boolean still() {
//? if >=26.1 {
        return stillStars && !io.github.profetgit.letitsnow.pop.ShaderPack.active();
//?} else {
/*        return false;
*///?}
    }

    private static final int BUCKETS = 8;
    private static final int[] FIRST = new int[BUCKETS], QUADS = new int[BUCKETS];
    private static final float[] LEVEL = new float[BUCKETS];
//? if >=26.1 {
    private static com.mojang.renderpearl.api.buffers.GpuBuffer starBuffer;
    private static com.mojang.blaze3d.pipeline.RenderPipeline starPipeline;

    /** The Milky Way, the faint glow and the moon's halo, behind all land. */
    public static void drawGlows(com.mojang.renderpearl.api.commands.RenderPass pass) {
        if ((galaxy <= 0.004f && halo <= 0.004f) || !SkyPass.used()) return;
        if (starBuffer == null) buildStars();
        D = SkyPass.RADIUS;
        K = D / 62;
        SkyPass.draw(pass, starPipeline, NightSky::glows);
    }

    static com.mojang.blaze3d.pipeline.RenderPipeline pipeline() {
        if (starBuffer == null) buildStars();
        return starPipeline;
    }

    /** The extra stars, built once and drawn right after vanilla's: only the sky's turn and their brightness change. */
    public static void drawStars(com.mojang.renderpearl.api.commands.RenderPass pass, com.mojang.blaze3d.vertex.PoseStack ps, float starAngle) {
        float strength = galaxy * (float) Tune.get(Tune.NIGHTSKY_STARS) * 1.3f;
        if (galaxy <= 0.004f || strength <= 0 || !still()) return;
        if (starBuffer == null) buildStars();
        float depth = force >= 0 ? 1 : depth();
        ps.pushPose();
        ps.rotateDegrees(com.mojang.math.Axis.YP, -90);
        ps.rotate(com.mojang.math.Axis.XP, starAngle);
        var view = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.mul(ps.last().pose());
        var indices = com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        int most = 0;
        for (int q : QUADS) most = Math.max(most, q);
        var index = indices.getBuffer(most * 6);
        pass.setPipeline(com.mojang.blaze3d.systems.RenderSystem.getCompiledPipeline(starPipeline, pass.activeSubpass()));
        com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
        pass.setVertexBuffer(0, starBuffer.slice());
        pass.setIndexBuffer(index, indices.type());
        for (int b = 0; b < BUCKETS; b++) {
            float out = smooth((depth * 1.2f - (1 - LEVEL[b]) * 1.8f) / 0.2f);
            int quads = (int) (QUADS[b] * Math.min(1, strength));
            if (out <= 0 || quads == 0) continue;
            pass.setUniform("DynamicTransforms", com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms()
                .writeTransform(new org.joml.Matrix4f(view), new org.joml.Vector4f(1, 1, 1, out * Math.min(1, strength))));
            pass.drawIndexed(quads * 6, 1, 0, FIRST[b] * 4, 0);
        }
        view.popMatrix();
        ps.popPose();
    }

    private static void buildStars() {
        starPipeline = com.mojang.blaze3d.pipeline.RenderPipeline.builder()
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath(io.github.profetgit.letitsnow.LetItSnow.ID, "pipeline/stars"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
            .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(com.mojang.renderpearl.api.pipeline.BlendFunction.LIGHTNING))
            .withCull(false)
            .build();
        try (var bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder((STAR_COUNT + 48) * 4 * com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            var out = new com.mojang.blaze3d.vertex.BufferBuilder(bytes, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR);
            RandomSource turn = RandomSource.create(77);
            int at = 0;
            for (int b = 0; b < BUCKETS; b++) {
                float lo = 0.5f + 0.5f * b / BUCKETS, hi = 0.5f + 0.5f * (b + 1) / BUCKETS;
                LEVEL[b] = (lo + hi) / 2;
                FIRST[b] = at;
                for (int i = 0; i < STAR_COUNT; i++) {
                    if (SB[i] < lo || SB[i] >= hi && b < BUCKETS - 1) continue;
                    boolean feature = i < 48;
                    float half = (feature ? 0.085f : i < 600 ? 0.07f : 0.042f + 0.032f * SB[i]) * 100 / 62;
                    // the average of the old twinkle
                    float a = feature ? 0.95f : SB[i] * 0.75f;
                    Vector3f d = new Vector3f(SP[i * 3], SP[i * 3 + 1], SP[i * 3 + 2]);
                    Vector3f r = new Vector3f(d).cross(Math.abs(d.x) < 0.9f ? 1 : 0, Math.abs(d.x) < 0.9f ? 0 : 1, 0).normalize()
                        .rotateAxis(turn.nextFloat() * 6.2831855f, d.x, d.y, d.z);
                    Vector3f u = new Vector3f(d).cross(r).normalize();
                    square(out, d, r, u, half, alpha(a) << 24 | SCOL[i]);
                    at++;
                    if (feature) {
                        square(out, d, r, u, half * 2, alpha(a * 0.16f) << 24 | SCOL[i]);
                        at++;
                    }
                }
                QUADS[b] = at - FIRST[b];
            }
            try (var mesh = out.buildOrThrow()) {
                starBuffer = com.mojang.blaze3d.systems.RenderSystem.getDevice().createBuffer(() -> "Finishing Touches stars", 40, mesh.vertexBuffer());
            }
        }
    }

    private static void square(com.mojang.blaze3d.vertex.BufferBuilder out, Vector3f d, Vector3f r, Vector3f u, float half, int argb) {
        for (int c = 0; c < 4; c++) {
            float x = c == 1 || c == 2 ? half : -half, y = c >= 2 ? half : -half;
            out.addVertex(d.x * 100 + r.x * x + u.x * y, d.y * 100 + r.y * x + u.y * y, d.z * 100 + r.z * x + u.z * y).setColor(argb);
        }
    }
//?}

    private static final float[] WX = new float[(U + 1) * (V + 1) * 3];
    private static final int[] COL = new int[(U + 1) * (V + 1)];
    private static final Vector3f TMP = new Vector3f();

    /** Celestial to world, as vanilla draws its stars (turn about east-west by the star angle, quarter turn about up) and Iris's tilt. */
    private static Vector3f world(float x, float y, float z) {
        float y1 = y * ca - z * sa, z1 = y * sa + z * ca;
        float x2 = -z1, y2 = y1, z2 = x;
        return TMP.set(x2, y2 * cr - z2 * sr, y2 * sr + z2 * cr);
    }

    private static void band(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float strength) {
        float[] wx = WX;
        int[] col = COL;
        for (int k = 0; k < CI.length; k++) {
            Vector3f w = world(CP[k * 3], CP[k * 3 + 1], CP[k * 3 + 2]);
            wx[k * 3] = w.x * D; wx[k * 3 + 1] = w.y * D; wx[k * 3 + 2] = w.z * D;
            // a touch of fade near the horizon, where haze would hide it
            // the band thins out and is gone a little above the horizon; stars and the faint glow go all the way down
            float horizon = smooth((w.y - 0.04f) / 0.3f);
            int rgb = mix(0xB4C6F0, 0xFFE0B4, CCORE[k]);
            rgb = mix(rgb, 0x8C98F2, CEDGE[k] * CEDGE[k] * 0.55f);
            rgb = mix(rgb, 0xFF9DB8, CROSE[k] * 0.4f);
            col[k] = alpha(CI[k] * 0.95f * strength * horizon) << 24 | rgb;
        }
        for (int i = 0; i < U; i++) {
            for (int j = 0; j < V; j++) {
                int a = i * (V + 1) + j, b = (i + 1) * (V + 1) + j;
                if (wx[a * 3 + 1] < -D * 0.75f && wx[b * 3 + 1] < -D * 0.75f && wx[(a + 1) * 3 + 1] < -D * 0.75f && wx[(b + 1) * 3 + 1] < -D * 0.75f) continue;
                if ((col[a] | col[b] | col[a + 1] | col[b + 1]) >>> 24 == 0) continue;
                vertex(buffer, pose, wx, a, col[a]);
                vertex(buffer, pose, wx, b, col[b]);
                vertex(buffer, pose, wx, b + 1, col[b + 1]);
                vertex(buffer, pose, wx, a + 1, col[a + 1]);
            }
        }
    }

    /** The whole sky gets a faint, cloudy depth in deep blue and teal, turning with the stars, so the dark between stars is not flat. */
    private static void wash(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float strength) {
        for (int k = 0; k < WI.length; k++) {
            Vector3f w = world(WP[k * 3], WP[k * 3 + 1], WP[k * 3 + 2]);
            WWX[k * 3] = w.x * D * 1.12f; WWX[k * 3 + 1] = w.y * D * 1.12f; WWX[k * 3 + 2] = w.z * D * 1.12f;
            // nebula colours: violet through blue to teal, rose in the thickest places
            int rgb = WH[k] < 0.5f ? mix(0x8A3CC8, 0x3E58D8, WH[k] * 2) : mix(0x3E58D8, 0x22B0A0, WH[k] * 2 - 1);
            rgb = mix(rgb, 0xD0489A, (WI[k] - 0.55f) * 2);
            WCOL[k] = alpha(WI[k] * (0.35f + 0.4f * WI[k]) * strength * smooth((w.y + 0.75f) / 0.5f) * SkyPass.aboveLand(w.y)) << 24 | rgb;
        }
        for (int i = 0; i < WU; i++) {
            for (int j = 0; j < WV; j++) {
                int a = i * (WV + 1) + j, b = (i + 1) * (WV + 1) + j;
                if (WWX[a * 3 + 1] < -D * 0.75f && WWX[b * 3 + 1] < -D * 0.75f && WWX[(a + 1) * 3 + 1] < -D * 0.75f && WWX[(b + 1) * 3 + 1] < -D * 0.75f) continue;
                if ((WCOL[a] | WCOL[b] | WCOL[a + 1] | WCOL[b + 1]) >>> 24 == 0) continue;
                vertex(buffer, pose, WWX, a, WCOL[a]);
                vertex(buffer, pose, WWX, b, WCOL[b]);
                vertex(buffer, pose, WWX, b + 1, WCOL[b + 1]);
                vertex(buffer, pose, WWX, a + 1, WCOL[a + 1]);
            }
        }
    }

    /** A very faint teal glow low on the whole horizon, like the night airglow. */
    private static void airglow(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float strength) {
        int n = 64;
        float lo = D * (float) Math.tan(Math.toRadians(-45)), hi = D * (float) Math.tan(Math.toRadians(13));
        for (int i = 0; i < n; i++) {
            double a0 = i / (double) n * Math.PI * 2, a1 = (i + 1) / (double) n * Math.PI * 2;
            float v0 = 0.7f + 0.3f * (float) Math.sin(a0 * 3 + 1), v1 = 0.7f + 0.3f * (float) Math.sin(a1 * 3 + 1);
            int c0 = alpha(0.07f * strength * v0) << 24 | 0x3C8FA0, c1 = alpha(0.07f * strength * v1) << 24 | 0x3C8FA0;
            float x0 = (float) Math.cos(a0) * D, z0 = (float) Math.sin(a0) * D, x1 = (float) Math.cos(a1) * D, z1 = (float) Math.sin(a1) * D;
            buffer.addVertex(pose, x0, lo, z0).setColor(c0);
            buffer.addVertex(pose, x1, lo, z1).setColor(c1);
            buffer.addVertex(pose, x1, hi, z1).setColor(c1 & 0xFFFFFF);
            buffer.addVertex(pose, x0, hi, z0).setColor(c0 & 0xFFFFFF);
        }
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float[] p, int k, int argb) {
        buffer.addVertex(pose, p[k * 3], p[k * 3 + 1], p[k * 3 + 2]).setColor(argb);
    }

    private static void twinkle(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float t, float strength, float depth) {
        int count = (int) Math.min(STAR_COUNT, STAR_COUNT * Math.max(0, strength));
        for (int i = 0; i < count; i++) {
            Vector3f w = world(SP[i * 3], SP[i * 3 + 1], SP[i * 3 + 2]);
            if (w.y < -0.75f) continue;
            float tw = 0.75f + 0.25f * (float) Math.sin(t * SSPEED[i] + SPHASE[i]);
            float out = smooth((depth * 1.2f - (1 - SB[i]) * 1.8f) / 0.2f);
            if (out <= 0) continue;
            float a = SB[i] * tw * out * Math.min(1, strength) * smooth((w.y + 0.75f) / 0.5f) * SkyPass.aboveLand(w.y);
            if (a < 0.03f) continue;
            boolean feature = i < 48;
            float half = K * (feature ? 0.085f : i < 600 ? 0.07f : 0.042f + 0.032f * SB[i]);
            if (feature) a = out * Math.min(1, (0.8f + 0.2f * tw)) * Math.min(1, strength) * smooth((w.y + 0.75f) / 0.5f) * SkyPass.aboveLand(w.y);
            float px = w.x * D, py = w.y * D, pz = w.z * D;
            float rx = w.z, rz = -w.x, rl = (float) Math.sqrt(rx * rx + rz * rz);
            if (rl < 1e-4f) continue;
            rx = rx / rl * half; rz = rz / rl * half;
            // up across the view, square to the right-hand side: a round-cornered pixel, not a skewed diamond
            float ux = rz * w.y * 0, uy = 0, uz = 0;
            {
                float nx = rx / half, nz = rz / half;
                float cx = w.y * nz, cy = w.z * nx - w.x * nz, cz = -w.y * nx;
                float cl = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
                ux = cx / cl * half; uy = cy / cl * half; uz = cz / cl * half;
            }
            int argb = alpha(a) << 24 | SCOL[i];
            buffer.addVertex(pose, px - rx - ux, py - uy, pz - rz - uz).setColor(argb);
            buffer.addVertex(pose, px + rx - ux, py - uy, pz + rz - uz).setColor(argb);
            buffer.addVertex(pose, px + rx + ux, py + uy, pz + rz + uz).setColor(argb);
            buffer.addVertex(pose, px - rx + ux, py + uy, pz - rz + uz).setColor(argb);
            if (feature) {
                // a soft bloom round the brightest stars
                int fade = alpha(a * 0.16f) << 24 | SCOL[i];
                int none = SCOL[i];
                float gx = rx * 4, gy = uy * 4, gz = rz * 4, hx = ux * 4, hz = uz * 4;
                buffer.addVertex(pose, px - gx - hx, py - gy, pz - gz - hz).setColor(none);
                buffer.addVertex(pose, px + gx - hx, py - gy, pz + gz - hz).setColor(none);
                buffer.addVertex(pose, px + gx + hx, py + gy, pz + gz + hz).setColor(none);
                buffer.addVertex(pose, px - gx + hx, py + gy, pz - gz + hz).setColor(none);
                buffer.addVertex(pose, px - rx * 2 - ux * 2, py - uy * 2, pz - rz * 2 - uz * 2).setColor(fade);
                buffer.addVertex(pose, px + rx * 2 - ux * 2, py - uy * 2, pz + rz * 2 - uz * 2).setColor(fade);
                buffer.addVertex(pose, px + rx * 2 + ux * 2, py + uy * 2, pz + rz * 2 + uz * 2).setColor(fade);
                buffer.addVertex(pose, px - rx * 2 + ux * 2, py + uy * 2, pz - rz * 2 + uz * 2).setColor(fade);
            }
        }
    }

    /** A soft glow round the moon, and the thin 22 degree ring on some bright-moon nights. */
    private static void moonHalo(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, float gain) {
        Vector3f m = new Vector3f(MOON).normalize();
        Vector3f r = new Vector3f(m).cross(0, 1, 0);
        if (r.lengthSquared() < 1e-4f) r.set(1, 0, 0);
        r.normalize();
        Vector3f u = new Vector3f(r).cross(m).normalize();
        float strength = halo * gain * (0.93f + 0.07f * (float) Math.sin(Clock.now() * 0.021));
        float spread = 0.65f + 0.35f * full;
        float[] ang = {0f, 4f * spread, 8f * spread, 12.5f * spread, 19f * spread};
        float[] al = {0.05f, 0.075f, 0.04f, 0.018f, 0f};
        ringFan(buffer, pose, m, r, u, ang, al, strength, 0xBCCBF0, 0xBCCBF0);
        if (ring > 0.004f) {
            float[] ra = {19.5f, 21f, 22.2f, 23.5f, 26f};
            float[] rl = {0f, 0.045f, 0.055f, 0.025f, 0f};
            ringFan(buffer, pose, m, r, u, ra, rl, ring * gain, 0xFFD6B8, 0xB4C8FF);
        }
    }

    private static void ringFan(com.mojang.blaze3d.vertex.VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Vector3f m, Vector3f r, Vector3f u,
                                float[] ang, float[] al, float strength, int inner, int outer) {
        int seg = 72;
        for (int s = 0; s < seg; s++) {
            double p0 = s / (double) seg * Math.PI * 2, p1 = (s + 1) / (double) seg * Math.PI * 2;
            for (int k = 0; k + 1 < ang.length; k++) {
                float[] pts = new float[12];
                int[] cs = new int[4];
                int n = 0;
                for (int e = 0; e < 4; e++) {
                    double p = (e == 0 || e == 3) ? p0 : p1;
                    int ki = (e == 0 || e == 1) ? k : k + 1;
                    float rad = (float) Math.tan(Math.toRadians(ang[ki]));
                    float px = m.x + (r.x * (float) Math.cos(p) + u.x * (float) Math.sin(p)) * rad;
                    float py = m.y + (r.y * (float) Math.cos(p) + u.y * (float) Math.sin(p)) * rad;
                    float pz = m.z + (r.z * (float) Math.cos(p) + u.z * (float) Math.sin(p)) * rad;
                    float len = (float) Math.sqrt(px * px + py * py + pz * pz);
                    pts[n * 3] = px / len * D; pts[n * 3 + 1] = py / len * D; pts[n * 3 + 2] = pz / len * D;
                    float f = (ang[ki] - ang[0]) / (ang[ang.length - 1] - ang[0]);
                    cs[n] = alpha(al[ki] * strength * smooth((py / len + 0.75f) / 0.5f) * SkyPass.aboveLand(py / len)) << 24 | mix(inner, outer, f);
                    n++;
                }
                if ((cs[0] | cs[1] | cs[2] | cs[3]) >>> 24 == 0) continue;
                for (int e = 0; e < 4; e++) buffer.addVertex(pose, pts[e * 3], pts[e * 3 + 1], pts[e * 3 + 2]).setColor(cs[e]);
            }
        }
    }

    private static float sq(float x) {
        return x * x;
    }

    private static float wrap(float a) {
        a = (float) (a % (Math.PI * 2));
        if (a > Math.PI) a -= (float) (Math.PI * 2);
        if (a < -Math.PI) a += (float) (Math.PI * 2);
        return a;
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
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
}
