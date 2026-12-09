package io.github.profetgit.letitsnow.snow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Items;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biome;

/**
 * Cows, sheep and horses standing out in snowfall slowly collect snow on their backs, in small square patches that
 * start in the middle and spread outwards, one to three texels thick like vanilla snow layers. Once they have had
 * enough (or the snow stops, or they come in under a roof, get hurt or walk into water) they shake it off: the patches
 * shrink with a shudder and a burst of snow flies off to the sides. Client memory only; drawn on top of the model.
 */
public final class SnowBacks {
    private static final float CELL = 0.125f;
    private static final float TEXEL = 0.75f / 16f;
    private static final int SHAKE = 28;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<Integer, Back> BACKS = new HashMap<>();
    private static RenderType type;

    private SnowBacks() {}

    /** Where the back lies: height above the feet, half width, rear and front edges along the body, in blocks, at full size. */
    private record Shape(float top, float half, float rear, float front) {}

    /** Players carry snow on the hat (part 0) and on the shoulders (part 1). */
    private static Shape shape(Entity e, int part) {
        if (e instanceof net.minecraft.world.entity.player.Player) {
            if (part == 0) return new Shape(1.871f, 0.25f, -0.25f, 0.25f);
            if (part == 1) return new Shape(1.42f, 0.5f, -0.125f, 0.125f);
            return null;
        }
        if (part != 0) return null;
        EntityType<?> t = e.getType();
        if (t == EntityTypes.COW) return new Shape(1.375f, 0.33f, -0.58f, 0.40f);
        // without the wool the back is lower and narrower
        if (t == EntityTypes.SHEEP) return e instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep && sheep.isSheared()
            ? new Shape(1.125f, 0.2f, -0.44f, 0.44f) : new Shape(1.235f, 0.27f, -0.46f, 0.46f);
        if (t == EntityTypes.HORSE) return new Shape(1.44f, 0.27f, -0.78f, 0.34f);
        if (t == EntityTypes.MULE) return new Shape(1.2f, 0.25f, -0.66f, 0.3f);
        if (t == EntityTypes.DONKEY) return new Shape(1.14f, 0.24f, -0.62f, 0.28f);
        return null;
    }

    private static final class Back {
        final Shape shape;
        final int cols, rows;
        /** Per cell: the amount at which it appears, and how many texels thick it ends up. */
        final float[] appear;
        final int[] thick;
        final float[] jitter;
        final float trigger;
        float amount;
        float twistNow;
        int shaking;
        int idle;
        int wait;
        int light = 15728880;
        int seen;

        Back(Entity e, Shape s, int key) {
            this.shape = s;
            cols = Math.max(2, Math.round(s.half * 2 / CELL));
            rows = Math.max(2, Math.round((s.front - s.rear) / CELL));
            appear = new float[cols * rows];
            thick = new int[cols * rows];
            jitter = new float[cols * rows];
            RandomSource r = RandomSource.create(key * 7919L + 17);
            for (int c = 0; c < cols; c++)
                for (int w = 0; w < rows; w++) {
                    // middle first: far from the spine and the ends comes later
                    double across = Math.abs((c + 0.5) / cols - 0.5) * 2, along = Math.abs((w + 0.5) / rows - 0.5) * 2;
                    double far = Math.max(across, along * 0.8);
                    int i = c * rows + w;
                    appear[i] = (float) Math.clamp(far * 0.55 + r.nextDouble() * 0.4, 0, 0.92);
                    thick[i] = 1;
                    jitter[i] = r.nextFloat();
                    // shoulders: only over the arms, never in the middle where the neck is
                    if (s.half >= 0.45f && across < 0.5) {
                        appear[i] = 9;
                        thick[i] = 0;
                    }
                }
            trigger = 0.9f + r.nextFloat() * 0.1f;
            wait = 100 + r.nextInt(300);
        }
    }

    public static void clear() {
        BACKS.clear();
    }

    /** For the test scene: the most snow any animal carries, and how many have shaken it off so far. */
    public static float most() {
        float m = 0;
        for (Back b : BACKS.values()) m = Math.max(m, b.shaking > 0 ? 0 : b.amount);
        return m;
    }

    public static int shaken;
    private static final Map<Object, Float> TWIST = new java.util.WeakHashMap<>();

    /** The render state of an animal being drawn gets its shudder (degrees of twist) from the entity. */
    public static void note(Entity e, Object state, float partial) {
        Back b = BACKS.get(e.getId() * 2);
        if (b == null || b.shaking <= 0) {
            TWIST.remove(state);
            return;
        }
        b.twistNow = twist(b, partial);
        TWIST.put(state, b.twistNow);
    }

    public static float twistOf(Object state) {
        Float t = TWIST.get(state);
        return t == null ? 0 : t;
    }

    private static float twist(Back b, float partial) {
        float t = SHAKE - (b.shaking - partial);
        float x = Math.clamp(t / SHAKE, 0, 1);
        // eases in over the first few ticks and out over the last, at a slow enough beat to read as a body swing
        float in = Math.clamp(t / 4f, 0, 1), out = 1 - x;
        float env = in * in * (3 - 2 * in) * out * out * (3 - 2 * out);
        return Mth.sin(t * 1.15f) * 8f * Math.min(1, env * 2.2f);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        Config c = Config.get();
        if (level == null || mc.player == null || !c.enabled || !c.snowBacks) {
            BACKS.clear();
            return;
        }
        double fill = Math.max(100, Tune.get(Tune.BACKS_FILL));
        int stamp = (int) (level.getGameTime() & 0x3fffffff);
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity l) || !e.isAlive() || e.distanceToSqr(mc.player) > 48 * 48) continue;
            for (int part = 0; part < 2; part++) {
            Shape s = shape(e, part);
            if (s == null) continue;
            int key = e.getId() * 2 + part;
            Back b = BACKS.get(key);
            if (b == null || !b.shape.equals(s)) BACKS.put(key, b = new Back(e, s, key));
            b.seen = stamp;
            if (b.shaking > 0) {
                if (--b.shaking == 0) b.amount = 0;
                continue;
            }
            BlockPos head = BlockPos.containing(e.getX(), e.getBoundingBox().maxY, e.getZ());
            b.light = io.github.profetgit.letitsnow.fx.Light.at(level, head);
            boolean open = level.canSeeSky(head) && !e.isInWater() && !l.isPassenger() && !e.isVehicle();
            boolean snowing = open && level.getRainLevel(1) > 0.2f && level.getPrecipitationAt(head) == Biome.Precipitation.SNOW;
            if (snowing) {
                b.amount = Math.min(1, b.amount + (float) (level.getRainLevel(1) / fill));
                b.idle = 0;
            } else if (b.amount > 0.12f) b.idle++;
            boolean wet = e.isInWater() || e.isVehicle();
            boolean startled = l.hurtTime > 0;
            boolean player = e instanceof net.minecraft.world.entity.player.Player;
            Back sib = player ? BACKS.get(key ^ 1) : null;
            boolean together = sib != null && sib.shaking > 0 && sib.shaking < SHAKE;
            boolean run = player && (e.isSprinting() || !e.onGround() && e.getDeltaMovement().y > 0.2 && !e.isInWater());
            if (b.amount >= b.trigger || b.amount > 0.12f && (b.idle > b.wait || wet || startled || run || together)) shake(level, e, b);
            }
        }
        for (Iterator<Back> it = BACKS.values().iterator(); it.hasNext(); ) {
            Back b = it.next();
            if (b.seen != stamp) it.remove();
        }
    }

    private static void shake(ClientLevel level, Entity e, Back b) {
        b.shaking = SHAKE;
        b.idle = 0;
        shaken++;
        float scale = scale(e);
        float yaw = ((LivingEntity) e).yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), sx = Mth.cos(yaw), sz = Mth.sin(yaw);
        int n = 8 + (int) (14 * b.amount);
        for (int i = 0; i < n; i++) {
            double across = (RANDOM.nextDouble() * 2 - 1) * b.shape.half * scale;
            double along = (b.shape.rear + RANDOM.nextDouble() * (b.shape.front - b.shape.rear)) * scale;
            double x = e.getX() + sx * across + fx * along, z = e.getZ() + sz * across + fz * along;
            double y = e.getY() + b.shape.top * scale + 0.04;
            // thrown out to the sides, a little up
            double out = Math.signum(across == 0 ? 1 : across) * (0.04 + RANDOM.nextDouble() * 0.1);
            double vx = sx * out + (RANDOM.nextDouble() - 0.5) * 0.03, vz = sz * out + (RANDOM.nextDouble() - 0.5) * 0.03;
            double vy = 0.04 + RANDOM.nextDouble() * 0.1;
            level.addParticle(i % 3 == 0 ? new ItemParticleOption(ParticleTypes.ITEM, Items.SNOWBALL) : ParticleTypes.SNOWFLAKE, x, y, z, vx, vy, vz);
        }
        level.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.SNOW.breakSound().orElseThrow().value(), SoundSource.NEUTRAL, 0.35f, 1.5f, false);
    }

    private static float scale(Entity e) {
        return e instanceof LivingEntity l ? l.getAgeScale() * l.getScale() : 1;
    }

    private static RenderType type() {
        if (type == null) type = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/snow.png"));
        return type;
    }

    public static void submit(RenderPass pass) {
        Minecraft mc = Minecraft.getInstance();
        if (BACKS.isEmpty() || mc.level == null || !Config.get().enabled || !Config.get().snowBacks) return;
        float partial = (float) Math.clamp(Clock.now() - Clock.ticks(), 0, 1);
        List<Object[]> draw = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.player.Player p && (p.isSpectator() || p.isInvisible() || p.getPose() != net.minecraft.world.entity.Pose.STANDING
                || e == mc.player && mc.options.getCameraType().isFirstPerson())) continue;
            double dx = e.getX() - pass.cam.x, dz = e.getZ() - pass.cam.z;
            if (dx * dx + dz * dz > 64 * 64) continue;
            for (int part = 0; part < 2; part++) {
                Back b = BACKS.get(e.getId() * 2 + part);
                if (b == null || b.amount <= 0.02f || !e.isAlive() || e.isVehicle()) continue;
                draw.add(new Object[] {e, b});
            }
        }
        if (draw.isEmpty()) return;
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        pass.collector.submitCustomGeometry(pass.ps, type(), (pose, buffer) -> {
            for (Object[] o : draw) paint(pose, buffer, (Entity) o[0], (Back) o[1], partial, cx, cy, cz);
        });
    }

    /** A hat patch turns and nods with the head: yaw against the body and pitch, around the neck. */
    private static boolean headOn, armsOn;
    private static float armL, armR, armPivot;
    private static float hSin, hCos, pSin, pCos, pivot;

    private static void paint(PoseStack.Pose pose, VertexConsumer buffer, Entity e, Back b, float partial, double cx, double cy, double cz) {
        float scale = scale(e);
        Shape s = b.shape;
        float yaw = (Mth.rotLerp(partial, ((LivingEntity) e).yBodyRotO, ((LivingEntity) e).yBodyRot) + (b.shaking > 0 ? b.twistNow : 0)) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        double px = Mth.lerp(partial, e.xOld, e.getX()) - cx, py = Mth.lerp(partial, e.yOld, e.getY()) - cy,
            pz = Mth.lerp(partial, e.zOld, e.getZ()) - cz;
        headOn = e instanceof net.minecraft.world.entity.player.Player && s.top > 1.6f;
        if (headOn) {
            LivingEntity le = (LivingEntity) e;
            float d = Mth.wrapDegrees(Mth.rotLerp(partial, le.yHeadRotO, le.yHeadRot) - Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot)) * Mth.DEG_TO_RAD;
            float p = Mth.lerp(partial, le.xRotO, le.getXRot()) * Mth.DEG_TO_RAD;
            hSin = Mth.sin(d); hCos = Mth.cos(d); pSin = Mth.sin(p); pCos = Mth.cos(p);
            pivot = 1.42f * scale;
        }
        armsOn = e instanceof net.minecraft.world.entity.player.Player && s.half >= 0.45f;
        if (armsOn) {
            LivingEntity le = (LivingEntity) e;
            float pos = le.walkAnimation.position(partial) * 0.6662f, spd = le.walkAnimation.speed(partial);
            armL = Mth.cos(pos) * spd;
            armR = Mth.cos(pos + Mth.PI) * spd;
            armPivot = 1.29f * scale;
        }
        float fall = b.shaking > 0 ? 1 - (b.shaking - partial) / SHAKE : 0;
        float amount = b.amount;
        float[] heights = new float[b.cols * b.rows];
        for (int i = 0; i < heights.length; i++) {
            float grown = Math.min(b.thick[i], (amount - b.appear[i]) * 7);
            if (grown <= 0) continue;
            float h = grown * TEXEL;
            // shaking: every patch trembles, then the thicker ones go last
            if (b.shaking > 0) h *= Math.max(0, 1 - Math.max(0, fall - 0.25f) * (1.4 + 0.8 * b.jitter[i]));
            heights[i] = h;
        }
                for (int c = 0; c < b.cols; c++)
            for (int w = 0; w < b.rows; w++) {
                int i = c * b.rows + w;
                float h = heights[i];
                if (h <= 0.001f) continue;
                float x0 = (-s.half + c * (2 * s.half / b.cols)) * scale;
                float x1 = x0 + 2 * s.half / b.cols * scale;
                float z0 = (s.rear + w * ((s.front - s.rear) / b.rows)) * scale, z1 = z0 + (s.front - s.rear) / b.rows * scale;
                float y0 = s.top * scale - 0.01f, y1 = y0 + h * scale + 0.01f;
                float hl = c > 0 ? heights[i - b.rows] * scale + y0 : y0, hr = c < b.cols - 1 ? heights[i + b.rows] * scale + y0 : y0;
                float hb = w > 0 ? heights[i - 1] * scale + y0 : y0, hf = w < b.rows - 1 ? heights[i + 1] * scale + y0 : y0;
                top(pose, buffer, b.light, px, py, pz, sin, cos, x0, x1, z0, z1, y1);
                if (hl < y1) wall(pose, buffer, b.light, px, py, pz, sin, cos, x0, z0, x0, z1, Math.max(y0, hl), y1, -1, 0);
                if (hr < y1) wall(pose, buffer, b.light, px, py, pz, sin, cos, x1, z1, x1, z0, Math.max(y0, hr), y1, 1, 0);
                if (hb < y1) wall(pose, buffer, b.light, px, py, pz, sin, cos, x1, z0, x0, z0, Math.max(y0, hb), y1, 0, -1);
                if (hf < y1) wall(pose, buffer, b.light, px, py, pz, sin, cos, x0, z1, x1, z1, Math.max(y0, hf), y1, 0, 1);
            }
    }

    /** Body frame to world: x across the back, z along it towards the head. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, double px, double py, double pz, float sin, float cos,
                               float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        if (armsOn) {
            float th = x > 0 ? armL : armR, sn = Mth.sin(th), cs = Mth.cos(th);
            float h = y - armPivot;
            float z2 = h * sn + z * cs;
            y = armPivot + h * cs - z * sn;
            z = z2;
            float nz2 = ny * sn + nz * cs;
            ny = ny * cs - nz * sn;
            nz = nz2;
        }
        if (headOn) {
            float yy = y - pivot;
            float z1 = z * pCos + yy * pSin, y1 = yy * pCos - z * pSin;
            float x2 = x * hCos - z1 * hSin, z2 = x * hSin + z1 * hCos;
            float nz1 = nz * pCos + ny * pSin, ny1 = ny * pCos - nz * pSin;
            float nx2 = nx * hCos - nz1 * hSin, nz2 = nx * hSin + nz1 * hCos;
            x = x2; z = z2; y = y1 + pivot; nx = nx2; ny = ny1; nz = nz2;
        }
        double wx = px + cos * x - sin * z, wz = pz + sin * x + cos * z;
        float nwx = cos * nx - sin * nz, nwz = sin * nx + cos * nz;
        buffer.addVertex(pose, (float) wx, (float) (py + y), (float) wz).setColor(-1).setUv(0.5f, 0.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nwx, ny, nwz);
    }

    private static void top(PoseStack.Pose pose, VertexConsumer buffer, int light, double px, double py, double pz, float sin, float cos,
                            float x0, float x1, float z0, float z1, float y) {
        vertex(pose, buffer, light, px, py, pz, sin, cos, x0, y, z0, 0, 0, 0, 1, 0);
        vertex(pose, buffer, light, px, py, pz, sin, cos, x0, y, z1, 0, 1, 0, 1, 0);
        vertex(pose, buffer, light, px, py, pz, sin, cos, x1, y, z1, 1, 1, 0, 1, 0);
        vertex(pose, buffer, light, px, py, pz, sin, cos, x1, y, z0, 1, 0, 0, 1, 0);
    }

    private static void wall(PoseStack.Pose pose, VertexConsumer buffer, int light, double px, double py, double pz, float sin, float cos,
                             float ax, float az, float bx, float bz, float low, float high, float nx, float nz) {
        float v1 = 1 - (high - low) * 16 % 1;
        vertex(pose, buffer, light, px, py, pz, sin, cos, ax, high, az, 0, 0, nx, 0, nz);
        vertex(pose, buffer, light, px, py, pz, sin, cos, ax, low, az, 0, v1, nx, 0, nz);
        vertex(pose, buffer, light, px, py, pz, sin, cos, bx, low, bz, 1, v1, nx, 0, nz);
        vertex(pose, buffer, light, px, py, pz, sin, cos, bx, high, bz, 1, 0, nx, 0, nz);
    }
}
