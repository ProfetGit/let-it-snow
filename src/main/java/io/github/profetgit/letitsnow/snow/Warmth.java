package io.github.profetgit.letitsnow.snow;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.fx.Decals;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Fires keep a patch clear: thin snow around a lit campfire, furnace or fire is not drawn, the ground there shows damp
 * with a wisp of steam now and then, and icicles nearby drip. Only the picture changes; the world is not touched.
 */
public final class Warmth {
    private static final int RANGE = 24, HEIGHT = 8, SIDE = 2 * RANGE + 1;
    /** Cells whose thin snow has melted; the mesher threads read the latest whole set. */
    private static volatile LongOpenHashSet melted = new LongOpenHashSet();
    private static final Long2FloatOpenHashMap SOURCES = new Long2FloatOpenHashMap();
    private static int slice, wait;
    /** Cells the fires will have cleared, nearest first, per fire. */
    private static final List<List<BlockPos>> ORDER = new ArrayList<>();
    /** Ticks between two blocks melting round one fire. */
    private static final int PACE = 16;
    private static boolean on;

    private Warmth() {}

    /** How far this block keeps snow away, in blocks; 0: no fire. */
    private static float reach(BlockState s) {
        if (s.getBlock() instanceof CampfireBlock) return s.getValue(CampfireBlock.LIT) ? s.is(Blocks.SOUL_CAMPFIRE) ? 2.2f : 2.8f : 0;
        if (s.getBlock() instanceof AbstractFurnaceBlock) return s.getValue(AbstractFurnaceBlock.LIT) ? 1.8f : 0;
        return s.getBlock() instanceof BaseFireBlock ? 2.2f : 0;
    }

    /** The thin snow in this cell is gone (the mesher leaves it out). */
    public static boolean melted(BlockPos pos, BlockState state) {
        return state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1 && melted.contains(pos.asLong());
    }

    public static boolean at(BlockPos pos) {
        return melted.contains(pos.asLong());
    }

    /** The ground's top face, to be drawn one block down from a melted cell: the snow had hidden it. */
    public static BlockStateModel floor(BlockState ground, BlockPos below, BlockStateModel model) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(ground.getSeed(below)), parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (BakedQuad q : part.getQuads(Direction.UP)) quads.add(q);
            for (BakedQuad q : part.getQuads(null)) if (q.direction() == Direction.UP) quads.add(q);
        }
        return new SnowCaps.Model(List.copyOf(quads), model.particleMaterial(), model.materialFlags(), false);
    }

    /** The ground beside the fire loses its snowy sides. */
    public static BlockState thawed(BlockState ground) {
        return ground.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY)
            ? ground.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY, false) : ground;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        Config c = Config.get();
        boolean now = c.enabled && c.warmth;
        if (!now) {
            if (on) {
                on = false;
                SOURCES.clear();
                ORDER.clear();
                melted = new LongOpenHashSet();
                mc.levelExtractor.allChanged();
            }
            return;
        }
        on = true;
        BlockPos me = mc.player.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean changed = false;
        // a strip of the area a tick, the whole of it about once a second
        for (int n = 0; n < 3; n++, slice = (slice + 1) % SIDE) {
            int x = me.getX() - RANGE + slice;
            for (int z = me.getZ() - RANGE; z <= me.getZ() + RANGE; z++) {
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = me.getY() - HEIGHT; y <= me.getY() + HEIGHT; y++) {
                    float r = reach(level.getBlockState(p.set(x, y, z)));
                    if (r > 0) changed |= SOURCES.put(p.asLong(), r) != r;
                }
            }
        }
        // fires gone out are dropped at once
        for (var it = SOURCES.long2FloatEntrySet().iterator(); it.hasNext(); ) {
            Long2FloatMap.Entry e = it.next();
            BlockPos at = BlockPos.of(e.getLongKey());
            if (Math.abs(at.getX() - me.getX()) > 64 || Math.abs(at.getZ() - me.getZ()) > 64 || reach(level.getBlockState(at)) == 0) {
                it.remove();
                changed = true;
            }
        }
        if (changed) rebuild(mc);
        if (--wait <= 0) {
            wait = PACE;
            spread(mc);
        }
        steam(level, mc);
    }

    /** The fires changed: plan which blocks each clears, and let go at once of what none of them holds any more. */
    private static void rebuild(Minecraft mc) {
        ORDER.clear();
        LongOpenHashSet all = new LongOpenHashSet();
        for (Long2FloatMap.Entry e : SOURCES.long2FloatEntrySet()) {
            BlockPos at = BlockPos.of(e.getLongKey());
            float r = e.getFloatValue();
            int out = Mth.ceil(r) + 1;
            List<BlockPos> cells = new ArrayList<>();
            for (int dx = -out; dx <= out; dx++)
                for (int dz = -out; dz <= out; dz++)
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos cell = at.offset(dx, dy, dz);
                        // a ragged edge, the same every time
                        double jitter = Math.floorMod(Mth.getSeed(cell), 100L) / 100.0 - 0.5;
                        if (Math.hypot(dx, dz) <= r + jitter * 0.9) cells.add(cell);
                    }
            cells.sort(java.util.Comparator.comparingDouble(c -> c.distSqr(at) + Math.floorMod(Mth.getSeed(c), 100L) / 60.0));
            ORDER.add(cells);
            for (BlockPos c : cells) all.add(c.asLong());
        }
        LongOpenHashSet kept = new LongOpenHashSet(melted);
        kept.retainAll(all);
        publish(mc, kept);
    }

    /** One more block round each fire. */
    private static void spread(Minecraft mc) {
        LongOpenHashSet next = null;
        ClientLevel level = mc.level;
        for (List<BlockPos> cells : ORDER)
            for (BlockPos c : cells) {
                if ((next == null ? melted : next).contains(c.asLong())) continue;
                if (next == null) next = new LongOpenHashSet(melted);
                next.add(c.asLong());
                // only a block with snow to lose takes a turn
                if (level.getBlockState(c).is(Blocks.SNOW)) break;
            }
        if (next != null) publish(mc, next);
    }

    private static void publish(Minecraft mc, LongOpenHashSet set) {
        LongOpenHashSet old = melted;
        melted = set;
        LongOpenHashSet moved = new LongOpenHashSet(set);
        moved.removeAll(old);
        for (long cell : old) if (!set.contains(cell)) moved.add(cell);
        LongOpenHashSet sections = new LongOpenHashSet();
        for (long cell : moved)
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 0; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos at = BlockPos.of(cell).offset(dx, dy, dz);
                        if (sections.add(net.minecraft.core.SectionPos.asLong(at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4)))
                            mc.levelExtractor.setSectionDirty(at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4);
                    }
    }

    /** The sides of thin snow facing a melted block: the game left them out, thinking its neighbour covered them. */
    public static BlockStateModel edge(BlockPos pos, BlockState snow, BlockStateModel model) {
        LongOpenHashSet set = melted;
        if (set.isEmpty() || !snow.is(Blocks.SNOW) || snow.getValue(SnowLayerBlock.LAYERS) != 1) return null;
        List<BakedQuad> quads = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!set.contains(BlockPos.asLong(pos.getX() + d.getStepX(), pos.getY(), pos.getZ() + d.getStepZ()))) continue;
            if (quads == null) quads = new ArrayList<>();
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(snow.getSeed(pos)), parts);
            for (BlockStateModelPart part : parts) quads.addAll(part.getQuads(d));
        }
        return quads == null ? null : new SnowCaps.Model(List.copyOf(quads), model.particleMaterial(), model.materialFlags(), false);
    }

    /** Wisps off the damp ground, and drops off icicles by the fire. */
    private static void steam(ClientLevel level, Minecraft mc) {
        LongOpenHashSet set = melted;
        if (set.isEmpty()) return;
        RandomSource random = level.getRandom();
        for (long cell : set) {
            BlockPos at = BlockPos.of(cell);
            if (random.nextInt(500) == 0 && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)
                && (level.getBlockState(at).isAir() || melted(at, level.getBlockState(at))))
                level.addParticle(ParticleTypes.WHITE_SMOKE, at.getX() + random.nextDouble(), at.getY() + 0.05, at.getZ() + random.nextDouble(), 0, 0.012, 0);
        }
        for (Long2FloatMap.Entry e : SOURCES.long2FloatEntrySet()) {
            if (random.nextInt(4) != 0) continue;
            BlockPos at = BlockPos.of(e.getLongKey()).offset(random.nextInt(9) - 4, random.nextInt(5), random.nextInt(9) - 4);
            if (Icicles.phase(at) > 0)
                level.addParticle(ParticleTypes.DRIPPING_WATER, at.getX() + random.nextDouble(), at.getY() + 0.5, at.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }

    /** A darker, wet look on the ground the snow has left. */
    public static void submit(RenderPass pass) {
        LongOpenHashSet set = melted;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (set.isEmpty() || level == null || pass.camera == null) return;
        List<BlockPos> wet = new ArrayList<>();
        for (long cell : set) {
            BlockPos at = BlockPos.of(cell);
            if (at.distToCenterSqr(pass.cam) > 40 * 40) continue;
            BlockState here = level.getBlockState(at);
            if ((here.isAir() || melted(at, here)) && level.getBlockState(at.below()).isSolidRender()) wet.add(at);
        }
        if (wet.isEmpty()) return;
        Decals.batch(pass, quads -> {
            for (BlockPos at : wet) quads.rect(at.getX(), at.getY() + 0.002, at.getZ(), at.getX() + 1, at.getZ() + 1, 0x38101828);
        });
    }

    public static void clear() {
        SOURCES.clear();
        ORDER.clear();
        melted = new LongOpenHashSet();
    }
}
