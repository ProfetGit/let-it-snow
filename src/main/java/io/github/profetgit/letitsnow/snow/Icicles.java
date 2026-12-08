package io.github.profetgit.letitsnow.snow;

import io.github.profetgit.letitsnow.winter.Winter;
import com.mojang.blaze3d.platform.Transparency;
import com.mojang.math.Quadrant;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3f;

/**
 * Icicles under the eaves of roofs (planks, stairs, slabs) where it is cold and snow lies close by or is falling, in three phases that grow with time, faster
 * while it snows. Found by a slow scan around the player; drawn with the roof block's chunk mesh into the cell below it,
 * which is air or something thin (fence gate, open trapdoor, sign) that the icicles are cut around.
 * Client memory only.
 */
public final class Icicles {
    private static final int RANGE = 32, DOWN = 12, UP = 20, COLUMNS = 150, SIDE = 2 * RANGE + 1;
    /** Longest icicle of each phase in texels (dev/art/icicle.lua). */
    private static final int[] REACH = {4, 4, 8, 15};
    /** Keyed by the cell the icicles hang in. */
    private static final Map<Long, Ice> ICE = new ConcurrentHashMap<>();
    private static final Map<Key, Cached> MODELS = new ConcurrentHashMap<>();
    private static int cursor, clock;

    private static final class Ice {
        volatile int phase;
        volatile Shape shape;
        double progress;

        Ice(int phase, Shape shape) {
            this.phase = phase;
            this.shape = shape;
        }
    }

    /** mask: open sides. cut: 16 bits a side (by 2D direction), the texel columns something in the cell stands in. */
    private record Shape(int mask, long cut) {}

    private record Key(int phase, boolean flip, Shape shape) {}

    private record Cached(TextureAtlasSprite sprite, BlockStateModel model) {}

    private Icicles() {}

    /** The icicles to mesh with this roof block, one block below it, or null. Mesher threads. */
    public static BlockStateModel at(BlockPos roofPos) {
        if (ICE.isEmpty()) return null;
        Ice i = ICE.get(BlockPos.asLong(roofPos.getX(), roofPos.getY() - 1, roofPos.getZ()));
        if (i == null) return null;
        int phase = i.phase;
        Shape shape = i.shape;
        Config c = Config.get();
        if (phase == 0 || !c.enabled || !c.icicles) return null;
        TextureAtlasSprite sprite = SnowCaps.sprite("icicle_" + phase);
        boolean flip = ((roofPos.getX() * 31 + roofPos.getZ() * 17) & 1) == 0;
        Key key = new Key(phase, flip, shape);
        Cached m = MODELS.get(key);
        if (m == null || m.sprite != sprite) MODELS.put(key, m = new Cached(sprite, build(sprite, shape, flip)));
        return m.model;
    }

    /** Texel position of a side's plane: flush with the eave, a hair inside so it never shares a plane with a block face. */
    private static float plane(Direction d) {
        return d.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? 0.05f : 15.95f;
    }

    private static BlockStateModel build(TextureAtlasSprite sprite, Shape shape, boolean flip) {
        List<BakedQuad> q = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((shape.mask & 1 << d.get2DDataValue()) == 0) continue;
            boolean alongX = d.getAxis() == Direction.Axis.Z;
            float at = plane(d);
            int cut = (int) (shape.cut >>> 16 * d.get2DDataValue()) & 0xffff;
            for (int a = 0, b; a < 16; a = b + 1) {
                for (b = a; b < 16 && (cut & 1 << b) == 0; b++) {}
                if (b == a) continue;
                Vector3f from = alongX ? new Vector3f(a, 0, at) : new Vector3f(at, 0, a);
                Vector3f to = alongX ? new Vector3f(b, 16, at) : new Vector3f(at, 16, b);
                for (Direction f : new Direction[] {d, d.getOpposite()}) {
                    boolean mirrored = f == Direction.NORTH || f == Direction.EAST;
                    float u0 = mirrored ? 16 - b : a, u1 = mirrored ? 16 - a : b;
                    CuboidFace.UVs uv = flip ? new CuboidFace.UVs(16 - u0, 0, 16 - u1, 16) : new CuboidFace.UVs(u0, 0, u1, 16);
                    SnowCaps.face(q, sprite, Transparency.TRANSLUCENT, from, to, f, uv);
                }
            }
        }
        return new SnowCaps.Model(List.copyOf(q), new net.minecraft.client.resources.model.sprite.Material.Baked(sprite, false), BakedQuad.FLAG_TRANSLUCENT);
    }

    private static boolean roof(BlockState s) {
        if (s.getBlock() instanceof StairBlock) return s.getValue(BlockStateProperties.HALF) == Half.BOTTOM;
        if (s.getBlock() instanceof SlabBlock) return s.getValue(BlockStateProperties.SLAB_TYPE) != SlabType.TOP;
        return s.is(BlockTags.PLANKS);
    }

    /** Where icicles of this phase fit in an eave cell, or null when nothing can hang here. */
    private static Shape eave(ClientLevel level, BlockPos cell, int phase) {
        BlockState in = level.getBlockState(cell);
        if (!in.getFluidState().isEmpty() || in.isAir() && !level.getBlockState(cell.below()).isAir()) return null;
        BlockPos above = cell.above();
        if (!roof(level.getBlockState(above)) || !level.canSeeSky(above.above())
            || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, cell) >= 12) return null;
        List<AABB> boxes = in.isAir() ? List.of() : in.getShape(level, cell).toAabbs();
        int mask = 0;
        long cut = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = cell.relative(d);
            if (!level.getBlockState(n).isAir() || !level.canSeeSky(n)) continue;
            int columns = cut(boxes, d, REACH[phase]);
            if (columns == 0xffff) continue;
            mask |= 1 << d.get2DDataValue();
            cut |= (long) columns << 16 * d.get2DDataValue();
        }
        if (mask == 0 || !Winter.cold(level, cell)) return null;
        return new Shape(mask, cut);
    }

    /** The game's snow is to be seen close by: on the roof above, or on the ground around. */
    private static boolean lies(ClientLevel level, BlockPos cell) {
        if (Winter.everywhere(level)) return true;
        for (int[] o : new int[][] {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            int x = cell.getX() + o[0], z = cell.getZ() + o[1];
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (level.getBlockState(top).is(Blocks.SNOW) || level.getBlockState(top.below()).is(Blocks.SNOW)
                || level.getBlockState(top.below()).is(Blocks.SNOW_BLOCK)) return true;
        }
        return false;
    }

    private static int cut(List<AABB> boxes, Direction d, int reach) {
        boolean alongX = d.getAxis() == Direction.Axis.Z;
        double at = plane(d) / 16.0;
        int columns = 0;
        for (AABB b : boxes) {
            if (b.maxY <= 1 - reach / 16.0 || at < (alongX ? b.minZ : b.minX) || at > (alongX ? b.maxZ : b.maxX)) continue;
            double lo = alongX ? b.minX : b.minZ, hi = alongX ? b.maxX : b.maxZ;
            for (int c = 0; c < 16; c++)
                if (hi * 16 > c + 0.01 && lo * 16 < c + 0.99) columns |= 1 << c;
        }
        return columns;
    }

    private static long seed(BlockPos p) {
        return Math.floorMod(Mth.getSeed(p), 100L);
    }

    private static void dirty(Minecraft mc, BlockPos air) {
        BlockPos roof = air.above();
        mc.levelExtractor.setSectionDirty(roof.getX() >> 4, roof.getY() >> 4, roof.getZ() >> 4);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        Config c = Config.get();
        if (!c.enabled || (!c.icicles && !c.snowFill)) return;
        BlockPos me = mc.player.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = 0; k < COLUMNS; k++, cursor = (cursor + 1) % (SIDE * SIDE)) {
            int x = me.getX() + cursor % SIDE - RANGE, z = me.getZ() + cursor / SIDE - RANGE;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            // a warm column (desert, Nether) has nothing to look for
            if (!Winter.cold(level, p.set(x, me.getY() + 3, z)) && !Winter.cold(level, p.set(x, me.getY() + UP, z))) continue;
            for (int y = me.getY() - DOWN; y <= me.getY() + UP; y++) {
                BlockState s = level.getBlockState(p.set(x, y + 1, z));
                if (c.snowFill) SnowCaps.found(level, p.immutable(), s);
                if (!c.icicles || !roof(s)) continue;
                BlockPos air = new BlockPos(x, y, z);
                if (ICE.containsKey(air.asLong()) || seed(air) >= 75) continue;
                boolean lies = lies(level, air);
                if (!lies && !level.isRaining()) continue;
                // an old house in the snow already carries some; falling snow alone starts them bare
                int phase = !lies ? 0 : seed(air) < 25 ? 2 : 1;
                Shape shape = eave(level, air, Math.max(1, phase));
                if (shape == null && phase == 2) shape = eave(level, air, phase = 1);
                if (shape == null) continue;
                ICE.put(air.asLong(), new Ice(phase, shape));
                dirty(mc, air);
            }
        }
        if (++clock % 20 != 0) return;
        double need = Math.max(20, Tune.get(Tune.ICE_PHASE));
        RandomSource r = level.getRandom();
        for (Map.Entry<Long, Ice> e : ICE.entrySet()) {
            BlockPos air = BlockPos.of(e.getKey());
            if (!level.hasChunk(air.getX() >> 4, air.getZ() >> 4)) continue;
            Ice i = e.getValue();
            if (!refit(mc, level, air, i)) continue;
            // longest ones are rarer
            if (i.phase >= (seed(air) % 5 < 2 ? 3 : 2)) continue;
            if (i.phase == 0 && !level.isRaining() && !lies(level, air)) continue;
            i.progress += 20 * (0.4 + 1.2 * r.nextDouble()) * (level.isRaining() ? 1 : 0.4);
            if (i.progress < need) continue;
            i.progress = 0;
            Shape longer = eave(level, air, i.phase + 1);
            if (longer == null) continue;
            i.shape = longer;
            i.phase++;
            dirty(mc, air);
        }
    }

    private static boolean refit(Minecraft mc, ClientLevel level, BlockPos cell, Ice i) {
        Shape shape = eave(level, cell, Math.max(1, i.phase));
        if (shape == null) {
            ICE.remove(cell.asLong());
            dirty(mc, cell);
            return false;
        }
        if (!shape.equals(i.shape)) {
            i.shape = shape;
            dirty(mc, cell);
        }
        return true;
    }

    /** A block changed on the client: icicles under a broken roof fall; a new eave starts bare. */
    public static void changed(BlockPos pos, BlockState old, BlockState now) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Ice in = ICE.get(pos.asLong());
        if (in != null) refit(mc, level, pos.immutable(), in);
        if (roof(old) && !roof(now)) {
            Ice i = ICE.remove(pos.below().asLong());
            if (i != null && i.phase > 0) drop(level, pos.below(), i.phase, i.shape.mask);
        } else if (!roof(old) && roof(now)) {
            BlockPos air = pos.below();
            Shape shape = seed(air) < 75 ? eave(level, air, 1) : null;
            if (shape != null) ICE.put(air.asLong(), new Ice(0, shape));
        }
    }

    private static void drop(ClientLevel level, BlockPos air, int phase, int mask) {
        Config c = Config.get();
        if (!c.enabled || !c.icicles) return;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((mask & 1 << d.get2DDataValue()) == 0) continue;
            for (int k = -1; k <= 1; k += 2) {
                Direction along = d.getClockWise();
                double x = air.getX() + 0.5 + d.getStepX() * 0.47 + along.getStepX() * 0.22 * k;
                double z = air.getZ() + 0.5 + d.getStepZ() * 0.47 + along.getStepZ() * 0.22 * k;
                IcicleFall.add(level, x, air.getY() + 0.5 + level.getRandom().nextDouble() * 0.3, z, phase);
            }
        }
    }

    public static int count(int atLeast) {
        return (int) ICE.values().stream().filter(i -> i.phase >= atLeast).count();
    }

    public static int phase(BlockPos air) {
        Ice i = ICE.get(air.asLong());
        return i == null ? -1 : i.phase;
    }

    public static int shattered() {
        return IcicleFall.shattered;
    }

    public static void clear() {
        ICE.clear();
    }
}
