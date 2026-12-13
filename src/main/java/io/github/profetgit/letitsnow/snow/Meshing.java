package io.github.profetgit.letitsnow.snow;

//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Function;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

// What SnowFillMixin meshes into one cell before 26.1, where the render layer is the caller's to choose.
public final class Meshing {
    private final BlockAndTintGetter level;
    private final BlockRenderDispatcher renderer;
    private final PoseStack pose;
    private final Function<RenderType, VertexConsumer> layers;
    private final RandomSource random = RandomSource.create();

    private Meshing(BlockAndTintGetter level, BlockRenderDispatcher renderer, PoseStack pose, Function<RenderType, ? extends VertexConsumer> layers) {
        this.level = level;
        this.renderer = renderer;
        this.pose = pose;
        this.layers = layers::apply;
    }

    private BakedModel model(BlockState state) {
        return renderer.getBlockModel(state);
    }

    private void put(BlockPos pos, BlockState state, BakedModel model) {
        RenderType type = !(model instanceof SnowCaps.Model m) ? ItemBlockRenderTypes.getChunkRenderType(state)
            : m.flags() != 0 ? RenderType.translucent() : RenderType.cutoutMipped();
        pose.pushPose();
        // counted from the meshed section's floor: a cell above or below may lie in the next one
        pose.translate(SectionPos.sectionRelative(pos.getX()), pos.getY() - section, SectionPos.sectionRelative(pos.getZ()));
        renderer.getModelRenderer().tesselateBlock(level, model, state, pos, pose, layers.apply(type), true, random,
            state.getSeed(pos), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private int section;

    // True: the block itself is drawn here, in another look, and the game must not draw it as well.
    public static boolean draw(BlockAndTintGetter level, BlockPos pos, BlockState state, BlockRenderDispatcher renderer, PoseStack pose,
            Function<RenderType, ? extends VertexConsumer> layers) {
        Quads.meshed = true;
        Meshing to = new Meshing(level, renderer, pose, layers);
        to.section = (pos.getY() >> 4) * 16;
        return cell(level, pos, state, to::model, to::put);
    }

    public interface Put {
        void put(BlockPos pos, BlockState state, BakedModel model);
    }

    public static boolean cell(BlockAndTintGetter level, BlockPos pos, BlockState state,
            Function<BlockState, BakedModel> models, Put to) {
        if (Warmth.melted(pos, state)) {
            BlockState ground = Warmth.thawed(level.getBlockState(pos.below()));
            to.put(pos.below(), ground, Warmth.floor(ground, pos.below(), models.apply(ground)));
            return true;
        }
        BlockState real = state;
        if (Warmth.at(pos.above())) state = Warmth.thawed(state);
        BakedModel model = models.apply(state);
        BlockState winter = SnowCaps.layer(level, pos, state);
        BakedModel cap = SnowCaps.at(level, pos, state);
        BlockState shown = winter == null ? SnowCaps.snowy(level, pos, state, cap) : Cold.under(state);
        BakedModel drawn = shown != state ? models.apply(shown) : SnowFill.lifted(level, pos, state, model);
        boolean replaced = shown != real || drawn != models.apply(shown);
        if (replaced) to.put(pos, shown, drawn);
        BakedModel rim = Warmth.edge(pos, state, model);
        if (rim != null) to.put(pos, state, rim);
        if (winter != null) to.put(pos.above(), winter,
            SnowFill.shape(level, pos.above(), level.getBlockState(pos.above()), winter, models.apply(winter)));
        BlockState snowState = Blocks.SNOW.defaultBlockState();
        BakedModel ice = Icicles.at(pos);
        if (ice != null) to.put(pos.below(), snowState, ice);
        BlockState snow = SnowFill.at(level, pos, state);
        if (snow != null && !Warmth.at(pos)) to.put(pos, snow, SnowFill.shape(level, pos, state, snow, models.apply(snow)));
        BakedModel sill = SillSnow.at(level, pos, state);
        if (sill != null) to.put(pos, snowState, sill);
        // lit from the open air above it (or its own cell under a block)
        if (cap != null) {
            BlockPos lit = SnowCaps.light(level, pos);
            if (lit.getY() == pos.getY()) to.put(lit, snowState, cap);
            else {
                SnowCaps.Split parts = SnowCaps.split(cap);
                if (parts.high() != null) to.put(lit, snowState, parts.high());
                if (parts.low() != null) to.put(pos, snowState, parts.low());
            }
        }
        return replaced;
    }
}
*///?}
