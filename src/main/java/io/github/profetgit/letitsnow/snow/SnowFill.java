package io.github.profetgit.letitsnow.snow;

import net.minecraft.world.level.BlockAndLightGetter;
import org.joml.Vector3fc;
import org.joml.Vector3f;
import net.minecraft.util.RandomSource;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import java.util.List;
import java.util.ArrayList;
import io.github.profetgit.letitsnow.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Snow around thin blocks: a fence, flower or tuft of grass standing in snow gets snow drawn into its own space, as deep
 * as the snow beside it. Only in the chunk mesh; the world is not changed. Runs on mesher threads.
 */
public final class SnowFill {
    /**
     * Flower beds (pink petals, wildflowers) lay some of their petals exactly level with a snow layer's top, and the two
     * flicker. In snow the whole bed is drawn standing on top of it, so nothing shares a level.
     */
    public static BlockStateModel lifted(BlockAndLightGetter level, BlockPos pos, BlockState state, BlockStateModel model) {
        BlockState snow = state.getBlock() instanceof FlowerBedBlock ? at(level, pos, state) : null;
        if (snow == null) return model;
        float rise = snow != null ? snow.getValue(SnowLayerBlock.LAYERS) / 8f : 0.125f;
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(state.getSeed(pos)), parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (BakedQuad q : part.getQuads(null)) quads.add(up(q, rise));
            for (Direction d : Direction.values())
                for (BakedQuad q : part.getQuads(d)) quads.add(up(q, rise));
        }
        return new SnowCaps.Model(List.copyOf(quads), model.particleMaterial(), model.materialFlags(), false);
    }

    private static BakedQuad up(BakedQuad q, float rise) {
        return new BakedQuad(up(q.position0(), rise), up(q.position1(), rise), up(q.position2(), rise), up(q.position3(), rise),
            q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), q.materialInfo());
    }

    private static Vector3f up(Vector3fc v, float rise) {
        return new Vector3f(v.x(), v.y() + rise, v.z());
    }

    private static Boolean shown, iced;

    private SnowFill() {}

    /** Newly placed thin blocks: no snow round them until enough has fallen. The value is how much has. */
    private static final java.util.Map<Long, Double> BARE = new java.util.concurrent.ConcurrentHashMap<>();

    static void changed(BlockPos pos, BlockState old, BlockState now) {
        if (old.getBlock() == now.getBlock()) return;
        // put into the game's own snow, that snow stays round it
        if (cap(now) > 0 && !old.is(Blocks.SNOW)) BARE.put(pos.asLong(), 0.0);
        else BARE.remove(pos.asLong());
    }

    /**
     * The model to draw the fill with, where the whole layer would not do: round a glass pane only on the side the snow is,
     * never behind it indoors; round a thing that stands on the cell's edge only its top, so no faces lie in one plane and flicker.
     */
    public static BlockStateModel shape(BlockGetter level, BlockPos pos, BlockState state, BlockState snow, BlockStateModel whole) {
        Block b = state.getBlock();
        float h = snow.getValue(SnowLayerBlock.LAYERS) * 2;
        List<BakedQuad> q = new ArrayList<>();
        if (b instanceof IronBarsBlock && b != Blocks.IRON_BARS) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = pos.relative(d);
                if (state.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(d)) || !level.getBlockState(n).is(Blocks.SNOW)) continue;
                boolean positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                float from = positive ? 9 : 0, to = positive ? 16 : 7;
                if (d.getAxis() == Direction.Axis.X) slab(q, from, 0, to, 16, h, true);
                else slab(q, 0, from, 16, to, h, true);
            }
        } else if (b instanceof TrapDoorBlock && state.getValue(BlockStateProperties.OPEN)) {
            // the standing plate's back and ends lie in the cell's own faces: no snow face there, or the two flicker
            Direction plate = state.getValue(TrapDoorBlock.FACING).getOpposite();
            slab(q, 0, 0, 16, 16, h, false);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (d == plate) continue;
                float x0 = 0, z0 = 0, x1 = 16, z1 = 16;
                if (d != plate.getOpposite()) {
                    if (plate == Direction.NORTH) z0 = 3;
                    else if (plate == Direction.SOUTH) z1 = 13;
                    else if (plate == Direction.WEST) x0 = 3;
                    else x1 = 13;
                }
                side(q, x0, z0, x1, z1, h, d);
            }
        } else return whole;
        return new SnowCaps.Model(List.copyOf(q), new net.minecraft.client.resources.model.sprite.Material.Baked(SnowCaps.snow(), false), 0, true);
    }

    private static void slab(List<BakedQuad> q, float x0, float z0, float x1, float z1, float h, boolean sides) {
        Vector3f from = new Vector3f(x0, 0, z0), to = new Vector3f(x1, h, z1);
        var top = SnowCaps.snow();
        var solid = com.mojang.blaze3d.platform.Transparency.NONE;
        SnowCaps.face(q, top, solid, from, to, Direction.UP, new net.minecraft.client.resources.model.cuboid.CuboidFace.UVs(x0, z0, x1, z1));
        if (sides) for (Direction d : Direction.Plane.HORIZONTAL) side(q, x0, z0, x1, z1, h, d);
    }

    private static void side(List<BakedQuad> q, float x0, float z0, float x1, float z1, float h, Direction d) {
        boolean alongX = d.getAxis() == Direction.Axis.Z;
        SnowCaps.face(q, SnowCaps.snow(), com.mojang.blaze3d.platform.Transparency.NONE, new Vector3f(x0, 0, z0), new Vector3f(x1, h, z1), d,
            new net.minecraft.client.resources.model.cuboid.CuboidFace.UVs(alongX ? x0 : z0, 16 - h, alongX ? x1 : z1, 16));
    }

    /** Once a second. */
    static void grow(net.minecraft.client.multiplayer.ClientLevel level, double need) {
        if (!level.isRaining()) return;
        for (var e : BARE.entrySet()) {
            BlockPos pos = BlockPos.of(e.getKey());
            if (!Cold.at(level, pos)) continue;
            double fallen = e.getValue() + 20 * (0.4 + 1.2 * level.getRandom().nextDouble()) * SnowCaps.rate();
            if (fallen < need) e.setValue(fallen);
            else {
                BARE.remove(e.getKey());
                SnowCaps.dirty(pos);
                SnowCaps.dirty(pos.below());
            }
        }
    }

    static void clear() {
        BARE.clear();
    }

    /** The snow to draw along with this block, or null. */
    public static BlockState at(BlockGetter level, BlockPos pos, BlockState state) {
        int cap = cap(state);
        if (cap == 0 || !state.getFluidState().isEmpty() || BARE.containsKey(pos.asLong())) return null;
        Config c = Config.get();
        if (!c.enabled || !c.snowFill) return null;
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int near = 0, found = 0, sum = 0;
        // two blocks out, so the middle of a flower patch or a fence corner fills too
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int far = Math.abs(dx) + Math.abs(dz);
                if (far == 0 || far > 2) continue;
                BlockState n = level.getBlockState(p.setWithOffset(pos, dx, 0, dz));
                if (!n.is(Blocks.SNOW)) continue;
                int weight = far == 1 ? 2 : 1;
                if (far == 1) near++;
                found += weight;
                sum += weight * n.getValue(SnowLayerBlock.LAYERS);
            }
        }
        if (near == 0 && found < 2) return null;
        int layers = Math.max(1, Math.min(cap, (sum + found / 2) / found));
        return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
    }

    /** Deepest fill for a block; 0: never filled. Small plants keep their heads out. */
    private static int cap(BlockState s) {
        Block b = s.getBlock();
        // things hung on a wall or up in their cell leave its floor free: the snow lies under them
        if (b instanceof ButtonBlock || b instanceof LeverBlock) return s.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.FLOOR ? 0 : 3;
        if (b instanceof TrapDoorBlock) return s.getValue(BlockStateProperties.OPEN) || s.getValue(BlockStateProperties.HALF) == Half.TOP ? 3 : 0;
        if (b instanceof WallSignBlock || b instanceof WallHangingSignBlock || b instanceof WallTorchBlock || b instanceof RedstoneWallTorchBlock
            || b instanceof LadderBlock) return 3;
        if (b instanceof LilyPadBlock) return 0;
        if (b instanceof VegetationBlock) return 3;
        if (b instanceof TorchBlock) return 3;
        if (b instanceof FenceBlock || b instanceof FenceGateBlock || b instanceof WallBlock || b instanceof IronBarsBlock
            || b instanceof StandingSignBlock || b instanceof LanternBlock || b instanceof SugarCaneBlock) return 7;
        return 0;
    }

    /** Re-meshes the world when the setting is switched. */
    public static void tick(Minecraft mc) {
        Config c = Config.get();
        boolean on = c.enabled && c.snowFill;
        if (iced != null && iced != (c.enabled && c.icicles) && mc.level != null) mc.levelExtractor.allChanged();
        iced = c.enabled && c.icicles;
        if (shown != null && shown != on && mc.level != null) mc.levelExtractor.allChanged();
        shown = on;
    }
}
