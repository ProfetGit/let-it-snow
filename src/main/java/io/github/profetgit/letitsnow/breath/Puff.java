package io.github.profetgit.letitsnow.breath;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.pop.ShaderPack;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.selftest.SelfTest;
import io.github.profetgit.letitsnow.wind.Wind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.LightLayer;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One cloud of breath: a vanilla particle, so water, glass and shader packs treat it like any other. Once out of the
 * mouth it belongs to the air: its push dies by drag, then it rises and drifts with the wind. It fades by losing texels
 * over its frames; the pixels keep one size, the cloud grows inside its frame. Alpha only changes to keep the player's
 * view clear (right at the camera, or your own breath at the crosshair).
 */
public final class Puff extends SingleQuadParticle {
    private static final int SIZE = 12;
    private static final int SHAPES = 3;
    /** Per frame: how far the clumps sit from the middle and how big each is, in texels. */
    private static final double[] SPREAD = {0.6, 1.1, 1.5, 1.9, 2.2, 2.4};
    private static final double[] RADIUS = {2.5, 2.8, 3.0, 3.0, 2.8, 2.5};
    /** Share of the life at which each frame ends. */
    private static final float[] ENDS = {0.08f, 0.22f, 0.45f, 0.66f, 0.84f, 1};
    private static final int FRAMES = ENDS.length;
    private static Layer layer;
    private static final RandomSource RANDOM = RandomSource.create();
    /** Living puffs, kept only for the test scenes. */
    public static final List<Puff> LIVE = new ArrayList<>();

    private double vx, vy, vz;
    private final double rise;
    private final boolean windy;
    private final float solid;
    public final boolean own;
    private int frame;
    private boolean misted;
    private final boolean mirrored = RANDOM.nextBoolean();
    private final int shape = RANDOM.nextInt(SHAPES);

    private Puff(ClientLevel level, Vec3 at, TextureAtlasSprite unused, Vec3 push, double rise, boolean windy, float size,
                 float alpha, int life, boolean own) {
        super(level, at.x, at.y, at.z, unused);
        vx = push.x;
        vy = push.y;
        vz = push.z;
        this.rise = rise;
        this.windy = windy;
        this.quadSize = size;
        this.alpha = solid = alpha;
        this.lifetime = life;
        this.own = own;
        this.hasPhysics = false;
        setColor(0.93f, 0.96f, 1);
    }

    /** {@code push}: velocity at the mouth; {@code rise}: blocks a tick it ends up climbing; {@code size}: half the quad. */
    public static Puff add(ClientLevel level, Vec3 at, Vec3 push, double rise, boolean windy, float size, float alpha, int life, boolean own) {
        Minecraft mc = Minecraft.getInstance();
        if (layer == null || !layer.textureAtlasLocation().getPath().equals("breath4")) layer = layer();
        TextureAtlasSprite any = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES)
            .getSprite(Identifier.withDefaultNamespace("generic_5"));
        Puff p = new Puff(level, at, any, push, rise, windy, size, alpha, life, own);
        if (SelfTest.active()) {
            LIVE.removeIf(o -> !o.isAlive() || o.level != level);
            LIVE.add(p);
        }
        mc.particleEngine.add(p);
        return p;
    }

    public Vec3 where() {
        return new Vec3(x, y, z);
    }

    public int age() {
        return age;
    }

    /** Half the width of the quad, in blocks. */
    public float size() {
        return quadSize;
    }

    /** Blocks moved over the ground last tick. */
    public double speed() {
        return Math.hypot(x - xo, z - zo);
    }

    /** Drawn in code: without Fabric API the mod's own asset files are not loaded. */
    private static Layer layer() {
        Identifier id = Identifier.fromNamespaceAndPath(LetItSnow.ID, "breath4");
        NativeImage image = new NativeImage(SIZE * FRAMES, SIZE * SHAPES, true);
        // share of each clump's radius that is solid body; the rest is the thinner rim
        double[] core = {0.85, 0.82, 0.7, 0.5, 0.25, 0};
        for (int s = 0; s < SHAPES; s++) {
            RandomSource r = RandomSource.create(41 + s * 97);
            int clumps = 5;
            double[][] c = new double[clumps][];
            for (int i = 0; i < clumps; i++)
                c[i] = new double[] {(i + 0.3 * r.nextDouble()) * Math.PI * 2 / clumps, 0.55 + 0.6 * r.nextDouble(), 0.75 + 0.4 * r.nextDouble()};
            double[][] ragged = new double[SIZE][SIZE];
            for (double[] row : ragged) for (int i = 0; i < SIZE; i++) row[i] = (r.nextDouble() - 0.5) * 0.45;
            for (int f = 0; f < FRAMES; f++) {
                int[][] g = new int[SIZE][SIZE];
                for (int y = 0; y < SIZE; y++)
                    for (int x = 0; x < SIZE; x++)
                        for (double[] k : c) {
                            double cx = SIZE / 2.0 + Math.cos(k[0]) * k[1] * SPREAD[f];
                            double cy = SIZE / 2.0 + Math.sin(k[0]) * k[1] * SPREAD[f] * 0.8;
                            double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy) + ragged[y][x];
                            double radius = RADIUS[f] * k[2];
                            if (d < radius) g[y][x] = Math.max(g[y][x], d < radius * core[f] ? 2 : 1);
                        }
                for (int y = 0; y < SIZE; y++)
                    for (int x = 0; x < SIZE; x++) {
                        boolean edge = x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1;
                        // a texel with no neighbour reads as a dot, not as a wisp
                        boolean alone = !edge && g[y - 1][x] == 0 && g[y + 1][x] == 0 && g[y][x - 1] == 0 && g[y][x + 1] == 0;
                        int v = edge || alone ? 0 : g[y][x];
                        // the last frames lose scattered rim texels, so the cloud thins as a whole instead of splitting
                        double thin = f == FRAMES - 1 ? 0.5 : f == FRAMES - 2 ? 0.2 : 0;
                        if (v == 1 && ragged[y][x] / 0.45 + 0.5 < thin) v = 0;
                        image.setPixel(f * SIZE + x, s * SIZE + y, v == 2 ? 0xFFFFFFFF : v == 1 ? 0x80FFFFFF : 0x00FFFFFF);
                    }
            }
        }
        io.github.profetgit.letitsnow.fx.Texels.register(id, image);
        return new Layer(true, id, SingleQuadParticle.Layer.TRANSLUCENT.pipelineProvider());
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) {
            remove();
            return;
        }
        double drag = Math.clamp(Tune.get(Tune.BREATH_DRAG), 0.02, 0.9);
        double ax = 0, az = 0;
        if (windy) {
            double t = Wind.time(level, 0);
            double push = Wind.gust(t, x, z) * Wind.weather(level, 1) * Tune.get(Tune.BREATH_WIND);
            ax = Math.cos(Wind.direction(t)) * push;
            az = Math.sin(Wind.direction(t)) * push;
        }
        // warm air only starts to climb once the push is spent
        double climb = rise * Math.min(1, age / 14.0);
        vx = ax + (vx - ax) * (1 - drag) + (RANDOM.nextDouble() - 0.5) * 0.002;
        vy = climb + (vy - climb) * (1 - drag) + (RANDOM.nextDouble() - 0.5) * 0.0012;
        vz = az + (vz - az) * (1 - drag) + (RANDOM.nextDouble() - 0.5) * 0.002;
        double reach = quadSize * 0.3;
        if (blocked(x + vx + Math.signum(vx) * reach, y, z)) {
            if (!misted && Math.abs(vx) > 0.0015) misted = Fog.touch(level, true, vx > 0, x + vx + Math.signum(vx) * reach, y, z, quadSize, solid);
            vx = 0;
        } else x += vx;
        if (blocked(x, y + vy + Math.signum(vy) * reach, z)) vy = 0;
        else y += vy;
        if (blocked(x, y, z + vz + Math.signum(vz) * reach)) {
            if (!misted && Math.abs(vz) > 0.0015) misted = Fog.touch(level, false, vz > 0, x, y, z + vz + Math.signum(vz) * reach, quadSize, solid);
            vz = 0;
        } else z += vz;
        setPos(x, y, z);
        while (frame < FRAMES - 1 && age >= ENDS[frame] * lifetime) frame++;
    }

    private boolean blocked(double px, double py, double pz) {
        BlockPos pos = BlockPos.containing(px, py, pz);
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) return false;
        for (AABB box : shape.toAabbs())
            if (box.contains(px - pos.getX(), py - pos.getY(), pz - pos.getZ())) return true;
        return false;
    }

//? if >=26.1 {
    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partial) {
        if (show(camera, partial)) super.extract(state, camera, partial);
    }
//?} else {
/*    @Override
    protected void draw(RenderPass pass, Camera camera, float partial) {
        if (show(camera, partial)) super.draw(pass, camera, partial);
    }
*///?}

    /** False when there is nothing left for the game to draw. */
    private boolean show(Camera camera, float partial) {
        alpha = solid * clearance(camera, partial);
        if (alpha <= 0.02f) return false;
        if (!ShaderPack.active()) return true;
        SHADED.add(new Seen(Mth.lerp(partial, xo, x), Mth.lerp(partial, yo, y), Mth.lerp(partial, zo, z),
            new Quaternionf(camera.rotation()), getQuadSize(partial), getU0(), getU1(), getV0(), getV1(), alpha, daylight()));
        return false;
    }

    /** As bright as the air around it: the see-through draw under shader packs does no lighting of its own. */
    private float daylight() {
        BlockPos at = BlockPos.containing(x, y, z);
        int sky = level.getBrightness(LightLayer.SKY, at) - level.getSkyDarken();
        int light = Math.max(sky, level.getBrightness(LightLayer.BLOCK, at));
        return 0.12f + 0.74f * Math.max(0, light) / 15f;
    }

    private record Seen(double x, double y, double z, Quaternionf facing, float size, float u0, float u1, float v0, float v1,
                        float alpha, float shade) {}

    private static final List<Seen> SHADED = new ArrayList<>();
    private static RenderType glow;
    private static Identifier glowOf;

    /**
     * Under a shader pack the particle program shades breath like a solid face, which turns it grey. It is drawn here
     * instead, through the see-through glowing type that packs leave unlit.
     */
    public static void submit(RenderPass pass) {
        if (SHADED.isEmpty() || pass.camera == null) return;
        List<Seen> seen = List.copyOf(SHADED);
        SHADED.clear();
        Identifier texture = layer.textureAtlasLocation();
        if (!texture.equals(glowOf)) glow = RenderTypes.entityTranslucentEmissive(glowOf = texture);
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, glow, (pose, buffer) -> {
            Vector3f c = new Vector3f();
            for (Seen s : seen) {
                int argb = ARGB.colorFromFloat(s.alpha, 0.93f * s.shade, 0.96f * s.shade, s.shade);
                for (int v = 0; v < 4; v++) {
                    c.set(v < 2 ? 1 : -1, v == 1 || v == 2 ? 1 : -1, 0).rotate(s.facing).mul(s.size)
                        .add((float) (s.x - cx), (float) (s.y - cy), (float) (s.z - cz));
                    buffer.addVertex(pose, c.x, c.y, c.z).setColor(argb)
                        .setUv(v < 2 ? s.u1 : s.u0, v == 1 || v == 2 ? s.v0 : s.v1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose, 0, 1, 0);
                }
            }
        });
    }

    /** 1 in the open; less right in the camera's face, and your own breath thins where you aim. */
    private float clearance(Camera camera, float partial) {
        Vec3 eye = camera.position();
        double dx = Mth.lerp(partial, xo, x) - eye.x, dy = Mth.lerp(partial, yo, y) - eye.y, dz = Mth.lerp(partial, zo, z) - eye.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double clear = smooth((d - 0.08) / 0.22);
        if (own && !camera.isDetached() && d > 1e-3) {
            Vector3fc f = camera.forwardVector();
            double off = Math.toDegrees(Math.acos(Math.clamp((dx * f.x() + dy * f.y() + dz * f.z()) / d, -1, 1)))
                - Math.toDegrees(Math.atan(quadSize * 0.6 / d));
            double least = Tune.get(Tune.BREATH_CLEAR);
            clear *= least + (1 - least) * smooth((off - 2) / 14);
        }
        return (float) clear;
    }

    private static double smooth(double v) {
        v = Math.clamp(v, 0, 1);
        return v * v * (3 - 2 * v);
    }

    @Override
    protected float getU0() {
        return (frame + (mirrored ? 1 : 0)) / (float) FRAMES;
    }

    @Override
    protected float getU1() {
        return (frame + (mirrored ? 0 : 1)) / (float) FRAMES;
    }

    @Override
    protected float getV0() {
        return shape / (float) SHAPES;
    }

    @Override
    protected float getV1() {
        return (shape + 1) / (float) SHAPES;
    }

    @Override
    protected Layer getLayer() {
        return layer;
    }
}
