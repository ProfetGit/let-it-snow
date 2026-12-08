package io.github.profetgit.letitsnow.snow;

import net.minecraft.world.level.BlockAndLightGetter;
import io.github.profetgit.letitsnow.winter.Winter;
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
        // winter everywhere's snow lies in the plant's cell without any snow block beside it
        if (snow == null && !(state.getBlock() instanceof FlowerBedBlock && Winter.lies(level, pos.below()))) return model;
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

    /** The snow to draw along with this block, or null. */
    public static BlockState at(BlockGetter level, BlockPos pos, BlockState state) {
        int cap = cap(state.getBlock());
        if (cap == 0 || !state.getFluidState().isEmpty()) return null;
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
    private static int cap(Block b) {
        if (b instanceof LilyPadBlock) return 0;
        if (b instanceof VegetationBlock) return 3;
        if (b instanceof TorchBlock) return b instanceof WallTorchBlock || b instanceof RedstoneWallTorchBlock ? 0 : 3;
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
