package io.github.profetgit.letitsnow.snow;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.pop.ShaderPack;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=26.1 {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?} else {
/*import io.github.profetgit.letitsnow.legacy.LivingEntityRenderState;
import io.github.profetgit.letitsnow.mixin.AgeableListModelAccessor;
import java.util.Arrays;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HierarchicalModel;
*///?}
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A thrown snowball leaves a splat of snow where it hit: texels on the block's own 16-per-block grid, or on the very
 * face of the animal's or player's model, so it moves with the body. It sits a while, then slides down and drops off.
 * Client memory only; every client with the mod sees the splats of anyone's snowballs.
 */
public final class Splats {
    private static final int MOST = 64;
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LetItSnow.ID, "textures/entity/splat.png");
    private static final RandomSource RANDOM = RandomSource.create();
    private static RenderType type;

    /** A splat picture: square, side in texels, and per texel 0 empty, 1 flat, 2 the lump standing proud. */
    private record Art(int u, int v, int side, byte[] cells) {}

    private static Art[] wide, small;

    /** One drawn texel of a splat on a block: where it is in the picture, and the surface point under it. */
    private record Cell(int i, int j, double x, double y, double z, long block) {}

    private static final class Splat {
        Direction face;
        Vec3 at;
        Art art;
        boolean mirror;
        long born;
        int slid;
        int light;
        final List<Cell> cells = new ArrayList<>();
        final Map<Long, BlockState> under = new HashMap<>();
    }

    private static final class Body {
        int entity;
        /** Until the entity is next drawn: the ball's path, relative to the entity. */
        Vec3 from, dir;
        ModelPart part;
        int cube;
        /** Face of the cube: its axis (0..2), which end, and the two axes spanning it with their signs. */
        int axis, side, ua, va, us, vs;
        float cu, cv;
        Art art;
        int pick;
        boolean mirror;
        long born;
    }

    private static final List<Splat> WORLD = new ArrayList<>();
    private static final List<Body> BODIES = new ArrayList<>();
    private static final Map<Integer, Vec3[]> PATHS = new HashMap<>();
    private static final Map<LivingEntityRenderState, LivingEntity> DRAWN = new java.util.WeakHashMap<>();

    private Splats() {}

    public static void clear() {
        WORLD.clear();
        BODIES.clear();
        PATHS.clear();
    }

    /** For the test scene. */
    public static int onBlocks() {
        return WORLD.size();
    }

    public static int onBodies() {
        int n = 0;
        for (Body b : BODIES) if (b.part != null) n++;
        return n;
    }

    private static boolean on() {
        Config c = Config.get();
        return c.enabled && c.snowballSplats;
    }

    private static boolean art() {
        if (wide != null) return true;
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(TEXTURE); NativeImage image = NativeImage.read(in)) {
            wide = new Art[3];
            small = new Art[3];
            for (int i = 0; i < 3; i++) {
                wide[i] = read(image, i * 12, 0, 12);
                small[i] = read(image, i * 8, 12, 8);
            }
            return true;
        } catch (Exception e) {
            LetItSnow.LOG.warn("Let it snow!: no splat picture ({})", e.toString());
            return false;
        }
    }

    private static Art read(NativeImage image, int u, int v, int side) {
        byte[] cells = new byte[side * side];
        for (int j = 0; j < side; j++)
            for (int i = 0; i < side; i++) {
                int argb = image.getPixel(u + i, v + j);
                cells[j * side + i] = (byte) (argb >>> 24 < 128 ? 0 : argb >>> 24 == 255 ? 2 : 1);
            }
        return new Art(u, v, side, cells);
    }

    // ---- hits

    /** The game has just told this client that the snowball broke. */
    public static void hit(Snowball ball) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || ball.level() != level || !on() || !art()) return;
        Vec3[] path = PATHS.remove(ball.getId());
        Vec3 now = ball.position(), motion = ball.getDeltaMovement();
        Vec3 before = path == null ? now : path[0];
        if (path != null && motion.lengthSqr() < 0.01) motion = path[1];
        if (motion.lengthSqr() < 1e-4) return;
        Vec3 from = before.subtract(motion), to = now.add(motion.scale(3));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ball));
        double best = block.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : block.getLocation().distanceToSqr(from);
        LivingEntity struck = null;
        Vec3 point = null;
        Entity owner = ball.getOwner();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1))) {
            if (e == owner || !e.isAlive() || e.isSpectator() || e == Minecraft.getInstance().player && ball.tickCount < 4) continue;
            AABB box = e.getBoundingBox().inflate(0.35);
            Vec3 p = box.contains(from) ? from : box.clip(from, to).orElse(null);
            if (p != null && p.distanceToSqr(from) < best) {
                best = p.distanceToSqr(from);
                struck = e;
                point = p;
            }
        }
        Vec3 where;
        if (struck != null) {
            where = point;
            onBody(struck, from.subtract(struck.position()), motion.normalize(), level);
        } else if (block.getType() != HitResult.Type.MISS) {
            where = block.getLocation();
            onBlock(level, block);
        } else return;
        level.playLocalSound(where.x, where.y, where.z, SoundEvents.SNOW.breakSound().orElseThrow().value(), SoundSource.NEUTRAL,
            0.6f, 1.2f + RANDOM.nextFloat() * 0.2f, false);
    }

    private static void onBody(LivingEntity e, Vec3 from, Vec3 dir, ClientLevel level) {
        Body b = new Body();
        b.entity = e.getId();
        b.from = from;
        b.dir = dir;
        b.pick = RANDOM.nextInt(3);
        b.mirror = RANDOM.nextBoolean();
        b.born = level.getGameTime();
        BODIES.add(b);
        while (BODIES.size() > MOST) BODIES.remove(0);
    }

    private static void onBlock(ClientLevel level, BlockHitResult hit) {
        Splat s = new Splat();
        s.face = hit.getDirection();
        s.at = hit.getLocation();
        s.art = wide[RANDOM.nextInt(3)];
        s.mirror = RANDOM.nextBoolean();
        s.born = level.getGameTime();
        lay(level, s);
        if (s.cells.isEmpty()) return;
        WORLD.add(s);
        while (WORLD.size() > MOST) WORLD.remove(0);
    }

    /** The two directions of the picture on a face: across, and down the picture (down the wall on a wall). */
    private static Direction across(Direction face) {
        return face.getAxis().isVertical() ? Direction.EAST : face.getCounterClockWise();
    }

    private static Direction down(Direction face) {
        return face.getAxis().isVertical() ? Direction.SOUTH : Direction.DOWN;
    }

    /** Puts every texel of the picture on whatever surface is there: a pane, a fence post and a stair each take theirs. */
    private static void lay(ClientLevel level, Splat s) {
        s.cells.clear();
        s.under.clear();
        Direction face = s.face, u = across(face), v = down(face);
        int side = s.art.side;
        // the picture's corner on the world's texel grid
        double cx = Math.floor(s.at.x * 16) / 16, cy = Math.floor(s.at.y * 16) / 16, cz = Math.floor(s.at.z * 16) / 16;
        for (int j = 0; j < side; j++)
            for (int i = 0; i < side; i++) {
                if (s.art.cells[j * side + (s.mirror ? side - 1 - i : i)] == 0) continue;
                double du = (i - side / 2 + 0.5) / 16, dv = (j - side / 2 + s.slid + 0.5) / 16;
                double x = cx + u.getStepX() * du + v.getStepX() * dv, y = cy + u.getStepY() * du + v.getStepY() * dv,
                    z = cz + u.getStepZ() * du + v.getStepZ() * dv;
                // along the face's own axis start from the impact; the texel grid is for the other two
                if (face.getAxis() == Direction.Axis.X) x = s.at.x;
                else if (face.getAxis() == Direction.Axis.Y) y = s.at.y;
                else z = s.at.z;
                Cell cell = surface(level, s, i, j, new Vec3(x, y, z));
                if (cell != null) s.cells.add(cell);
            }
        Vec3 front = s.at.add(s.face.getStepX() * 0.5, s.face.getStepY() * 0.5, s.face.getStepZ() * 0.5);
        s.light = io.github.profetgit.letitsnow.fx.Light.at(level, BlockPos.containing(front));
    }

    private static Cell surface(ClientLevel level, Splat s, int i, int j, Vec3 p) {
        Vec3 n = new Vec3(s.face.getStepX(), s.face.getStepY(), s.face.getStepZ());
        Vec3 from = p.add(n.scale(0.3)), to = p.subtract(n.scale(0.35));
        Cell best = null;
        double near = Double.MAX_VALUE;
        for (double back : new double[] {-0.2, 0.01, 0.3}) {
            BlockPos pos = BlockPos.containing(p.subtract(n.scale(back)));
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) continue;
            VoxelShape shape = state.getShape(level, pos);
            BlockHitResult h = shape.isEmpty() ? null : shape.clip(from, to, pos);
            if (h == null || h.isInside() || h.getDirection() != s.face || h.getLocation().distanceToSqr(from) >= near) continue;
            near = h.getLocation().distanceToSqr(from);
            Vec3 at = h.getLocation();
            best = new Cell(i, j, at.x, at.y, at.z, pos.asLong());
        }
        if (best != null) s.under.put(best.block, level.getBlockState(BlockPos.of(best.block)));
        return best;
    }

    // ---- time

    private static int hold() {
        return (int) Math.max(1, Tune.get(Tune.SPLAT_HOLD));
    }

    private static int slide() {
        return (int) Math.max(1, Tune.get(Tune.SPLAT_SLIDE));
    }

    /** 0 while it sits, up to 1 when it is all gone. */
    private static float gone(long born) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 1 : Math.clamp((float) (level.getGameTime() - born - hold()) / slide(), 0, 1);
    }

    /**
     * Whether this texel has dropped off by now. The splat slides as one piece; late on, lumps of 2 x 2 texels break off,
     * the lowest first, until the last of it crumbles.
     */
    private static boolean dropped(int i, int j, int side, float gone) {
        if (gone <= 0) return false;
        float own = (((i / 2) * 73856093 ^ (j / 2) * 19349663) >>> 3 & 255) / 255f;
        return gone > 0.55f + 0.3f * (1 - (float) (j / 2 * 2) / side) + 0.15f * own;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        if (!on()) {
            clear();
            return;
        }
        java.util.Set<Integer> flying = new java.util.HashSet<>();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof Snowball)) continue;
            flying.add(e.getId());
            Vec3[] path = PATHS.get(e.getId());
            Vec3 motion = e.getDeltaMovement();
            if (path == null) PATHS.put(e.getId(), new Vec3[] {e.position(), motion, e.position()});
            else {
                // two ticks of history: the ball may already stand at the wall when the news arrives
                path[0] = path[2];
                path[2] = e.position();
                if (motion.lengthSqr() > 0.01) path[1] = motion;
            }
        }
        PATHS.keySet().retainAll(flying);
        long now = level.getGameTime();
        int end = hold() + slide();
        for (Iterator<Splat> it = WORLD.iterator(); it.hasNext(); ) {
            Splat s = it.next();
            long age = now - s.born;
            boolean wall = !s.face.getAxis().isVertical();
            // from a ceiling it drops off sooner
            if (age >= (s.face == Direction.DOWN ? hold() / 2 : end)) {
                if (s.face == Direction.DOWN) for (Cell c : s.cells) if (RANDOM.nextInt(4) == 0) flake(level, s, c);
                it.remove();
                continue;
            }
            int slid = wall ? (int) (Math.pow(gone(s.born), 1.5) * 12) : 0;
            boolean changed = slid != s.slid;
            if (!changed && age % 5 == 0)
                for (Map.Entry<Long, BlockState> e : s.under.entrySet()) changed |= level.getBlockState(BlockPos.of(e.getKey())) != e.getValue();
            if (changed) {
                s.slid = slid;
                lay(level, s);
                if (s.cells.isEmpty()) {
                    it.remove();
                    continue;
                }
            }
            if (age > hold() && RANDOM.nextInt(12) == 0) flake(level, s, s.cells.get(RANDOM.nextInt(s.cells.size())));
        }
        for (Iterator<Body> it = BODIES.iterator(); it.hasNext(); ) {
            Body b = it.next();
            Entity e = level.getEntity(b.entity);
            // one never drawn (behind the camera the whole time) has no place on the model to keep
            if (e == null || !e.isAlive() || now - b.born >= end || b.part == null && now - b.born > 10 || e.isInWater()) it.remove();
        }
    }

    private static void flake(ClientLevel level, Splat s, Cell c) {
        double out = 0.2;
        level.addParticle(ParticleTypes.SNOWFLAKE, c.x + s.face.getStepX() * out, c.y + s.face.getStepY() * out,
            c.z + s.face.getStepZ() * out, s.face.getStepX() * 0.01, -0.01, s.face.getStepZ() * 0.01);
    }

    // ---- drawing

    private static RenderType type() {
        if (type == null) type = RenderTypes.entityCutout(TEXTURE);
        return type;
    }

    /** Where texel corners go: the face's own frame into whatever space the pose takes. */
    private interface Frame {
        Vector3f point(float u, float v, float up);
    }

    /**
     * One texel as a slab {@code high} proud of the surface, in the frame's units; {@code walls}: bits for the sides
     * with nothing as high beside them (1 -u, 2 +u, 4 -v, 8 +v).
     */
    private static void texel(PoseStack.Pose pose, VertexConsumer out, Frame f, Art art, int pi, int pj, float u0, float v0, float size,
                              float high, int walls, int light, float asBlock) {
        float u1 = u0 + size, v1 = v0 + size;
        float tu0 = (art.u + pi) / 36f, tv0 = (art.v + pj) / 20f, tu1 = (art.u + pi + 1) / 36f, tv1 = (art.v + pj + 1) / 20f;
        Vector3f up = f.point(u0, v0, 1).sub(f.point(u0, v0, 0)).normalize();
        quad(pose, out, light, asBlock, up, tu0, tv0, tu1, tv1, f.point(u0, v0, high), f.point(u0, v1, high), f.point(u1, v1, high), f.point(u1, v0, high));
        if (walls == 0) return;
        float edge = -asBlock;
        Vector3f au = f.point(u1, v0, 0).sub(f.point(u0, v0, 0)).normalize(), av = f.point(u0, v1, 0).sub(f.point(u0, v0, 0)).normalize();
        if ((walls & 1) != 0) quad(pose, out, light, edge, new Vector3f(au).negate(), tu0, tv0, tu1, tv1, f.point(u0, v0, high), f.point(u0, v0, 0), f.point(u0, v1, 0), f.point(u0, v1, high));
        if ((walls & 2) != 0) quad(pose, out, light, edge, au, tu0, tv0, tu1, tv1, f.point(u1, v1, high), f.point(u1, v1, 0), f.point(u1, v0, 0), f.point(u1, v0, high));
        if ((walls & 4) != 0) quad(pose, out, light, edge, new Vector3f(av).negate(), tu0, tv0, tu1, tv1, f.point(u1, v0, high), f.point(u1, v0, 0), f.point(u0, v0, 0), f.point(u0, v0, high));
        if ((walls & 8) != 0) quad(pose, out, light, edge, av, tu0, tv0, tu1, tv1, f.point(u0, v1, high), f.point(u0, v1, 0), f.point(u1, v1, 0), f.point(u1, v1, high));
    }

    /**
     * {@code asBlock} above 0: the share the game shades that side of a block by, less than it shades an entity; lit as a
     * floor and tinted by that share the splat is the same white as a snow block beside it. Its lump's edges are a step
     * darker. A shader pack lights by the real normal (0).
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, float asBlock, Vector3f n, float u0, float v0, float u1,
                             float v1, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        int grey = 255;
        if (asBlock != 0) {
            // below 0: an edge of the lump
            grey = Math.round(255 * (asBlock > 0 ? asBlock : -asBlock * (n.y < -0.5f ? 0.82f : 0.92f)));
            n = new Vector3f(0, 1, 0);
        }
        int color = 0xFF000000 | grey << 16 | grey << 8 | grey;
        vertex(pose, out, light, color, n, a, u0, v0);
        vertex(pose, out, light, color, n, b, u0, v1);
        vertex(pose, out, light, color, n, c, u1, v1);
        vertex(pose, out, light, color, n, d, u1, v0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int light, int color, Vector3f n, Vector3f p, float u, float v) {
        out.addVertex(pose, p.x, p.y, p.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    /** The picture's texel at i/j (mirrored as the splat is): 0 empty, 1 flat, 2 proud. */
    private static int at(Art art, boolean mirror, int i, int j) {
        if (i < 0 || j < 0 || i >= art.side || j >= art.side) return 0;
        return art.cells[j * art.side + (mirror ? art.side - 1 - i : i)];
    }

    private static int walls(Art art, boolean mirror, int i, int j, float gone) {
        int own = at(art, mirror, i, j);
        if (own < 2) return 0;
        int walls = 0;
        int[][] near = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int k = 0; k < 4; k++) {
            int a = i + near[k][0], b = j + near[k][1];
            if (at(art, mirror, a, b) < 2 || dropped(a, b, art.side, gone)) walls |= 1 << k;
        }
        return walls;
    }

    /** The splat spreads out over its first three ticks. */
    private static boolean spread(long born, int i, int j, int side) {
        ClientLevel level = Minecraft.getInstance().level;
        float age = level == null ? 9 : (float) (level.getGameTime() - born + Math.clamp(Clock.now() - Clock.ticks(), 0, 1));
        float dx = i + 0.5f - side / 2f, dy = j + 0.5f - side / 2f, reach = side * (0.3f + 0.2f * age);
        return dx * dx + dy * dy <= reach * reach;
    }

    public static void submit(RenderPass pass) {
        if (WORLD.isEmpty() || !on() || pass.camera == null) return;
        Vec3 cam = pass.cam;
        boolean plain = !ShaderPack.active();
        pass.collector.submitCustomGeometry(pass.ps, type(), (pose, out) -> {
            for (Splat s : WORLD) {
                if (s.at.distanceToSqr(cam) > 64 * 64) continue;
                float gone = gone(s.born);
                Direction face = s.face, u = across(face), v = down(face);
                float asBlock = !plain ? 0 : face == Direction.UP ? 1 : face == Direction.DOWN ? 0.5f : face.getAxis() == Direction.Axis.Z ? 0.8f : 0.6f;
                for (Cell c : s.cells) {
                    if (dropped(c.i, c.j, s.art.side, gone) || !spread(s.born, c.i, c.j, s.art.side)) continue;
                    float x = (float) (c.x - cam.x), y = (float) (c.y - cam.y), z = (float) (c.z - cam.z);
                    Frame f = (a, b, h) -> new Vector3f(x + u.getStepX() * a + v.getStepX() * b + face.getStepX() * h,
                        y + u.getStepY() * a + v.getStepY() * b + face.getStepY() * h,
                        z + u.getStepZ() * a + v.getStepZ() * b + face.getStepZ() * h);
                    int pi = s.mirror ? s.art.side - 1 - c.i : c.i;
                    float high = at(s.art, s.mirror, c.i, c.j) == 2 ? 0.0625f : 0.006f;
                    texel(pose, out, f, s.art, pi, c.j, -0.03125f, -0.03125f, 0.0625f, high, walls(s.art, s.mirror, c.i, c.j, gone), s.light, asBlock);
                }
            }
        });
    }

    /** The state about to be drawn belongs to this animal. */
    public static void note(LivingEntity e, LivingEntityRenderState state) {
        if (!BODIES.isEmpty()) DRAWN.put(state, e);
    }

    /** In the model's own space, once per animal drawn. */
//? if >=26.1 {
    public static <S extends LivingEntityRenderState> void draw(EntityModel<? super S> model, S state, PoseStack ps,
                                                                 SubmitNodeCollector collector) {
//?} else {
/*    public static <T extends LivingEntity> void draw(EntityModel<T> entityModel, LivingEntityRenderState state, PoseStack ps,
                                                     SubmitNodeCollector collector) {
*///?}
        if (BODIES.isEmpty() || !on() || state.isInvisible) return;
        LivingEntity e = DRAWN.get(state);
        if (e == null) return;
        List<Body> mine = null;
        for (Body b : BODIES)
            if (b.entity == e.getId()) (mine == null ? mine = new ArrayList<>() : mine).add(b);
        if (mine == null) return;
//? if >=26.1 {
        model.setupAnim(state);
//?} else {
/*        // already posed by the renderer
        ModelRoot model = ModelRoot.of(entityModel);
        if (model == null) return;
*///?}
        for (Body b : mine) {
            if (b.part == null && !place(model.root(), state, ps, b)) continue;
            draw(model.root(), ps, collector, state.lightCoords, e, b);
        }
    }

    /** Finds the face of the model the ball's path runs into. */
    private static boolean place(ModelPart root, LivingEntityRenderState state, PoseStack ps, Body b) {
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        Vector3f origin = new Vector3f((float) (state.x + b.from.x - cam.x), (float) (state.y + b.from.y - cam.y),
            (float) (state.z + b.from.z - cam.z));
        Vector3f dir = new Vector3f((float) b.dir.x, (float) b.dir.y, (float) b.dir.z);
        if (aim(root, ps, seen(origin), seen(dir), b)) return true;
        // the hit box is wider than the body: aim the same ball at its middle
        double height = Math.clamp(b.from.y, state.boundingBoxHeight * 0.25, state.boundingBoxHeight * 0.75);
        Vector3f middle = new Vector3f((float) (state.x - cam.x), (float) (state.y + height - cam.y), (float) (state.z - cam.z));
        return aim(root, ps, origin, seen(middle).sub(origin).normalize(), b);
    }

//? if >=1.21 {
    // the pose stack's space is the world's, seen from the camera
    private static Vector3f seen(Vector3f v) {
        return v;
    }

    private static float height(Vector3f v) {
        return v.y;
    }
//?} else {
/*    // before 1.21 the pose stack holds the camera's turn as well
    private static org.joml.Quaternionf view() {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return new org.joml.Quaternionf().rotationX(camera.getXRot() * (float) (Math.PI / 180))
            .rotateY((camera.getYRot() + 180) * (float) (Math.PI / 180));
    }

    private static Vector3f seen(Vector3f v) {
        return view().transform(v);
    }

    private static float height(Vector3f v) {
        return view().conjugate().transform(v).y;
    }
*///?}

    private static boolean aim(ModelPart root, PoseStack ps, Vector3f origin, Vector3f dir, Body b) {
        return aim(root, ps, origin, dir, b, 4) || aim(root, ps, origin, dir, b, 0);
    }

    /** Nearest face along the ray that is at least {@code broad} model pixels both ways. */
    private static boolean aim(ModelPart root, PoseStack ps, Vector3f origin, Vector3f dir, Body b, float broad) {
        float[] best = {Float.MAX_VALUE};
        root.visit(ps, (pose, path, index, cube) -> {
            ModelPart part = find(root, path);
            if (part == null || !part.visible || part.skipDraw) return;
            Matrix4f back = new Matrix4f(pose.pose()).invert();
            Vector3f o = back.transformPosition(new Vector3f(origin)).mul(16);
            Vector3f d = back.transformDirection(new Vector3f(dir)).mul(16);
            float[] lo = new float[3], hi = new float[3];
            bounds(cube, lo, hi);
            float enter = 0, leave = Float.MAX_VALUE;
            int axis = -1, side = 0;
            for (int a = 0; a < 3; a++) {
                if (Math.abs(d.get(a)) < 1e-6f) {
                    if (o.get(a) < lo[a] || o.get(a) > hi[a]) return;
                    continue;
                }
                float t0 = (lo[a] - o.get(a)) / d.get(a), t1 = (hi[a] - o.get(a)) / d.get(a);
                int near = -1;
                if (t0 > t1) {
                    float t = t0;
                    t0 = t1;
                    t1 = t;
                    near = 1;
                }
                if (t0 > enter) {
                    enter = t0;
                    axis = a;
                    side = near;
                }
                leave = Math.min(leave, t1);
            }
            if (axis < 0 || enter > leave || enter >= best[0]) return;
            int one = (axis + 1) % 3, other = (axis + 2) % 3;
            if (hi[one] - lo[one] < broad || hi[other] - lo[other] < broad) return;
            best[0] = enter;
            Vector3f at = new Vector3f(d).mul(enter).add(o);
            b.part = part;
            b.cube = index;
            b.axis = axis;
            b.side = side;
            // the picture's "down" is the face's tangent that points most nearly down in the world
            int first = (axis + 1) % 3, second = (axis + 2) % 3;
            float y1 = height(pose.pose().transformDirection(unit(first)).normalize());
            float y2 = height(pose.pose().transformDirection(unit(second)).normalize());
            b.va = Math.abs(y1) > Math.abs(y2) ? first : second;
            b.ua = b.va == first ? second : first;
            b.vs = (b.va == first ? y1 : y2) > 0 ? -1 : 1;
            b.us = 1;
            // a small face takes the small picture, and either is moved in from the edge so its shape stays whole
            float wideness = hi[b.ua] - lo[b.ua], tallness = hi[b.va] - lo[b.va];
            b.art = (Math.min(wideness, tallness) >= 13 ? wide : small)[b.pick];
            float half = b.art.side / 2f;
            b.cu = inside(at.get(b.ua), lo[b.ua], hi[b.ua], half);
            b.cv = inside(at.get(b.va), lo[b.va], hi[b.va], half);
        });
        return b.part != null;
    }

    private static float inside(float at, float lo, float hi, float half) {
        return hi - lo <= half * 2 ? (lo + hi) / 2 : Math.clamp(Math.round(at - lo) + lo, lo + half, hi - half);
    }

//? if >=26.1 {
    /** The box as drawn, in model pixels: a coat or an outer skin layer is puffed out beyond the cube's own numbers. */
    private static void bounds(ModelPart.Cube cube, float[] lo, float[] hi) {
        java.util.Arrays.fill(lo, Float.MAX_VALUE);
        java.util.Arrays.fill(hi, -Float.MAX_VALUE);
        for (ModelPart.Polygon polygon : cube.polygons)
            for (ModelPart.Vertex v : polygon.vertices()) {
                float[] at = {v.x(), v.y(), v.z()};
                for (int a = 0; a < 3; a++) {
                    lo[a] = Math.min(lo[a], at[a]);
                    hi[a] = Math.max(hi[a], at[a]);
                }
            }
    }
//?} else if >=1.21 {
/*    // The box as drawn, in model pixels: the vertex data is private here, so the cube draws itself into a tape measure.
    private static void bounds(ModelPart.Cube cube, float[] lo, float[] hi) {
        Arrays.fill(lo, Float.MAX_VALUE);
        Arrays.fill(hi, -Float.MAX_VALUE);
        cube.compile(new PoseStack().last(), new VertexConsumer() {
            private void at(float x, float y, float z) {
                float[] p = {x * 16, y * 16, z * 16};
                for (int a = 0; a < 3; a++) {
                    lo[a] = Math.min(lo[a], p[a]);
                    hi[a] = Math.max(hi[a], p[a]);
                }
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                at(x, y, z);
                return this;
            }

            @Override
            public VertexConsumer setColor(int r, int g, int b, int a) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        }, 0, 0, -1);
    }

*///?} else {
/*    private static void bounds(ModelPart.Cube cube, float[] lo, float[] hi) {
        Arrays.fill(lo, Float.MAX_VALUE);
        Arrays.fill(hi, -Float.MAX_VALUE);
        cube.compile(new PoseStack().last(), new com.mojang.blaze3d.vertex.VertexConsumer() {
            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer vertex(double x, double y, double z) {
                float[] p = {(float) x * 16, (float) y * 16, (float) z * 16};
                for (int a = 0; a < 3; a++) {
                    lo[a] = Math.min(lo[a], p[a]);
                    hi[a] = Math.max(hi[a], p[a]);
                }
                return this;
            }

            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer color(int r, int g, int b, int a) {
                return this;
            }

            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer uv(float u, float v) {
                return this;
            }

            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer overlayCoords(int u, int v) {
                return this;
            }

            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer uv2(int u, int v) {
                return this;
            }

            @Override
            public com.mojang.blaze3d.vertex.VertexConsumer normal(float x, float y, float z) {
                return this;
            }

            @Override
            public void endVertex() {
            }

            @Override
            public void defaultColor(int r, int g, int b, int a) {
            }

            @Override
            public void unsetDefaultColor() {
            }
        }, 0, 0, 1f, 1f, 1f, 1f);
    }
*///?}

//? if <26.1 {
/*    private record ModelRoot(ModelPart root) {
        static ModelRoot of(EntityModel<?> model) {
            if (model instanceof HierarchicalModel<?> h) return new ModelRoot(h.root());
            // babies are drawn scaled: no splats on them
            if (!(model instanceof AgeableListModel<?> a) || model.young) return null;
            Map<String, ModelPart> parts = new HashMap<>();
            int n = 0;
            AgeableListModelAccessor access = (AgeableListModelAccessor) a;
            for (ModelPart p : access.let_it_snow$head()) parts.put("h" + n++, p);
            for (ModelPart p : access.let_it_snow$body()) parts.put("b" + n++, p);
            return new ModelRoot(new ModelPart(List.of(), parts));
        }

        public ModelPart root() {
            return root;
        }
    }
*///?}

    private static Vector3f unit(int axis) {
        return new Vector3f(axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0);
    }

    private static ModelPart find(ModelPart root, String path) {
        ModelPart part = root;
        for (String name : path.split("/")) {
            if (name.isEmpty()) continue;
            if (!part.hasChild(name)) return null;
            part = part.getChild(name);
        }
        return part;
    }

    /** Wool, armour and a skin's outer layer stand off the body; the splat goes on top of them. */
    private static float proud(LivingEntity e) {
        if (e instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep) return sheep.isSheared() ? 0.1f : 1.85f;
        if (!e.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || !e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return 1.15f;
        return 0.08f;
    }

    private static void draw(ModelPart root, PoseStack ps, SubmitNodeCollector collector, int light, LivingEntity e, Body b) {
        float gone = gone(b.born);
        float lift = proud(e);
        root.visit(ps, (pose, path, index, cube) -> {
            if (index != b.cube || find(root, path) != b.part) return;
            float[] lo = new float[3], hi = new float[3];
            bounds(cube, lo, hi);
            int side = b.art.side;
            float slid = (float) Math.pow(gone, 1.5) * 4;
            Matrix4f model = new Matrix4f(pose.pose());
            float surface = b.side > 0 ? hi[b.axis] + lift : lo[b.axis] - lift;
            // already in camera space, so the quads go out with an identity pose
            PoseStack.Pose flat = new PoseStack().last();
            collector.submitCustomGeometry(new PoseStack(), type(), (unused, out) -> {
                for (int j = 0; j < side; j++)
                    for (int i = 0; i < side; i++) {
                        if (at(b.art, b.mirror, i, j) == 0 || dropped(i, j, side, gone) || !spread(b.born, i, j, side)) continue;
                        float u = b.cu + i - side / 2f, v = b.cv + b.vs * (j - side / 2f + (int) slid);
                        float vlo = Math.min(v, v + b.vs);
                        // off the edge of the face: gone
                        if (u < lo[b.ua] - 0.5f || u + 1 > hi[b.ua] + 0.5f || vlo < lo[b.va] - 0.5f || vlo + 1 > hi[b.va] + 0.5f) continue;
                        Frame f = (du, dv, h) -> {
                            float[] p = new float[3];
                            p[b.axis] = surface + b.side * h;
                            p[b.ua] = Math.clamp(u + du, lo[b.ua], hi[b.ua]);
                            p[b.va] = Math.clamp(v + b.vs * dv, lo[b.va], hi[b.va]);
                            return model.transformPosition(new Vector3f(p[0], p[1], p[2]).div(16));
                        };
                        int pi = b.mirror ? side - 1 - i : i;
                        float high = at(b.art, b.mirror, i, j) == 2 ? 0.9f : 0.12f;
                        texel(flat, out, f, b.art, pi, j, 0, 0, 1, high, walls(b.art, b.mirror, i, j, gone), light, 0);
                    }
            });
        });
    }
}
