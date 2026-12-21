package io.github.profetgit.letitsnow.snow;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.blizzard.Blizzard;
import io.github.profetgit.letitsnow.fx.Light;
import io.github.profetgit.letitsnow.wind.Wind;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Falling snow as single flakes in place of vanilla's flat see-through columns. Every flake is a pure function of game
 * time: it lives in a box that wraps around the camera, falls, sways on its own beat and leans with the wind. Fall and
 * drift are summed frame by frame, so a change of weather changes their speed, never jumps the flakes. In a blizzard
 * they stretch into streaks and loose snow skims the ground.
 */
public final class Snowfall {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LetItSnow.ID, "textures/particle/flakes.png");
    private static final int SHAPES = 5, STREAK = 4;

    /** count, box width, box height, half the quad, blocks fallen a tick, sway in blocks. */
    private record Layer(int count, double width, double height, float size, double fall, double sway, float[] seeds, int[] shapes) {
        static Layer of(long seed, int count, double width, double height, float size, double fall, double sway, int[] weights) {
            RandomSource random = RandomSource.create(seed);
            float[] seeds = new float[count * 6];
            int[] shapes = new int[count];
            for (int i = 0; i < seeds.length; i++) seeds[i] = random.nextFloat();
            for (int i = 0; i < count; i++) shapes[i] = weights[random.nextInt(weights.length)];
            return new Layer(count, width, height, size, fall, sway, seeds, shapes);
        }
    }

    private static final Layer[] LAYERS = {
        // close by: a few big soft flakes to watch
        Layer.of(11, 1200, 18, 14, 0.08f, 0.045, 0.35, new int[] {0, 1, 1, 2, 2, 3}),
        // the body of the snowfall
        Layer.of(23, 7800, 36, 22, 0.09f, 0.055, 0.25, new int[] {0, 0, 1, 1, 2}),
        // far off: thickens the air
        Layer.of(37, 9000, 72, 32, 0.15f, 0.06, 0.2, new int[] {0, 1}),
    };

    /** Loose snow skimming the ground, in blizzards only. */
    private static final Layer GROUND = Layer.of(51, 2600, 36, 1.4, 0.07f, 0, 0.12, new int[] {0, 0, 1});
    private static final double HEADING = 0.7;

    private static double lastTime, fallen, windX, windZ;
    private static final Long2ObjectOpenHashMap<Column> COLUMNS = new Long2ObjectOpenHashMap<>();
    // World queries are kept between frames and refreshed a few at a time, so a slow query (another mod hooking the
    // biome or light lookups) costs at most BUDGET_NANOS a frame; over budget a flake uses the stale entry or waits.
    private static final int MAX_COLUMNS = 20000, BUDGET = 300, STALE = 40;
    private static final long BUDGET_NANOS = 1_000_000L;
    private static ClientLevel seen;
    private static int frameId;
    private static final Batch[] BATCHES = {new Batch(), new Batch()};
    private static int batchAt;
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final Vector3f SCRATCH_C = new Vector3f(), SCRATCH_SIDE = new Vector3f(), SCRATCH_ALONG = new Vector3f();
    private static RenderType type, behind;
    /** Flakes drawn last frame, for the test scenes. */
    public static int drawn;
    /** Cost counters, for the test scenes: time in submit, frames submitted, fresh world lookups. */
    public static long nanos, frames, lookups;
    private static boolean ran;

    private Snowfall() {}

    public static boolean on() {
        Config c = Config.get();
        return c.enabled && c.snowfall;
    }

    private static final class Column {
        int floor, light, gustFrame = -1;
        boolean snows;
        double stamp;
        float gust;
    }

    /** Every flake of a frame as plain numbers: x y z roll size stretch, and shape color light. */
    private static final class Batch {
        float[] f = new float[6 * 4096];
        int[] i = new int[3 * 4096];
        int n;
        final Quaternionf facing = new Quaternionf();
        final Vector3f motion = new Vector3f();

        void add(float x, float y, float z, float roll, int shape, float size, float stretch, int color, int light) {
            if (n * 6 == f.length) {
                f = java.util.Arrays.copyOf(f, f.length * 2);
                i = java.util.Arrays.copyOf(i, i.length * 2);
            }
            int a = n * 6, b = n * 3;
            f[a] = x;
            f[a + 1] = y;
            f[a + 2] = z;
            f[a + 3] = roll;
            f[a + 4] = size;
            f[a + 5] = stretch;
            i[b] = shape;
            i[b + 1] = color;
            i[b + 2] = light;
            n++;
        }
    }

    public static void submit(RenderPass pass) {
        long start = System.nanoTime();
        ran = false;
        try {
            submit0(pass);
        } finally {
            if (ran) {
                nanos += System.nanoTime() - start;
                frames++;
            }
        }
    }

    private static void submit0(RenderPass pass) {
        drawn = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || pass.camera == null || !on()) {
            if (!COLUMNS.isEmpty()) COLUMNS.clear();
            return;
        }
        if (level != seen || COLUMNS.size() > MAX_COLUMNS) {
            COLUMNS.clear();
            seen = level;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float rain = level.getRainLevel(partial);
        if (rain <= 0) return;
        ParticleStatus status = mc.options.particles().get();
        double detail = status == ParticleStatus.MINIMAL ? 0.35 : status == ParticleStatus.DECREASED ? 0.65 : 1;
        ran = true;
        double storm = Blizzard.level();
        double t = level.getGameTime() % 1_000_000L + partial;
        double now = level.getGameTime() + partial;
        double dt = Math.clamp(now - lastTime, 0, 3);
        lastTime = now;
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        double windTime = Wind.time(level, partial);
        double gust = Wind.gust(windTime, cx, cz);
        double heading = HEADING + (Wind.direction(windTime) - HEADING) * storm;
        double speed = 0.016 + storm * 0.42 * (0.6 + 0.8 * gust);
        double vx = Math.cos(heading) * speed, vz = Math.sin(heading) * speed;
        fallen += dt * (1 + 0.9 * storm);
        windX += dt * vx;
        windZ += dt * vz;

        frameId++;
        long budgetStart = System.nanoTime();
        int fresh = 0;
        Batch batch = BATCHES[batchAt ^= 1];
        batch.n = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        double stormMax = 1 + 0.3 * storm;
        for (Layer layer : new Layer[] {LAYERS[0], LAYERS[1], LAYERS[2], GROUND}) {
            boolean ground = layer == GROUND;
            double want = layer.count * detail * Math.min(1, rain * (ground ? storm : 0.62 + 0.38 * storm));
            double half = layer.width / 2;
            double sway = layer.sway * (1 + 0.5 * gust + 1.5 * storm);
            for (int i = 0; i < want; i++) {
                float[] s = layer.seeds;
                int k = i * 6;
                double phase = s[k + 3] * Math.PI * 2;
                double beat = 0.035 + 0.045 * s[k + 4];
                double ry = 0;
                if (!ground) {
                    double y = s[k + 1] * layer.height - fallen * layer.fall * (0.75 + 0.5 * s[k + 5]);
                    // eddies: flakes tumble up and down in the storm
                    if (storm > 0) y += storm * 0.6 * Math.sin(t * beat * 2.3 + phase * 3);
                    ry = wrap(y - cy, layer.height);
                    if (Math.abs(ry) > 14) continue;
                }
                double carry = (0.8 + 0.4 * s[k + 5]) * (ground ? 1.2 : 1);
                double x = s[k] * layer.width + windX * carry + Math.sin(t * beat + phase) * sway;
                double z = s[k + 2] * layer.width + windZ * carry + Math.cos(t * beat * 0.8 + phase) * sway;
                double rx = wrap(x - cx, layer.width), rz = wrap(z - cz, layer.width);
                double flat = Math.sqrt(rx * rx + rz * rz);
                if (flat >= half) continue;
                // flakes join a few at a time as the weather builds
                double base = smooth((half - flat) / (half * 0.25)) * Math.min(1, (want - i) / (layer.count * 0.12));
                double far = 0, cheap = base;
                if (!ground) {
                    far = Math.sqrt(flat * flat + ry * ry);
                    // never a white blob in the eye
                    cheap *= smooth((far - 0.4) / 1.6) * smooth((layer.height / 2 - Math.abs(ry)) / 2.5)
                        // each layer hands over to the next one out
                        * (layer == LAYERS[2] ? smooth((far - 10) / 8) : 1);
                }
                // what the world can still add is at most 1 (the storm sheets up to 1 + 0.3 storm)
                if (cheap * stormMax <= 0.03) continue;
                double wx = cx + rx, wz = cz + rz;
                int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
                long key = (long) bx << 32 | bz & 0xFFFFFFFFL;
                Column column = COLUMNS.get(key);
                if (column == null || now - column.stamp > STALE + (key & 15)) {
                    if (fresh >= BUDGET || System.nanoTime() - budgetStart > BUDGET_NANOS) {
                        if (column == null) continue;
                    } else {
                        fresh++;
                        lookups++;
                        if (column == null) COLUMNS.put(key, column = new Column());
                        column.floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
                        at.set(bx, Math.max(column.floor, (int) Math.floor(cy)), bz);
                        column.snows = level.getPrecipitationAt(at) == Biome.Precipitation.SNOW;
                        column.light = column.snows ? bright(Light.at(level, at)) : 0;
                        column.stamp = now;
                    }
                }
                if (!column.snows) continue;
                if (storm > 0 && column.gustFrame != frameId) {
                    column.gust = (float) Wind.gust(windTime, bx, bz);
                    column.gustFrame = frameId;
                }
                double gustHere = storm > 0 ? column.gust : 0;
                if (ground) {
                    ry = column.floor + 0.08 + s[k + 1] * s[k + 1] * layer.height + 0.15 * Math.sin(t * beat * 3 + phase) - cy;
                    far = Math.sqrt(flat * flat + ry * ry);
                    cheap = base * smooth((far - 0.4) / 1.6);
                }
                double wy = cy + ry;
                if (wy < column.floor || Math.abs(ry) > 14) continue;
                double alpha = cheap;
                // melts into the ground instead of vanishing
                if (!ground) alpha *= smooth((wy - column.floor) / 0.5 + 0.25);
                // sheets of thick snow sweep through with thinner air between them
                alpha *= 1 - storm + storm * (0.2 + 1.1 * gustHere);
                alpha = Math.min(1, alpha);
                if (alpha <= 0.03) continue;
                // some flakes tear into thin streaks, the rest stay flakes; never a streak right at the eye
                boolean streak = storm > 0.05 && far > 3 && s[k + 4] < storm * (ground ? 0.7 : 0.4);
                float roll = (float) (Math.sin(t * beat * 0.6 + phase * 2) * 0.55);
                batch.add((float) rx, (float) ry, (float) rz, roll, streak ? STREAK : layer.shapes[i], layer.size,
                    streak ? (float) (1.2 + 1.3 * storm * (0.5 + gustHere)) : 0,
                    ARGB.colorFromFloat((float) (alpha * (0.7 + 0.3 * s[k + 5])), 0.95f, 0.975f, 1), column.light);
            }
        }
        // the way the flakes are going, for the streaks
        batch.motion.set((float) vx, (float) (-0.1 * storm - 0.05), (float) vz).normalize();
        drawn = batch.n;
        if (batch.n == 0) return;
        if (type == null) type = RenderTypes.entityTranslucent(TEXTURE);
        batch.facing.set(pass.camera.orientation);
        // Twice, each half as strong. Before the see-through blocks, writing no depth, so a flake behind stained glass is
        // seen through it; that pass has no lightmap, so it is dimmed by hand. After them, for the flakes in front.
        if (behind == null) behind = RenderTypes.entityShadow(TEXTURE);
        float day = 1 - Math.clamp(level.getSkyDarken() / 11f, 0, 1);
        // a shader pack shades both passes like solid things, dark on its bright sky: there, one self-lit pass
        if (io.github.profetgit.letitsnow.pop.ShaderPack.active()) {
            io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, RenderTypes.entityTranslucentEmissive(TEXTURE), draw(batch, day, false));
            return;
        }
        pass.collector.submitCustomGeometry(pass.ps, behind, draw(batch, day, true));
        io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, type, draw(batch, -1, true));
    }

    /** @param day daylight 0..1 to dim by, or -1 where the lightmap does it. */
    private static net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer draw(Batch batch, float day, boolean half) {
        return (pose, out) -> {
            Quaternionf q = SCRATCH_Q;
            Vector3f c = SCRATCH_C, side = SCRATCH_SIDE, along = SCRATCH_ALONG;
            float[] data = batch.f;
            int[] ints = batch.i;
            Vector3f motion = batch.motion;
            for (int n = 0; n < batch.n; n++) {
                int a = n * 6, b = n * 3;
                float fx = data[a], fy = data[a + 1], fz = data[a + 2], roll = data[a + 3], size = data[a + 4], stretch = data[a + 5];
                int shape = ints[b], light = ints[b + 2];
                int alpha = ARGB.alpha(ints[b + 1]);
                int color = ARGB.color(half ? (int) (255 * (1 - Math.sqrt(1 - alpha / 255.0))) : alpha, ints[b + 1]);
                if (day >= 0) {
                    float lit = 0.25f + 0.75f * Math.max(LightCoordsUtil.block(light) / 15f, LightCoordsUtil.sky(light) / 15f * day);
                    color = ARGB.color(ARGB.alpha(color), (int) (ARGB.red(color) * lit), (int) (ARGB.green(color) * lit), (int) (ARGB.blue(color) * lit));
                }
                q.set(batch.facing).rotateZ(roll);
                float u0 = shape / (float) SHAPES, u1 = (shape + 1) / (float) SHAPES;
                for (int v = 0; v < 4; v++) {
                    float sa = v < 2 ? 1 : -1, sb = v == 1 || v == 2 ? 1 : -1;
                    c.set(sa, sb, 0).mul(size).rotate(q);
                    if (stretch > 0) {
                        // across the motion as seen from the eye, then drawn out along it
                        side.set(fx, fy, fz).cross(motion);
                        if (side.lengthSquared() > 1e-4f) {
                            side.normalize();
                            along.set(motion).mul(sb * size * stretch);
                            c.set(side).mul(sa * size).add(along);
                        }
                    }
                    c.add(fx, fy, fz);
                    out.addVertex(pose, c.x, c.y, c.z).setColor(color).setUv(v < 2 ? u1 : u0, v == 1 || v == 2 ? 0 : 1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
                }
            }
        };
    }

    /** Snow catches what little light there is: a shade brighter than the air around it, like vanilla's. */
    private static int bright(int light) {
        return LightCoordsUtil.pack((LightCoordsUtil.block(light) * 3 + 15) / 4, (LightCoordsUtil.sky(light) * 3 + 15) / 4);
    }

    /** Into -size/2 .. size/2. */
    private static double wrap(double v, double size) {
        return v - Math.floor(v / size + 0.5) * size;
    }

    private static double smooth(double v) {
        v = Math.clamp(v, 0, 1);
        return v * v * (3 - 2 * v);
    }
}
