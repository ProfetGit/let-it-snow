package io.github.profetgit.letitsnow.snow;

import net.minecraft.client.model.geom.builders.UVPair;
import com.mojang.blaze3d.platform.Transparency;
import io.github.profetgit.letitsnow.LetItSnow;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
//? if >=26.1 {
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
//?}
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
//? if >=26.1 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//? if >=26.1 {
import net.minecraft.client.resources.model.ModelBaker;
//?}
import net.minecraft.client.resources.model.cuboid.CuboidFace;
//? if >=26.1 {
import net.minecraft.client.resources.model.cuboid.FaceBakery;
//?}
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunkSection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WallSide;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import com.mojang.math.Quadrant;

/**
 * Snow where the game never lays it: on fences, gates, walls, bottom slabs and stairs, trapdoors and leaves under the open
 * sky, and on anything snow can lie on that stands sheltered under a roof or eave but near open sky, where it drifts in
 * sideways (never through a doorway or window gap, never under trees). Boxes baked in code with the game's own snow
 * texture, a layer thick like the game's snow. It builds up in phases while it snows on them (0 bare, 1 dusting on leaves
 * only, 2 cap, 3 heavy; drifted snow stops at the cap and builds slower the further in it lies) and falls off a gate that
 * is used. Client memory only: a block first seen has as much as the game's own snow beside it, none where that is bare.
 */
public final class SnowCaps {
//? if >=26.1 {
    private static final ModelBaker.Interner PLAIN = new ModelBaker.Interner() {
        @Override
        public Vector3fc vector(Vector3fc v) {
            return v;
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo m) {
            return m;
        }
    };
//?}
    private static final Map<Key, Cap> CACHE = new ConcurrentHashMap<>();
    /** Per capped block; the mesher reads and adds, the client tick grows. */
    private static final Map<Long, Pile> PILES = new ConcurrentHashMap<>();
    private static int clock;
    private static java.util.Iterator<Map.Entry<Long, Pile>> walk;

    private static boolean loaded(ClientLevel level, int cx, int cz) {
        return level.getChunkSource().getChunkNow(cx, cz) != null;
    }

    /** Lamps and fire keep snow off, as they melt the game's own. */
    private static boolean warm(BlockGetter level, BlockPos pos) {
        return level instanceof net.minecraft.world.level.BlockAndLightGetter l
            && Math.max(l.getBrightness(LightLayer.BLOCK, pos), l.getBrightness(LightLayer.BLOCK, pos.above())) >= 12;
    }
    /** Sections already looked through for snow (render thread). */
    private static final LongOpenHashSet SEEN = new LongOpenHashSet();

    private static final class Pile {
        volatile int phase;
        double progress;

        Pile(int phase) {
            this.phase = phase;
        }
    }

    private record Key(BlockState state, int phase, int open, int clump, BlockState over) {}
    /** The frill under a snow layer the game itself laid on leaves. */
    private static final int FRILL = 4;

    private SnowCaps() {}

    private record Cap(TextureAtlasSprite top, BlockStateModel model) {}

    /** The cap to mesh with this block, or null. Call only for a block that has snow around it. */
    public static BlockStateModel at(BlockGetter level, BlockPos pos, BlockState state) {
        // drifted snow on a full top is the game's own layer ({@link #layer}); only its ragged edge is ours
        if (!capped(state)) {
            if (layer(level, pos, state) == null || patch(level, pos, state) != null) return null;
            int phase = PILES.get(pos.asLong()).phase;
            int sides = hanging(level, pos, phase);
            return sides == 0 ? null : model(state, phase, sides, clump(pos), null);
        }
        BlockState over = level.getBlockState(pos.above());
        boolean leaf = state.getBlock() instanceof LeavesBlock;
        // a leaf's snow hangs only over sides that open to the air
        int open = 0;
        if (leaf) {
            for (Direction d : Direction.Plane.HORIZONTAL)
                if (level.getBlockState(pos.relative(d)).isAir()) open |= 1 << d.get2DDataValue();
        }
        Config c = Config.get();
        if (leaf && over.is(Blocks.SNOW))
            return open == 0 || !c.enabled || !c.snowFill ? null : model(state, FRILL, open, clump(pos), null);
        // snow drifts onto a step or slab even with a block right over it
        if ((inCell(state) ? over.is(Blocks.SNOW) || divider(over) : !over.isAir()) || !c.enabled || !c.snowFill) return null;
        // a fence in snow carries it at once; anything else waits for the scan or the weather
        Pile pile = fence(state) && SnowFill.at(level, pos, state) != null
            ? PILES.computeIfAbsent(pos.asLong(), k -> new Pile(2)) : PILES.get(pos.asLong());
        if (pile == null || warm(level, pos)) return null;
        int phase = pile.phase;
        // only leaves show the thin first dusting
        if (phase == 0 || phase == 1 && !leaf) return null;
        int mask = leaf ? open : ledge(state) ? edges(level, pos, state, phase) : strip(state) ? rows(level, pos, state, phase) : 0;
        return model(state, phase, mask, clump(pos), leaf || fence(state) ? null : over(level, pos));
    }

    /** Space for a layer of snow on a top: open air, or something that leaves the floor of its cell partly free (a torch, a sign, an open trapdoor, a pot); never where the game's own snow lies. */
    private static boolean room(BlockGetter level, BlockPos up) {
        BlockState u = level.getBlockState(up);
        if (u.isAir()) return true;
        // a wall or fence standing in the game's snow has that snow drawn round it already: a cap there would lie in the same place
        return !u.is(Blocks.SNOW) && u.getFluidState().isEmpty() && !Block.isFaceFull(u.getCollisionShape(level, up), Direction.DOWN)
            && SnowFill.at(level, up, u) == null;
    }

    /** Where the cap is lit from: the open air over it, or its own cell when a block sits right on it. */
    public static BlockPos light(BlockGetter level, BlockPos pos) {
        BlockPos up = pos.above();
        BlockState u = level.getBlockState(up);
        return u.isAir() || !u.canOcclude() ? up : pos.immutable();
    }

    /** A cap's two parts by height: {@code high} lies at the block's top, moved down one to be drawn in the cell above. */
    public record Split(BlockStateModel high, BlockStateModel low) {}

    private static final Map<BlockStateModel, Split> SPLIT = Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Snow at the top of a block, lit from the cell above, is drawn in that cell, so its light and corner shading are read
     * where the snow is, as for the game's own layer; snow lower down (a slab, a stair's step) is drawn in its own cell.
     */
    public static Split split(BlockStateModel cap) {
        if (!(cap instanceof Model m)) return new Split(null, cap);
        return SPLIT.computeIfAbsent(cap, k -> {
            List<BakedQuad> high = new ArrayList<>(), low = new ArrayList<>();
            for (BakedQuad q : m.quads())
                if (Quads.minY(q) < 0.8f) low.add(q);
                else high.add(Quads.moved(q, -1));
            // not the cap itself in the value: it is the weak key
            return new Split(high.isEmpty() ? null : new Model(List.copyOf(high), m.particle(), m.flags(), m.ao()),
                low.isEmpty() ? null : new Model(List.copyOf(low), m.particle(), m.flags(), m.ao()));
        });
    }

    /** Texels of snow on a cap of this phase. */
    private static float rise(int phase) {
        return phase >= 3 ? 4 : 2;
    }

    /** A cap on a surface people walk on (not fences, walls or leaves) is shown here. */
    private static boolean walkable(BlockGetter level, BlockPos pos, BlockState s, int phase) {
        if (phase < 2 || fence(s) || s.getBlock() instanceof LeavesBlock || warm(level, pos)) return false;
        BlockState over = level.getBlockState(pos.above());
        return ledge(s) ? !over.is(Blocks.SNOW) : room(level, pos.above());
    }

    /** Height of the surface under a cap at a point (world y), or NaN where no cap people walk on lies. Footprints. */
    public static double ground(BlockGetter level, BlockPos pos, double x, double z) {
        Pile pile = PILES.get(pos.asLong());
        if (pile == null) return Double.NaN;
        BlockState s = level.getBlockState(pos);
        if (!walkable(level, pos, s, pile.phase)) return Double.NaN;
        double lx = x - pos.getX(), lz = z - pos.getZ(), top = Double.NaN;
        for (AABB a : s.getCollisionShape(level, pos).toAabbs())
            if (lx >= a.minX && lx <= a.maxX && lz >= a.minZ && lz <= a.maxZ && (Double.isNaN(top) || a.maxY > top)) top = a.maxY;
        return Double.isNaN(top) || top > 1 ? Double.NaN : pos.getY() + top;
    }

    /** How deep the snow on a walkable cap is, in blocks; 0 for none. */
    public static double depth(BlockGetter level, BlockPos pos) {
        Pile pile = PILES.get(pos.asLong());
        return pile == null || !walkable(level, pos, level.getBlockState(pos), pile.phase) ? 0 : rise(pile.phase) / 16;
    }

    /** Height in texels of each quarter's surface; 0 where a quarter has none (a fence, a leaf). */
    private static float[][] heights(BlockState s) {
        float[][] h = new float[2][2];
        if (fence(s) || s.getBlock() instanceof LeavesBlock) return h;
        List<AABB> shape = s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
        for (int i = 0; i < 2; i++)
            for (int k = 0; k < 2; k++)
                for (AABB a : shape)
                    if (a.contains(0.25 + 0.5 * i, a.minY + 0.001, 0.25 + 0.5 * k)) h[i][k] = Math.max(h[i][k], Math.min(16, (float) a.maxY * 16));
        return h;
    }

    /**
     * Which outer edges of this block's cap meet snow or a wall at least as high in the next block: those sides are left
     * out and not pulled proud, so neighbouring caps join without a seam or a flickering overlap. Bit (quarter * 4 + side).
     */
    private static int edges(BlockGetter level, BlockPos pos, BlockState s, int phase) {
        float[][] h = heights(s);
        int mask = 0;
        for (int i = 0; i < 2; i++)
            for (int k = 0; k < 2; k++) {
                if (h[i][k] <= 0) continue;
                float top = h[i][k] + rise(phase);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ni = i + d.getStepX(), nk = k + d.getStepZ();
                    if (ni >= 0 && ni < 2 && nk >= 0 && nk < 2) continue;
                    if (beside(level, pos.relative(d), d, ni & 1, nk & 1) >= top) mask |= 1 << ((i * 2 + k) * 4 + d.get2DDataValue());
                }
            }
        return mask;
    }

    /** Sides of a full top where its snow ends in the air: neither a solid face nor more snow carries on there. */
    private static int hanging(BlockGetter level, BlockPos pos, int phase) {
        int mask = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).isFaceSturdy(level, n, d.getOpposite())) continue;
            // the two quarters of the next block that meet this side
            int i = d.getStepX() < 0 ? 1 : 0, k = d.getStepZ() < 0 ? 1 : 0;
            float a = beside(level, n, d, i, k), b = beside(level, n, d, d.getStepX() == 0 ? 1 : i, d.getStepZ() == 0 ? 1 : k);
            if (Math.min(a, b) < 16 + rise(phase)) mask |= 1 << d.get2DDataValue();
        }
        return mask;
    }

    /** How high, in texels over this block's bottom, snow or a solid face stands in quarter (i, k) of the next block n. */
    private static float beside(BlockGetter level, BlockPos n, Direction d, int i, int k) {
        BlockState s = level.getBlockState(n);
        float best = -1;
        if (s.isFaceSturdy(level, n, d.getOpposite())) best = 16;
        if (s.is(Blocks.SNOW)) best = Math.max(best, 2 * s.getValue(SnowLayerBlock.LAYERS));
        Pile p = PILES.get(n.asLong());
        if (p != null && walkable(level, n, s, p.phase)) {
            float h = heights(s)[i][k];
            if (h > 0) best = Math.max(best, h + rise(p.phase));
        }
        BlockPos up = n.above();
        BlockState u = level.getBlockState(up);
        if (u.isFaceSturdy(level, up, d.getOpposite())) best = Math.max(best, 32);
        else if (u.is(Blocks.SNOW)) best = Math.max(best, 16 + 2 * u.getValue(SnowLayerBlock.LAYERS));
        return best;
    }

    /** Which of the three leaf clumps lies here. */
    private static int clump(BlockPos pos) {
        return (int) Math.floorMod(Mth.getSeed(pos) >> 8, 3L);
    }

    private static BlockStateModel model(BlockState state, int phase, int open, int clump, BlockState cover) {
        boolean leaf = state.getBlock() instanceof LeavesBlock;
        // a first dusting on leaves is the thinnest clump; everything else wears the game's own snow
        TextureAtlasSprite top = leaf ? sprite("snow_leaf_top_" + (phase == 1 ? 2 : clump)) : snow();
        TextureAtlasSprite side = sprite(leaf ? "snow_leaf_side_" + clump : phase >= 3 ? "snow_deep_side" : "snow_cap_side_" + clump);
        Key key = new Key(state, phase, open, clump, cover);
        Cap cap = CACHE.get(key);
        // a resource reload stitches new sprites
        if (cap == null || cap.top != top)
            CACHE.put(key, cap = new Cap(top, build(state, phase, open, cover, top, side)));
        return cap.model;
    }

    private static boolean capped(BlockState s) {
        return fence(s) || ledge(s) || strip(s) || s.getBlock() instanceof LeavesBlock;
    }

    /** Small tops that stand out from a wall or lie open: open trapdoors, shelves, wall signs, buttons and levers (not on a ceiling). */
    private static boolean strip(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof TrapDoorBlock) return s.getValue(BlockStateProperties.OPEN);
        if (b instanceof ShelfBlock || b instanceof WallSignBlock || b instanceof WallHangingSignBlock) return true;
        if (b instanceof ButtonBlock || b instanceof LeverBlock) return s.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.CEILING;
        return false;
    }

    /** Something standing on the block that divides inside from outside: the snow under it would reach into the room. */
    private static boolean divider(BlockState u) {
        Block b = u.getBlock();
        return b instanceof IronBarsBlock || b instanceof DoorBlock || u.is(BlockTags.IMPERMEABLE);
    }

    /** Snow lies inside the block's own cell, whatever sits on top of it. */
    private static boolean inCell(BlockState s) {
        return ledge(s) || strip(s);
    }

    /** Sides where the same block in the next cell carries the same snow: their strips run on without a seam. */
    private static int rows(BlockGetter level, BlockPos pos, BlockState s, int phase) {
        int mask = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            Pile p = PILES.get(n.asLong());
            if (p != null && p.phase == phase && level.getBlockState(n) == s && !level.getBlockState(n.above()).is(Blocks.SNOW)) mask |= 1 << d.get2DDataValue();
        }
        return mask;
    }

    /** Surfaces below the cell's top, where the game never lays snow itself. */
    private static boolean ledge(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof SlabBlock) return s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.BOTTOM;
        if (b instanceof StairBlock) return s.getValue(BlockStateProperties.HALF) == Half.BOTTOM;
        if (b instanceof TrapDoorBlock) return !s.getValue(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.HALF) == Half.BOTTOM;
        return false;
    }

    /**
     * The slow scan around the player: in a cold biome, what stands under the open sky, or sheltered where snow
     * drifts in, matches the game's snow beside it. Everything else starts bare and builds while it snows.
     */
    static void found(ClientLevel level, BlockPos pos, BlockState s) {
        found(level, pos, s, true);
    }

    /**
     * Before a section is meshed: it and the four beside it (their caps join) get their snow now, so it is there the
     * first time the land is drawn, as the game's own snow is. Render thread.
     */
    public static void prepare(ClientLevel level, long section) {
        Config c = Config.get();
        if (!c.enabled || !c.snowFill) return;
        int x = SectionPos.x(section), y = SectionPos.y(section), z = SectionPos.z(section);
        look(level, x, y, z);
        for (Direction d : Direction.Plane.HORIZONTAL) look(level, x + d.getStepX(), y, z + d.getStepZ());
    }

    private static void look(ClientLevel level, int sx, int sy, int sz) {
        long key = SectionPos.asLong(sx, sy, sz);
        if (SEEN.contains(key)) return;
        // drifting snow looks into the chunks around: wait until they are all here
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (!level.hasChunk(sx + dx, sz + dz)) return;
        SEEN.add(key);
        int index = level.getSectionIndexFromSectionY(sy);
        if (index < 0 || index >= level.getSectionsCount()) return;
        LevelChunkSection blocks = level.getChunk(sx, sz).getSection(index);
        if (blocks.hasOnlyAir()) return;
        int x0 = sx << 4, y0 = sy << 4, z0 = sz << 4;
        BlockPos middle = new BlockPos(x0 + 8, y0 + 8, z0 + 8);
        // no snowy ground anywhere near: nothing to do
        boolean cold = false;
        for (int dx = 0; dx <= 15 && !cold; dx += 5)
            for (int dz = 0; dz <= 15 && !cold; dz += 5) {
                BlockPos p = new BlockPos(x0 + dx, y0 + 15, z0 + dz);
                cold = Cold.at(level, p);
            }
        if (!cold) return;
        // deep underground: no open sky within reach of any drift
        int lowest = Integer.MAX_VALUE;
        for (int dx = -8; dx <= 24; dx += 4)
            for (int dz = -8; dz <= 24; dz += 4)
                lowest = Math.min(lowest, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + dx, z0 + dz));
        if (middle.getY() + 16 < lowest) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++)
            for (int dy = 0; dy < 16; dy++)
                for (int dz = 0; dz < 16; dz++) {
                    BlockState s = blocks.getBlockState(dx, dy, dz);
                    if (!s.isAir()) found(level, p.set(x0 + dx, y0 + dy, z0 + dz).immutable(), s, false);
                }
    }

    private static void found(ClientLevel level, BlockPos pos, BlockState s, boolean remesh) {
        if (PILES.containsKey(pos.asLong())) return;
        boolean capped = capped(s);
        if (!capped && (soil(s) || !flat(level, pos, s))) return;
        BlockPos above = pos.above();
        BlockState over = level.getBlockState(above);
        if (capped ? (inCell(s) ? over.is(Blocks.SNOW) || divider(over) : !over.isAir()) : !room(level, above) || divider(over)) return;
        // cold first: the drift lines below are the costly part, and a warm place needs none
        if (!Cold.at(level, pos)) return;
        if (exposed(level, s, pos) ? !capped : s.getBlock() instanceof LeavesBlock || drift(level, pos, s) == null || !roofed(level, pos)) return;
        // as far on as the game's own snow out in the open next to it; bare where it has laid none
        int phase = Math.min(target(level, pos, s), most(level, pos, s));
        PILES.put(pos.asLong(), new Pile(phase));
        if (phase > 0 && remesh) dirty(pos);
    }

    /** The phase that matches the game's own snow lying in the open beside this block: none, a layer (cap), two or more (heavy). */
    private static int target(ClientLevel level, BlockPos pos, BlockState s) {
        int layers = -1;
        for (Direction d : Direction.Plane.HORIZONTAL) layers = Math.max(layers, ground(level, pos.relative(d).above()));
        BlockPos from = exposed(level, s, pos) ? null : drift(level, pos, s);
        if (from != null) layers = Math.max(layers, ground(level, from));
        if (layers < 0) return -1;
        return layers == 0 ? 0 : layers == 1 ? 2 : 3;
    }

    /** Layers of the game's snow on the first ground below this cell under the open sky; -1 where none is to be seen. */
    private static int ground(ClientLevel level, BlockPos from) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < 24; i++, p.move(Direction.DOWN)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.SNOW)) return sky(level, p) ? s.getValue(SnowLayerBlock.LAYERS) : -1;
            if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return 8;
            if (s.isAir() || s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty()) continue;
            // bare ground the game would snow on, under the open sky: it has laid none here yet
            return sky(level, p.above()) && flat(level, p, s) ? 0 : -1;
        }
        return -1;
    }

    /** Most snow a block carries: leaves and drifted snow a single layer. */
    private static int most(ClientLevel level, BlockPos pos, BlockState s) {
        return s.getBlock() instanceof LeavesBlock || !exposed(level, s, pos) ? 2 : 3;
    }

    /** Snow falls straight onto this block (the game's own rule for where it snows); leaves also take what drifts in under the crown. */
    private static boolean exposed(ClientLevel level, BlockState s, BlockPos pos) {
        BlockPos above = pos.above();
        if (s.getBlock() instanceof LeavesBlock) return level.getBrightness(LightLayer.SKY, above) >= 10;
        return room(level, above) && sky(level, above);
    }

    private static boolean sky(ClientLevel level, BlockPos p) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY();
    }

    /** Natural ground (grass, dirt, sand, gravel): only the game's own snow ever lies on it, none of ours. */
    static boolean soil(BlockState s) {
        return s.is(BlockTags.GRASS_BLOCKS) || s.is(BlockTags.DIRT) || s.is(BlockTags.MUD) || s.is(BlockTags.MOSS_BLOCKS)
            || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL);
    }

    /** A top the game would lay snow on, were it under the open sky. */
    private static boolean flat(ClientLevel level, BlockPos pos, BlockState s) {
        if (s.isAir() || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER) || !s.getFluidState().isEmpty()) return false;
        return s.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER) || Block.isFaceFull(s.getCollisionShape(level, pos), Direction.UP);
    }

    /**
     * The open-sky cell snow drifts in from, or null: the nearest within reach along a line going straight out sideways,
     * flat or rising (snow blown in at a slant), that meets nothing solid on the way; thin plates (a trapdoor, a pane)
     * stop it only where the line really hits them. A one-block gap (a doorway, a window) stops it, so rooms stay dry.
     */
    private static BlockPos drift(ClientLevel level, BlockPos pos, BlockState s) {
        int reach = (int) Math.clamp(Tune.get(Tune.SNOW_DRIFT), 0, 6);
        BlockPos best = null;
        int near = reach + 1;
        // just over the surface the snow would lie on
        double sy = ledge(s) ? pos.getY() + 0.55 : strip(s) ? pos.getY() + Math.min(1, s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y)) + 0.05 : pos.getY() + 1.05;
        BlockPos start = BlockPos.containing(pos.getX() + 0.5, sy, pos.getZ() + 0.5);
        // snow on a top lies in the cell above: whatever stands there near the edge is in the way too
        boolean own = inCell(s);
        for (Direction d : Direction.Plane.HORIZONTAL)
            for (double slope : SLOPES) {
                BlockPos last = own ? start : null;
                BlockState cs = null;
                List<AABB> shape = List.of();
                // from just off the middle, so a pot or a torch standing in the middle is no wall
                for (double t = own ? 0.55 : 0.3; t < near + 0.5; t += 0.1) {
                    double x = pos.getX() + 0.5 + d.getStepX() * t, y = sy + slope * t, z = pos.getZ() + 0.5 + d.getStepZ() * t;
                    BlockPos c = BlockPos.containing(x, y, z);
                    if (last == null || !c.equals(last)) {
                        last = c;
                        cs = level.getBlockState(c);
                        if (!cs.getFluidState().isEmpty()) break;
                        shape = cs.getCollisionShape(level, c).toAabbs();
                        if (sky(level, c) && shape.isEmpty()) {
                            int far = distance(pos, c);
                            if (far < near) {
                                near = far;
                                best = c;
                            }
                            break;
                        }
                        Direction a = d.getClockWise();
                        if (!c.equals(start) && solid(level, c.relative(a)) && solid(level, c.relative(a.getOpposite()))) break;
                    }
                    if (cs == null) continue;
                    double lx = x - c.getX(), ly = y - c.getY(), lz = z - c.getZ();
                    boolean hit = false;
                    for (AABB b : shape)
                        if (lx >= b.minX && lx <= b.maxX && ly >= b.minY && ly <= b.maxY && lz >= b.minZ && lz <= b.maxZ) hit = true;
                    if (hit) break;
                }
            }
        return best;
    }

    /** Rise per block of the lines snow drifts in along: flat, a gentle slant, 45 degrees. */
    private static final double[] SLOPES = {0, 0.5, 1};

    private static int distance(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ());
    }

    private static boolean solid(ClientLevel level, BlockPos p) {
        return !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Sheltered by something built (or rock), not by a tree crown: under trees the game's own bare ground stays. */
    private static boolean roofed(ClientLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int i = 0; i < 48; i++) {
            p.move(Direction.UP);
            BlockState s = level.getBlockState(p);
            if (s.getCollisionShape(level, p).isEmpty()) continue;
            return !(s.getBlock() instanceof LeavesBlock);
        }
        return true;
    }

    /** How fast snow builds here: 1 under open sky, less the further it has to drift in, 0 none. */
    private static double feed(ClientLevel level, BlockPos pos, BlockState s) {
        if (exposed(level, s, pos)) return 1;
        if (s.getBlock() instanceof LeavesBlock || divider(level.getBlockState(pos.above()))) return 0;
        BlockPos from = drift(level, pos, s);
        // drifted snow builds slower, but never less than half as fast: a wait of ten minutes read as broken
        return from == null ? 0 : Math.max(0.5, 1 / (distance(pos, from) + 0.5));
    }

    /** Re-mesh this block and, when it sits on a section's edge, the neighbour that joins its cap. */
    static void dirty(BlockPos pos) {
        var ex = Minecraft.getInstance().levelExtractor;
        int sx = pos.getX() >> 4, sy = pos.getY() >> 4, sz = pos.getZ() >> 4;
        ex.setSectionDirty(sx, sy, sz);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (n.getX() >> 4 != sx || n.getZ() >> 4 != sz) ex.setSectionDirty(n.getX() >> 4, sy, n.getZ() >> 4);
        }
    }

    private static boolean fence(BlockState s) {
        Block b = s.getBlock();
        return b instanceof FenceBlock || b instanceof FenceGateBlock || b instanceof WallBlock;
    }

    /**
     * Drifted snow on a full top, whatever small or high thing is in the cell above: the game's own snow layer, meshed
     * in that cell, so it is lit, shaded and joined to the game's snow beside it exactly like that snow (a cap of our own
     * there showed lighter, and left a bare middle under a top slab). Null where none lies.
     */
    public static BlockState layer(BlockGetter level, BlockPos pos, BlockState state) {
        BlockState patch = patch(level, pos, state);
        if (patch != null) return patch;
        if (PILES.isEmpty() || capped(state)) return null;
        Pile pile = PILES.get(pos.asLong());
        Config c = Config.get();
        if (pile == null || pile.phase < 2 || !c.enabled || !c.snowFill || warm(level, pos)) return null;
        BlockPos up = pos.above();
        if (!room(level, up) || divider(level.getBlockState(up))) return null;
        return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, pile.phase >= 3 ? 2 : 1);
    }

    /**
     * Patches of the game's snow round the outer edge under a spruce, thinning inwards; the trunk stays bare. Decided
     * from the blocks around at mesh time, so it is there the first time the land is drawn. Picture only.
     */
    private static BlockState patch(BlockGetter level, BlockPos pos, BlockState s) {
        if (!(s.is(BlockTags.GRASS_BLOCKS) || s.is(BlockTags.DIRT))) return null;
        Config c = Config.get();
        if (!c.enabled || !c.snowFill || !level.getBlockState(pos.above()).isAir() || warm(level, pos)) return null;
        // blobs two blocks wide with ragged edges
        long blob = Math.floorMod(Mth.getSeed(pos.getX() >> 1, 0, pos.getZ() >> 1) >> 4, 100L);
        long grain = Math.floorMod(Mth.getSeed(pos.getX(), 0, pos.getZ()) >> 4, 100L);
        long roll = (blob * 2 + grain) / 3;
        if (roll >= 50) return null;
        BlockPos.MutableBlockPos p = pos.mutable();
        boolean under = false;
        for (int i = 1; i <= 14 && !under; i++) {
            BlockState up = level.getBlockState(p.setWithOffset(pos, 0, i, 0));
            if (up.is(Blocks.SPRUCE_LEAVES)) under = true;
            else if (!up.getCollisionShape(level, p).isEmpty()) return null;
        }
        if (!under) return null;
        // how far in from the game's own snow
        int near = 3;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int far = Math.abs(dx) + Math.abs(dz);
                if (far == 0 || far >= near) continue;
                for (int dy = 0; dy <= 2; dy++)
                    if (level.getBlockState(p.setWithOffset(pos, dx, dy, dz)).is(Blocks.SNOW)) {
                        near = far;
                        break;
                    }
            }
        return near == 1 && roll < 50 || near == 2 && roll < 22 ? Blocks.SNOW.defaultBlockState() : null;
    }

    /**
     * A grass, podzol or mycelium block under a cap is drawn with its snowy sides, as under the game's own snow. One
     * saved as snowy with no snow over it (a structure or paste can leave it so) is drawn bare: its snowy model has an
     * untinted, grey top.
     */
    public static BlockState snowy(BlockGetter level, BlockPos pos, BlockState s, BlockStateModel cap) {
        if (!s.hasProperty(BlockStateProperties.SNOWY)) return s;
        if (cap != null) return s.setValue(BlockStateProperties.SNOWY, true);
        Config c = Config.get();
        // snow drawn round a plant or a post standing on it: its sides are snowy like under the game's own
        if (SnowFill.at(level, pos.above(), level.getBlockState(pos.above())) != null) return s.setValue(BlockStateProperties.SNOWY, true);
        return c.enabled && s.getValue(BlockStateProperties.SNOWY) && !level.getBlockState(pos.above()).is(BlockTags.SNOW)
            ? s.setValue(BlockStateProperties.SNOWY, false) : s;
    }

    /** Layers of the game's snow lying in the open around a cell, or -1 where none is to be seen. Sill snow. */
    public static int around(ClientLevel level, BlockPos n) {
        int layers = lying(level, n);
        for (Direction d : Direction.Plane.HORIZONTAL) layers = Math.max(layers, lying(level, n.relative(d)));
        return layers;
    }

    /** Layers of the game's snow on the ground just below a cell, sheltered or not; -1 none. */
    private static int lying(ClientLevel level, BlockPos from) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < 3; i++, p.move(Direction.DOWN)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.SNOW)) return s.getValue(SnowLayerBlock.LAYERS);
            if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return 8;
            if (!s.isAir() && !s.getCollisionShape(level, p).isEmpty()) return -1;
        }
        return -1;
    }

    /** Test aid: every pile in a box, "x y z block phase". */
    public static String describe(int x0, int y0, int z0, int x1, int y1, int z1) {
        ClientLevel level = Minecraft.getInstance().level;
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Map.Entry<Long, Pile> e : PILES.entrySet()) {
            BlockPos p = BlockPos.of(e.getKey());
            if (p.getX() < x0 || p.getX() > x1 || p.getY() < y0 || p.getY() > y1 || p.getZ() < z0 || p.getZ() > z1) continue;
            n++;
            BlockState o = level.getBlockState(p.above());
            if (o.isAir()) continue;
            b.append(String.format(" [%d %d %d %s %d over=%s room=%b]", p.getX(), p.getY(), p.getZ(),
                BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getPath(), e.getValue().phase, o, room(level, p.above())));
        }
        return n + " piles" + b;
    }

    /** Test aid: for blocks in a box that could carry snow but do not, why not. */
    public static String why(int x0, int y0, int z0, int x1, int y1, int z1) {
        ClientLevel level = Minecraft.getInstance().level;
        StringBuilder b = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            BlockState s = level.getBlockState(pos);
            boolean capped = capped(s);
            if (!capped && !flat(level, pos, s) || PILES.containsKey(pos.asLong())) continue;
            BlockState over = level.getBlockState(pos.above());
            String r;
            if (capped ? (inCell(s) ? over.is(Blocks.SNOW) : !over.isAir()) : !room(level, pos.above())) r = "over " + BuiltInRegistries.BLOCK.getKey(over.getBlock()).getPath();
            else if (exposed(level, s, pos)) r = "open";
            else if (drift(level, pos, s) == null) r = "nodrift";
            else if (!roofed(level, pos)) r = "trees";
            else r = "cold?";
            if (r.startsWith("over") && !capped) continue;
            b.append(String.format(" [%d %d %d %s %s]", pos.getX(), pos.getY(), pos.getZ(), BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), r));
        }
        return b.length() == 0 ? null : b.toString();
    }

    public static int phase(BlockPos pos) {
        Pile p = PILES.get(pos.asLong());
        return p == null ? -1 : p.phase;
    }

    /** A block changed on the client: new fences and fresh snow start bare, a used or broken one sheds. */
    public static void changed(BlockPos pos, BlockState old, BlockState now) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long key = pos.asLong();
        if (old.getBlock() != now.getBlock()) {
            Pile gone = PILES.remove(key);
            if (gone != null && gone.phase > 0) {
                shed(level, pos, gone.phase);
                dirty(pos);
            }
        }
        // anything newly placed starts bare, so the scan never hands it snow at once
        if (old.getBlock() != now.getBlock() && !now.isAir() && !now.is(Blocks.SNOW) && (capped(now) || !soil(now) && flat(level, pos, now)))
            PILES.put(key, new Pile(0));
        SnowFill.changed(pos, old, now);
        // a block taken away uncovers the top below: snow builds there from nothing
        BlockPos down = pos.below();
        if (old.getBlock() != now.getBlock() && !old.isAir() && !old.is(Blocks.SNOW) && !soil(level.getBlockState(down))) {
            Pile pile = PILES.computeIfAbsent(down.asLong(), k -> new Pile(0));
            if (Block.isFaceFull(old.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), Direction.DOWN) && pile.phase > 0) {
                pile.phase = 0;
                pile.progress = 0;
                dirty(down);
            }
        }
        // a gate or trapdoor swung, a button pressed, a lever pulled: its snow falls off
        if (old.getBlock() == now.getBlock() && (toggled(old, now, BlockStateProperties.OPEN) || toggled(old, now, BlockStateProperties.POWERED)
                && (now.getBlock() instanceof ButtonBlock || now.getBlock() instanceof LeverBlock))) {
            if (!soil(now)) bare(level, pos, true);
            // a trapdoor sweeps the snow on the top under it too; a closed one in the bottom half had none to show
            if (now.getBlock() instanceof TrapDoorBlock && !soil(level.getBlockState(down)))
                bare(level, down, old.getValue(BlockStateProperties.OPEN) || old.getValue(BlockStateProperties.HALF) == Half.TOP);
        }
        // the first snow to settle beside a fence: its top starts from nothing too
        if (now.is(Blocks.SNOW) && !old.is(Blocks.SNOW))
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = pos.relative(d);
                if (capped(level.getBlockState(n))) PILES.putIfAbsent(n.asLong(), new Pile(0));
            }
    }

    /** Snow here starts over, dropping off in a puff when it could be seen. */
    private static void bare(ClientLevel level, BlockPos pos, boolean seen) {
        Pile pile = PILES.computeIfAbsent(pos.asLong(), k -> new Pile(0));
        if (pile.phase > 0) {
            if (seen) shed(level, pos, pile.phase);
            pile.phase = 0;
            dirty(pos);
        }
        pile.progress = 0;
    }

    private static boolean toggled(BlockState old, BlockState now, net.minecraft.world.level.block.state.properties.BooleanProperty p) {
        return old.hasProperty(p) && now.hasProperty(p) && old.getValue(p) != now.getValue(p);
    }

    private static void shed(ClientLevel level, BlockPos pos, int phase) {
        if (phase == 1 && !(level.getBlockState(pos).getBlock() instanceof LeavesBlock)) return;
        BlockParticleOption snow = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
        RandomSource r = level.getRandom();
        for (int i = 0; i < 12 * phase; i++)
            level.addParticle(snow, pos.getX() + r.nextDouble(), pos.getY() + (inCell(level.getBlockState(pos)) ? 0.5 : 0.9) + r.nextDouble() * 0.25, pos.getZ() + 0.35 + r.nextDouble() * 0.3, 0, 0, 0);
        for (int i = 0; i < 4 * phase; i++)
            level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + r.nextDouble(), pos.getY() + 1, pos.getZ() + r.nextDouble(),
                (r.nextDouble() - 0.5) * 0.04, 0.02, (r.nextDouble() - 0.5) * 0.04);
    }

    /** Once a second: snow falling on a pile builds it up; a heavy one settles back once the sky clears. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        if (++clock % 20 == 0) {
            walk = PILES.entrySet().iterator();
            // an unloaded section is looked through again when it comes back
            SEEN.removeIf((long k) -> !loaded(level, SectionPos.x(k), SectionPos.z(k)));
        }
        if (walk == null) return;
        double need = Math.max(20, Tune.get(Tune.SNOW_PHASE));
        RandomSource r = level.getRandom();
        if (clock % 20 == 0) SnowFill.grow(level, need);
        // a twentieth each tick: every pile once a second, never all in one tick
        for (int left = PILES.size() / 19 + 1; left > 0 && walk.hasNext(); left--) {
            Map.Entry<Long, Pile> e = walk.next();
            BlockPos pos = BlockPos.of(e.getKey());
            // the client's hasChunk always says yes
            if (!loaded(level, pos.getX() >> 4, pos.getZ() >> 4)) {
                PILES.remove(e.getKey());
                continue;
            }
            BlockState s = level.getBlockState(pos);
            boolean capped = capped(s);
            // a sheltered top whose roof went: the game's own snow takes over there
            if (!capped && (s.isAir() || sky(level, pos.above()))) {
                PILES.remove(e.getKey());
                dirty(pos);
                continue;
            }
            Pile p = e.getValue();
            boolean leaf = s.getBlock() instanceof LeavesBlock;
            double feed = level.isRaining() && Cold.at(level, pos) ? feed(level, pos, s) * rate() : 0;
            boolean falling = feed > 0;
            int most = most(level, pos, s);
            // keep step with the game's own snow out in the open beside it
            int target = leaf ? -1 : target(level, pos, s);
            if (target >= 0) target = Math.min(target, most);
            int phase = p.phase;
            if (target >= 2 && target < phase && !falling) {
                phase = target;
            } else if (leaf || falling && phase < Math.max(2, target)) {
                // builds at the pace of the game's own snow while it snows
                if (falling ? p.phase >= most : p.phase < 3) continue;
                p.progress += 20 * (0.4 + 1.2 * r.nextDouble()) * (falling ? feed : 0.5);
                if (p.progress < need) continue;
                p.progress = 0;
                // a first dusting shows only on leaves: everything else goes straight to its cap
                phase = falling && !leaf && phase == 0 ? 2 : phase + (falling ? 1 : -1);
            }
            if (phase == p.phase) continue;
            p.phase = Math.min(phase, most);
            dirty(pos);
        }
    }

    /** Snow settles several times faster in a blizzard. */
    static double rate() {
        return 1 + 3 * io.github.profetgit.letitsnow.blizzard.Blizzard.level();
    }

    public static void clear() {
        SnowFill.clear();
        PILES.clear();
        SEEN.clear();
        walk = null;
    }

//? if >=26.1 {
    /** Two crossed sheets, seen from both sides, like the game's own grass. */
    public static BlockStateModel cross(TextureAtlasSprite sprite) {
        List<BakedQuad> q = new ArrayList<>();
        var info = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), Transparency.TRANSPARENT, -1, null, 0);
        float a = 0.05f, b = 0.95f;
        for (float[] e : new float[][] {{a, a, b, b}, {a, b, b, a}}) {
            Vector3f[] p = {new Vector3f(e[0], 1, e[1]), new Vector3f(e[0], 0, e[1]), new Vector3f(e[2], 0, e[3]), new Vector3f(e[2], 1, e[3])};
            long[] uv = {UVPair.pack(sprite.getU0(), sprite.getV0()), UVPair.pack(sprite.getU0(), sprite.getV1()),
                UVPair.pack(sprite.getU1(), sprite.getV1()), UVPair.pack(sprite.getU1(), sprite.getV0())};
            q.add(new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], Direction.UP, info));
            q.add(new BakedQuad(p[3], p[2], p[1], p[0], uv[3], uv[2], uv[1], uv[0], Direction.UP, info));
        }
        return new Model(List.copyOf(q), new Material.Baked(sprite, false), 0);
    }
//?}

    /** The game's own snow, so a resource pack's snow shows on caps too. */
    public static TextureAtlasSprite snow() {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(Identifier.withDefaultNamespace("block/snow"));
    }

    public static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)
            .getSprite(Identifier.fromNamespaceAndPath(LetItSnow.ID, "block/" + name));
    }

    private static BlockStateModel build(BlockState s, int phase, int open, BlockState cover, TextureAtlasSprite top, TextureAtlasSprite side) {
        List<Box> q = new ArrayList<>();
        Block b = s.getBlock();
        if (!capped(s)) {
            List<BakedQuad> edge = new ArrayList<>();
            Box whole = new Box(0, 0, 16, 16, 16, ~open & 15, open);
            for (Direction d : Direction.Plane.HORIZONTAL)
                if ((open & 1 << d.get2DDataValue()) != 0) hem(edge, side, whole, d, 2, 2, 2);
            return new Model(List.copyOf(edge), new Material.Baked(top, false), 0, true);
        }
        if (b instanceof LeavesBlock) {
            float[] e = {0, 0, 16, 16};
            q.add(new Box(e[0] - ((open & 1 << Direction.WEST.get2DDataValue()) != 0 ? 0.2f : 0), e[1] - ((open & 1 << Direction.NORTH.get2DDataValue()) != 0 ? 0.2f : 0),
                e[2] + ((open & 1 << Direction.EAST.get2DDataValue()) != 0 ? 0.2f : 0), e[3] + ((open & 1 << Direction.SOUTH.get2DDataValue()) != 0 ? 0.2f : 0), 16, ~open & 15));
        } else if (strip(s)) {
            stripBoxes(q, s, open);
        } else if (!fence(s)) {
            ledgeBoxes(q, s, open);
        } else if (b instanceof FenceBlock) {
            box(q, 5.7f, 5.7f, 10.3f, 10.3f, 16);
            if (s.getValue(BlockStateProperties.NORTH)) box(q, 6.75f, 0, 9.25f, 5.7f, 15);
            if (s.getValue(BlockStateProperties.SOUTH)) box(q, 6.75f, 10.3f, 9.25f, 16, 15);
            if (s.getValue(BlockStateProperties.WEST)) box(q, 0, 6.75f, 5.7f, 9.25f, 15);
            if (s.getValue(BlockStateProperties.EAST)) box(q, 10.3f, 6.75f, 16, 9.25f, 15);
        } else if (b instanceof WallBlock) {
            boolean post = s.getValue(BlockStateProperties.UP);
            if (post) box(q, 3.75f, 3.75f, 12.25f, 12.25f, 16);
            float in = post ? 3.75f : 8;
            WallSide n = s.getValue(BlockStateProperties.NORTH_WALL), so = s.getValue(BlockStateProperties.SOUTH_WALL),
                w = s.getValue(BlockStateProperties.WEST_WALL), e = s.getValue(BlockStateProperties.EAST_WALL);
            if (n != WallSide.NONE) box(q, 4.75f, 0, 11.25f, in, height(n));
            if (so != WallSide.NONE) box(q, 4.75f, 16 - in, 11.25f, 16, height(so));
            if (w != WallSide.NONE) box(q, 0, 4.75f, in, 11.25f, height(w));
            if (e != WallSide.NONE) box(q, 16 - in, 4.75f, 16, 11.25f, height(e));
        } else {
            float h = s.getValue(BlockStateProperties.IN_WALL) ? 13 : 16;
            boolean alongX = s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z;
            float[][] spans = s.getValue(BlockStateProperties.OPEN) ? new float[][] {{0, 2}, {14, 16}} : new float[][] {{0, 16}};
            for (float[] a : spans) {
                if (alongX) box(q, a[0], 6.75f, a[1], 9.25f, h);
                else box(q, 6.75f, a[0], 9.25f, a[1], h);
            }
        }
        List<BakedQuad> quads = new ArrayList<>();
        // a block sits right on it: only the rim the snow can drift onto; something partly over it: none under that part
        if (cover != null) q = under(q, cover);
        for (Box b0 : q) bake(quads, phase, s.getBlock() instanceof LeavesBlock, top, side, b0);
        // smooth light, as on the game's own snow, so blocks side by side don't step in shade
        return new Model(List.copyOf(quads), new Material.Baked(top, false), 0, !(s.getBlock() instanceof LeavesBlock));
    }

    private static float height(WallSide s) {
        return s == WallSide.TALL ? 16 : 14;
    }

    /** A cap rectangle (texels, flush with the block); {@code pr}: sides on a face of the block, whose hanging edge stands {@link #PROUD} off it. */
    private record Box(float x0, float z0, float x1, float z1, float y, int skip, int pr) {
        Box(float x0, float z0, float x1, float z1, float y, int skip) {
            this(x0, z0, x1, z1, y, skip, 0);
        }

        /** A piece of this box: it keeps the proud sides it still shares with it. */
        Box cut(float nx0, float nz0, float nx1, float nz1, int nskip) {
            int keep = (nx0 == x0 ? 1 << Direction.WEST.get2DDataValue() : 0) | (nx1 == x1 ? 1 << Direction.EAST.get2DDataValue() : 0)
                | (nz0 == z0 ? 1 << Direction.NORTH.get2DDataValue() : 0) | (nz1 == z1 ? 1 << Direction.SOUTH.get2DDataValue() : 0);
            return new Box(nx0, nz0, nx1, nz1, y, nskip, pr & keep);
        }
    }

    /**
     * How far (texels) a cap's hanging edge stands off the block's side: four thousandths of a block, so it reads as
     * lying on the block. Not zero, or the two faces fight over the same depth.
     */
    static final float PROUD = 0.064f;

    /** The block standing over this one, when it could shelter part of its snow; null for open air. */
    private static BlockState over(BlockGetter level, BlockPos pos) {
        BlockState u = level.getBlockState(pos.above());
        return u.isAir() || u.is(Blocks.SNOW) ? null : u;
    }

    /** Texels under a part of the block above whose underside is closer than this over the snow's surface: sheltered. */
    private static final float CLOSE = 12;

    /**
     * Snow under the block above: where a part of it hangs close over the surface (a block sitting on a slab, a stair
     * on a stair) the texels under it stay bare; a surface covered all over keeps only a rim along its open sides, or
     * nothing when the block above rests right on it. A part a block or so higher shelters nothing: snow blows in.
     */
    private static List<Box> under(List<Box> in, BlockState above) {
        List<AABB> parts = above.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
        boolean solid = Block.isFaceFull(above.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), Direction.DOWN);
        List<Box> out = new ArrayList<>();
        for (Box b : in) {
            java.util.BitSet c = new java.util.BitSet(256);
            float gap = 99;
            if (solid) {
                c.set(0, 256);
                gap = 16 - b.y;
            } else
                for (AABB a : parts) {
                    float g = 16 + (float) a.minY * 16 - b.y;
                    if (g >= CLOSE) continue;
                    gap = Math.min(gap, g);
                    int x0 = Math.max(0, (int) Math.floor(a.minX * 16 + 0.01)), x1 = Math.min(16, (int) Math.ceil(a.maxX * 16 - 0.01));
                    int z0 = Math.max(0, (int) Math.floor(a.minZ * 16 + 0.01)), z1 = Math.min(16, (int) Math.ceil(a.maxZ * 16 - 0.01));
                    for (int x = x0; x < x1; x++) c.set(x * 16 + z0, x * 16 + z1);
                }
            if (c.isEmpty()) out.add(b);
            else if (c.cardinality() == 256) {
                if (gap > 2) out.addAll(rim(List.of(b)));
            } else out.addAll(clip(List.of(b), c));
        }
        return out;
    }

    /** Caps flush with the block above lose the texels it covers; the cut edges show. */
    private static List<Box> clip(List<Box> in, java.util.BitSet cover) {
        List<Box> out = new ArrayList<>();
        int n = 1 << Direction.NORTH.get2DDataValue(), so = 1 << Direction.SOUTH.get2DDataValue(),
            w = 1 << Direction.WEST.get2DDataValue(), e = 1 << Direction.EAST.get2DDataValue();
        for (Box b : in) {
            for (int k = 0; k < 16; k++) {
                float z0 = Math.max(b.z0, k == 0 ? -1 : k), z1 = Math.min(b.z1, k == 15 ? 17 : k + 1);
                if (z1 <= z0) continue;
                for (int i = 0; i < 16; ) {
                    if (cover.get(i * 16 + k)) {
                        i++;
                        continue;
                    }
                    int j = i;
                    while (j + 1 < 16 && !cover.get((j + 1) * 16 + k)) j++;
                    float x0 = Math.max(b.x0, i == 0 ? -1 : i), x1 = Math.min(b.x1, j == 15 ? 17 : j + 1);
                    if (x1 > x0) {
                        int skip = (x0 <= b.x0 ? b.skip & w : 0) | (x1 >= b.x1 ? b.skip & e : 0);
                        if (z0 <= b.z0) skip |= b.skip & n;
                        else if (free(cover, k - 1, i, j)) skip |= n;
                        if (z1 >= b.z1) skip |= b.skip & so;
                        else if (free(cover, k + 1, i, j)) skip |= so;
                        out.add(b.cut(x0, z0, x1, z1, skip));
                    }
                    i = j + 1;
                }
            }
        }
        // rows of the same span join into one box
        List<Box> merged = new ArrayList<>();
        for (Box b : out) {
            Box last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && last.y == b.y && last.x0 == b.x0 && last.x1 == b.x1 && last.z1 == b.z0
                && (last.skip & ~(n | so)) == (b.skip & ~(n | so)))
                merged.set(merged.size() - 1, new Box(last.x0, last.z0, last.x1, b.z1, b.y, last.skip & ~so | b.skip & so, last.pr & ~so | b.pr & so));
            else merged.add(b);
        }
        return merged;
    }

    private static boolean free(java.util.BitSet cover, int k, int i, int j) {
        if (k < 0 || k > 15) return false;
        for (int x = i; x <= j; x++) if (cover.get(x * 16 + k)) return false;
        return true;
    }
    /** How far in from an open edge snow lies under a block that sits on top. */
    private static final float RIM = 3;

    /** Under a block sitting on top: each cap keeps only a rim along its open sides, and a top flush with the block above goes. */
    private static List<Box> rim(List<Box> in) {
        List<Box> out = new ArrayList<>();
        int n = 1 << Direction.NORTH.get2DDataValue(), so = 1 << Direction.SOUTH.get2DDataValue(),
            w = 1 << Direction.WEST.get2DDataValue(), e = 1 << Direction.EAST.get2DDataValue();
        for (Box b : in) {
            boolean on = (b.skip & n) == 0, os = (b.skip & so) == 0, ow = (b.skip & w) == 0, oe = (b.skip & e) == 0;
            float zn = on ? Math.min(b.z1, b.z0 + RIM) : b.z0, zs = os ? Math.max(zn, b.z1 - RIM) : b.z1;
            // the cut edge facing in under the block is drawn
            if (on) out.add(b.cut(b.x0, b.z0, b.x1, zn, zn < b.z1 ? b.skip & ~so : b.skip));
            if (os && zs < b.z1) out.add(b.cut(b.x0, zs, b.x1, b.z1, b.skip & ~n | (on && zs <= zn ? n : 0)));
            if (zs <= zn) continue;
            int ends = (on ? n : b.skip & n) | (os ? so : b.skip & so);
            float xw = ow ? Math.min(b.x1, b.x0 + RIM) : b.x0, xe = oe ? Math.max(xw, b.x1 - RIM) : b.x1;
            if (ow) out.add(b.cut(b.x0, zn, xw, zs, (b.skip & ~(n | so | e)) | ends | (xw >= b.x1 ? b.skip & e : 0)));
            if (oe && xe < b.x1) out.add(b.cut(xe, zn, b.x1, zs, (b.skip & ~(n | so | w)) | ends | (ow && xe <= xw ? w : 0)));
        }
        return out;
    }

    /**
     * One cap per quarter of the block at the height of its surface; faces against an equal or higher quarter, or
     * against snow or a wall in the next block ({@code joined}, from {@link #edges}), are left out.
     */
    private static void ledgeBoxes(List<Box> q, BlockState s, int joined) {
        float[][] h = heights(s);
        for (int i = 0; i < 2; i++)
            for (int k = 0; k < 2; k++) {
                if (h[i][k] <= 0) continue;
                float[] edge = {i * 8, k * 8, i * 8 + 8, k * 8 + 8};
                int skip = 0, pr = 0;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int ni = i + d.getStepX(), nk = k + d.getStepZ();
                    boolean inside = ni >= 0 && ni < 2 && nk >= 0 && nk < 2;
                    if (inside && h[ni][nk] >= h[i][k] || !inside && (joined & 1 << ((i * 2 + k) * 4 + d.get2DDataValue())) != 0) skip |= 1 << d.get2DDataValue();
                    // the hanging edge stands a hair off the block's face, so it never flickers against it
                    else pr |= 1 << d.get2DDataValue();
                }
                q.add(new Box(edge[0], edge[1], edge[2], edge[3], h[i][k], skip, pr));
            }
    }

    /**
     * A strip on every top of the block's shape that nothing of the block stands over, texel by texel (a shelf's lip and
     * back are one strip, its inside stays bare), a hair proud of the cell's edges except where the same strip runs on.
     */
    private static void stripBoxes(List<Box> q, BlockState s, int joined) {
        float[][] h = new float[16][16];
        for (AABB a : s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()) {
            if (a.maxY > 1.001) continue;
            int x0 = Math.max(0, (int) Math.floor(a.minX * 16 + 0.01)), x1 = Math.min(16, (int) Math.ceil(a.maxX * 16 - 0.01));
            int z0 = Math.max(0, (int) Math.floor(a.minZ * 16 + 0.01)), z1 = Math.min(16, (int) Math.ceil(a.maxZ * 16 - 0.01));
            for (int x = x0; x < x1; x++)
                for (int z = z0; z < z1; z++) h[x][z] = Math.max(h[x][z], (float) a.maxY * 16);
        }
        int n = 1 << Direction.NORTH.get2DDataValue(), so = 1 << Direction.SOUTH.get2DDataValue(),
            w = 1 << Direction.WEST.get2DDataValue(), e = 1 << Direction.EAST.get2DDataValue();
        List<Box> rows = new ArrayList<>();
        for (int k = 0; k < 16; k++)
            for (int i = 0; i < 16; ) {
                float y = h[i][k];
                int j = i;
                while (j + 1 < 16 && h[j + 1][k] == y) j++;
                if (y > 0) {
                    float x0 = i, x1 = j + 1, z0 = k, z1 = k + 1;
                    int skip = 0;
                    if (i == 0 ? (joined & w) != 0 : h[i - 1][k] >= y) skip |= w;
                    if (j == 15 ? (joined & e) != 0 : h[j + 1][k] >= y) skip |= e;
                    if (k == 0 ? (joined & n) != 0 : above(h, k - 1, i, j, y)) skip |= n;
                    if (k == 15 ? (joined & so) != 0 : above(h, k + 1, i, j, y)) skip |= so;
                    rows.add(new Box(x0, z0, x1, z1, y, skip, ~skip & 15));
                }
                i = j + 1;
            }
        // rows of the same span join into one box
        for (Box b : rows) {
            int at = -1;
            for (int t = q.size() - 1; t >= 0; t--) {
                Box l = q.get(t);
                if (l.y == b.y && l.x0 == b.x0 && l.x1 == b.x1 && Math.abs(l.z1 - b.z0) < 0.001f && (l.skip & (w | e)) == (b.skip & (w | e)) && (l.pr & (w | e)) == (b.pr & (w | e))) {
                    at = t;
                    break;
                }
            }
            if (at < 0) q.add(b);
            else {
                Box l = q.get(at);
                q.set(at, new Box(l.x0, l.z0, l.x1, b.z1, b.y, l.skip & ~so | b.skip & so, l.pr & ~so | b.pr & so));
            }
        }
    }

    private static boolean above(float[][] h, int k, int i, int j, float y) {
        for (int x = i; x <= j; x++) if (h[x][k] < y) return false;
        return true;
    }

    private static void box(List<Box> q, float x0, float z0, float x1, float z1, float y) {
        q.add(new Box(x0, z0, x1, z1, y, 0));
    }

    /** A cap over a rectangle whose surface ends at height y: a layer of the game's snow; on leaves a hanging clump. */
    private static void bake(List<BakedQuad> q, int phase, boolean leaf, TextureAtlasSprite top, TextureAtlasSprite side, Box b) {
        // a layer as thick as the game's snow on top, its edge hanging raggedly down the sides
        float up = rise(phase), down = 2;
        float v0 = 0, v1 = up + down;
        if (leaf) {
            up = 1;
            down = phase == 1 ? 2 : 4;
            v0 = 0;
            v1 = up + down;
        }
        Vector3f from = new Vector3f(b.x0, b.y - down, b.z0), to = new Vector3f(b.x1, b.y + up, b.z1);
        int out = b.pr & ~b.skip;
        Vector3f lid = new Vector3f(b.x0 - ((out & 1 << Direction.WEST.get2DDataValue()) != 0 ? PROUD : 0), from.y, b.z0 - ((out & 1 << Direction.NORTH.get2DDataValue()) != 0 ? PROUD : 0));
        Vector3f lidTo = new Vector3f(b.x1 + ((out & 1 << Direction.EAST.get2DDataValue()) != 0 ? PROUD : 0), to.y, b.z1 + ((out & 1 << Direction.SOUTH.get2DDataValue()) != 0 ? PROUD : 0));
        if (phase != FRILL) face(q, top, leaf || phase == 1 ? Transparency.TRANSPARENT : Transparency.NONE, lid, lidTo, Direction.UP, new CuboidFace.UVs(in(b.x0), in(b.z0), in(b.x1), in(b.z1)));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((b.skip & 1 << d.get2DDataValue()) != 0) continue;
            boolean x = d.getAxis() == Direction.Axis.Z;
            CuboidFace.UVs uv = new CuboidFace.UVs(in(x ? b.x0 : b.z0), v0, in(x ? b.x1 : b.z1), v1);
            if ((b.pr & 1 << d.get2DDataValue()) != 0) {
                proud(q, side, b, d, up, down);
                continue;
            }
            face(q, side, Transparency.TRANSPARENT, from, to, d, uv);
            if (leaf) {
                // seen from inside through the leaves: the same edge facing back in
                float at = d == Direction.NORTH ? b.z0 : d == Direction.SOUTH ? b.z1 : d == Direction.WEST ? b.x0 : b.x1;
                Vector3f f = x ? new Vector3f(b.x0, from.y, at) : new Vector3f(at, from.y, b.z0);
                Vector3f t = x ? new Vector3f(b.x1, to.y, at) : new Vector3f(at, to.y, b.z1);
                face(q, side, Transparency.TRANSPARENT, f, t, d.getOpposite(), uv);
            }
        }
        // leaves let you see the snow from below
        if (leaf && phase != FRILL)
            face(q, top, Transparency.TRANSPARENT, new Vector3f(b.x0, b.y, b.z0), new Vector3f(b.x1, b.y + up, b.z1), Direction.DOWN,
                new CuboidFace.UVs(in(b.x0), in(b.z0), in(b.x1), in(b.z1)));
    }

    /**
     * A side on the block's own face: the snow's edge above the surface lies flush, as the game's snow layer does; the
     * hanging part stands {@link #PROUD} off the face below it (a step too thin to see).
     */
    private static void proud(List<BakedQuad> q, TextureAtlasSprite side, Box b, Direction d, float up, float down) {
        boolean x = d.getAxis() == Direction.Axis.Z;
        float lo = x ? b.x0 : b.z0, hi = x ? b.x1 : b.z1;
        float at = d == Direction.NORTH ? b.z0 : d == Direction.SOUTH ? b.z1 : d == Direction.WEST ? b.x0 : b.x1;
        // edge and drip are one face: split in two, a distant view showed a line between them
        hem(q, side, b, d, up, down, up);
    }

    /** The hanging part of {@link #proud} alone. */
    private static void hem(List<BakedQuad> q, TextureAtlasSprite side, Box b, Direction d, float up, float down, float lap) {
        boolean x = d.getAxis() == Direction.Axis.Z;
        float lo = x ? b.x0 : b.z0, hi = x ? b.x1 : b.z1;
        // corners: run on to meet the hanging edge of the next proud side
        Direction a = x ? Direction.WEST : Direction.NORTH, c = a.getOpposite();
        float plo = (b.pr & 1 << a.get2DDataValue()) != 0 && (b.skip & 1 << a.get2DDataValue()) == 0 ? lo - PROUD : lo;
        float phi = (b.pr & 1 << c.get2DDataValue()) != 0 && (b.skip & 1 << c.get2DDataValue()) == 0 ? hi + PROUD : hi;
        boolean pos = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        float at = d == Direction.NORTH ? b.z0 : d == Direction.SOUTH ? b.z1 : d == Direction.WEST ? b.x0 : b.x1;
        float out = at + (pos ? PROUD : -PROUD);
        // hanging edge, off the face; under the game's own snow it laps up over its edge so no slit shows
        face(q, side, Transparency.TRANSPARENT, box3(x, plo, phi, b.y - down, b.y + lap, out, out, true), box3(x, plo, phi, b.y - down, b.y + lap, out, out, false), d,
            new CuboidFace.UVs(in(plo), up - lap, in(phi), up + down));
    }

    /** A corner of a box given along a side (a: along it, n: across it); from = the low corner, else the high one. */
    private static Vector3f box3(boolean alongX, float a0, float a1, float y0, float y1, float n0, float n1, boolean from) {
        return alongX ? (from ? new Vector3f(a0, y0, n0) : new Vector3f(a1, y1, n1)) : (from ? new Vector3f(n0, y0, a0) : new Vector3f(n1, y1, a1));
    }

    private static float in(float u) {
        return Math.max(0, Math.min(16, u));
    }

    static void face(List<BakedQuad> q, TextureAtlasSprite sprite, Transparency t, Vector3f from, Vector3f to, Direction d, CuboidFace.UVs uv) {
        face(q, sprite, t, from, to, d, uv, Quadrant.R0);
    }

    /** One face of a box (corners in texels), its texture turned by {@code turn}. */
    public static void face(List<BakedQuad> q, TextureAtlasSprite sprite, Transparency t, Vector3f from, Vector3f to, Direction d, CuboidFace.UVs uv, Quadrant turn) {
//? if >=26.1 {
        BakedQuad.MaterialInfo info = BakedQuad.MaterialInfo.of(new Material.Baked(sprite, false), t, -1, null, 0);
        q.add(FaceBakery.bakeQuad(PLAIN, from, to, uv, turn, info, d, BlockModelRotation.IDENTITY, null));
//?} else {
/*        var side = new net.minecraft.client.renderer.block.model.BlockElementFace(null, -1, "",
            new net.minecraft.client.renderer.block.model.BlockFaceUV(new float[] {uv.u0(), uv.v0(), uv.u1(), uv.v1()}, turn.degrees()));
        q.add(new net.minecraft.client.renderer.block.model.FaceBakery().bakeQuad(from, to, side, sprite, d,
            net.minecraft.client.resources.model.BlockModelRotation.X0_Y0, null, true));
*///?}
    }

//? if >=26.1 {
    record Model(List<BakedQuad> quads, Material.Baked particle, int flags, boolean ao) implements BlockStateModel, BlockStateModelPart {
        Model(List<BakedQuad> quads, Material.Baked particle, int flags) {
            this(quads, particle, flags, false);
        }

        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> out) {
            out.add(this);
        }

        @Override
        public List<BakedQuad> getQuads(Direction cull) {
            return cull == null ? quads : List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return ao;
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        public int materialFlags() {
            return flags;
        }
    }
//?} else {
/*    public record Model(List<BakedQuad> quads, Material.Baked particle, int flags, boolean ao) implements BlockStateModel {
        Model(List<BakedQuad> quads, Material.Baked particle, int flags) {
            this(quads, particle, flags, false);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction cull, RandomSource random) {
            return cull == null ? quads : List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return ao;
        }

        @Override
        public boolean isGui3d() {
            return false;
        }

        @Override
        public boolean usesBlockLight() {
            return false;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle.sprite();
        }

        @Override
        public net.minecraft.client.renderer.block.model.ItemTransforms getTransforms() {
            return net.minecraft.client.renderer.block.model.ItemTransforms.NO_TRANSFORMS;
        }

        @Override
        public net.minecraft.client.renderer.block.model.ItemOverrides getOverrides() {
            return net.minecraft.client.renderer.block.model.ItemOverrides.EMPTY;
        }
    }
*///?}
}
