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
    private static RenderType type, behind;
    /** Flakes drawn last frame, for the test scenes. */
    public static int drawn;

    private Snowfall() {}

    public static boolean on() {
        Config c = Config.get();
        return c.enabled && c.snowfall;
    }

    private record Column(int floor, boolean snows, int light, float gust) {}

    private record Flake(float x, float y, float z, float roll, int shape, float size, float stretch, int color, int light) {}

    public static void submit(RenderPass pass) {
        drawn = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || pass.camera == null || !on()) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float rain = level.getRainLevel(partial);
        if (rain <= 0) return;
        ParticleStatus status = mc.options.particles().get();
        double detail = status == ParticleStatus.MINIMAL ? 0.35 : status == ParticleStatus.DECREASED ? 0.65 : 1;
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

        COLUMNS.clear();
        java.util.List<Flake> flakes = new java.util.ArrayList<>(4096);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Layer layer : new Layer[] {LAYERS[0], LAYERS[1], LAYERS[2], GROUND}) {
            boolean ground = layer == GROUND;
            double want = layer.count * detail * Math.min(1, rain * (ground ? storm : 0.62 + 0.38 * storm));
            double half = layer.width / 2;
            for (int i = 0; i < want; i++) {
                float[] s = layer.seeds;
                int k = i * 6;
                double phase = s[k + 3] * Math.PI * 2;
                double beat = 0.035 + 0.045 * s[k + 4];
                double sway = layer.sway * (1 + 0.5 * gust + 1.5 * storm);
                double carry = (0.8 + 0.4 * s[k + 5]) * (ground ? 1.2 : 1);
                double x = s[k] * layer.width + windX * carry + Math.sin(t * beat + phase) * sway;
                double z = s[k + 2] * layer.width + windZ * carry + Math.cos(t * beat * 0.8 + phase) * sway;
                double y = s[k + 1] * layer.height - fallen * layer.fall * (0.75 + 0.5 * s[k + 5]);
                // eddies: flakes tumble up and down in the storm
                if (!ground) y += storm * 0.6 * Math.sin(t * beat * 2.3 + phase * 3);
                double rx = wrap(x - cx, layer.width), rz = wrap(z - cz, layer.width);
                double ry = ground ? 0 : wrap(y - cy, layer.height);
                double wx = cx + rx, wz = cz + rz;
                int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
                long key = (long) bx << 32 | bz & 0xFFFFFFFFL;
                Column column = COLUMNS.get(key);
                if (column == null) {
                    int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
                    at.set(bx, Math.max(floor, (int) Math.floor(cy)), bz);
                    boolean snows = level.getPrecipitationAt(at) == Biome.Precipitation.SNOW;
                    column = new Column(floor, snows, snows ? bright(Light.at(level, at)) : 0,
                        storm > 0 ? (float) Wind.gust(windTime, bx, bz) : 0);
                    COLUMNS.put(key, column);
                }
                if (!column.snows) continue;
                if (ground) ry = column.floor + 0.08 + s[k + 1] * s[k + 1] * layer.height + 0.15 * Math.sin(t * beat * 3 + phase) - cy;
                double wy = cy + ry;
                if (wy < column.floor || Math.abs(ry) > 14) continue;
                double flat = Math.sqrt(rx * rx + rz * rz);
                double far = Math.sqrt(flat * flat + ry * ry);
                double alpha = smooth((half - flat) / (half * 0.25))
                    // flakes join a few at a time as the weather builds
                    * Math.min(1, (want - i) / (layer.count * 0.12))
                    // never a white blob in the eye
                    * smooth((far - 0.4) / 1.6);
                if (!ground) alpha *= smooth((layer.height / 2 - Math.abs(ry)) / 2.5)
                    // melts into the ground instead of vanishing
                    * smooth((wy - column.floor) / 0.5 + 0.25)
                    // each layer hands over to the next one out
                    * (layer == LAYERS[2] ? smooth((far - 10) / 8) : 1);
                // sheets of thick snow sweep through with thinner air between them
                alpha *= 1 - storm + storm * (0.2 + 1.1 * column.gust);
                alpha = Math.min(1, alpha);
                if (alpha <= 0.03) continue;
                // some flakes tear into thin streaks, the rest stay flakes; never a streak right at the eye
                boolean streak = storm > 0.05 && far > 3 && s[k + 4] < storm * (ground ? 0.7 : 0.4);
                float roll = (float) (Math.sin(t * beat * 0.6 + phase * 2) * 0.55);
                flakes.add(new Flake((float) rx, (float) ry, (float) rz, roll, streak ? STREAK : layer.shapes[i], layer.size,
                    streak ? (float) (1.2 + 1.3 * storm * (0.5 + column.gust)) : 0,
                    ARGB.colorFromFloat((float) (alpha * (0.7 + 0.3 * s[k + 5])), 0.95f, 0.975f, 1), column.light));
            }
        }
        // the way the flakes are going, for the streaks
        Vector3f motion = new Vector3f((float) vx, (float) (-0.1 * storm - 0.05), (float) vz).normalize();
        drawn = flakes.size();
        if (flakes.isEmpty()) return;
        if (type == null) type = RenderTypes.entityTranslucent(TEXTURE);
        Quaternionf facing = new Quaternionf(pass.camera.orientation);
        // Twice, each half as strong. Before the see-through blocks, writing no depth, so a flake behind stained glass is
        // seen through it; that pass has no lightmap, so it is dimmed by hand. After them, for the flakes in front.
        if (behind == null) behind = RenderTypes.entityShadow(TEXTURE);
        float day = 1 - Math.clamp(level.getSkyDarken() / 11f, 0, 1);
        // a shader pack shades both passes like solid things, dark on its bright sky: there, one self-lit pass
        if (io.github.profetgit.letitsnow.pop.ShaderPack.active()) {
            io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, RenderTypes.entityTranslucentEmissive(TEXTURE), draw(flakes, facing, motion, day, false));
            return;
        }
        pass.collector.submitCustomGeometry(pass.ps, behind, draw(flakes, facing, motion, day, true));
        io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, type, draw(flakes, facing, motion, -1, true));
    }

    /** @param day daylight 0..1 to dim by, or -1 where the lightmap does it. */
    private static net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer draw(java.util.List<Flake> flakes,
            Quaternionf facing, Vector3f motion, float day, boolean half) {
        return (pose, out) -> {
            Quaternionf q = new Quaternionf();
            Vector3f c = new Vector3f(), side = new Vector3f(), along = new Vector3f();
            for (Flake f : flakes) {
                int alpha = ARGB.alpha(f.color);
                int color = ARGB.color(half ? (int) (255 * (1 - Math.sqrt(1 - alpha / 255.0))) : alpha, f.color);
                if (day >= 0) {
                    float lit = 0.25f + 0.75f * Math.max(LightCoordsUtil.block(f.light) / 15f, LightCoordsUtil.sky(f.light) / 15f * day);
                    color = ARGB.color(ARGB.alpha(color), (int) (ARGB.red(color) * lit), (int) (ARGB.green(color) * lit), (int) (ARGB.blue(color) * lit));
                }
                q.set(facing).rotateZ(f.roll);
                float u0 = f.shape / (float) SHAPES, u1 = (f.shape + 1) / (float) SHAPES;
                for (int v = 0; v < 4; v++) {
                    float a = v < 2 ? 1 : -1, b = v == 1 || v == 2 ? 1 : -1;
                    c.set(a, b, 0).mul(f.size).rotate(q);
                    if (f.stretch > 0) {
                        // across the motion as seen from the eye, then drawn out along it
                        side.set(f.x, f.y, f.z).cross(motion);
                        if (side.lengthSquared() > 1e-4f) {
                            side.normalize();
                            along.set(motion).mul(b * f.size * f.stretch);
                            c.set(side).mul(a * f.size).add(along);
                        }
                    }
                    c.add(f.x, f.y, f.z);
                    out.addVertex(pose, c.x, c.y, c.z).setColor(color).setUv(v < 2 ? u1 : u0, v == 1 || v == 2 ? 0 : 1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(f.light).setNormal(pose, 0, 1, 0);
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
