package io.github.profetgit.letitsnow.mixin.compat;

//? if <1.21 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.snow.Meshing;
import io.github.profetgit.letitsnow.snow.Quads;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

// The snow fill (see SnowFillMixin) in Sodium 0.5 and Embeddium, which draw whatever their context was last handed.
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false, priority = 1500)
public abstract class SodiumSnowOldMixin {
    // signs are drawn by their block entity, the snow on and around them by the mesher
    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape let_it_snow$signs(BlockState state, Operation<RenderShape> original) {
        return state.getBlock() instanceof SignBlock ? RenderShape.MODEL : original.call(state);
    }

    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = false,
        target = "Lme/jellysquid/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;renderModel(Lme/jellysquid/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderContext;Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;)V"))
    private void let_it_snow$snow(@Coerce Object renderer, @Coerce Object context, @Coerce Object buffers, Operation<Void> original) {
        Quads.meshed = true;
        // the slice is read from the context, never captured: Forge can't compute stack frames that hold Embeddium's WorldSlice
        BlockPos cell = ((BlockPos) let_it_snow$read(context, "pos")).immutable();
        List<Object[]> puts = new ArrayList<>();
        boolean replaced = Meshing.cell((BlockAndTintGetter) let_it_snow$read(context, "world"), cell,
            (BlockState) let_it_snow$read(context, "state"), Minecraft.getInstance().getBlockRenderer()::getBlockModel,
            (pos, state, model) -> puts.add(new Object[] {pos.immutable(), state, model}));
        if (!replaced) original.call(renderer, context, buffers);
        for (Object[] put : puts) {
            let_it_snow$hand(context, cell, (BlockPos) put[0], (BlockState) put[1], (BakedModel) put[2]);
            original.call(renderer, context, buffers);
        }
    }

    @Unique
    private static Object let_it_snow$read(Object context, String name) {
        try {
            return context.getClass().getMethod(name).invoke(context);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // Sodium: update(pos, origin, state, model, seed). Embeddium adds Forge's model data and the layer to draw in.
    @Unique
    private static void let_it_snow$hand(Object context, BlockPos cell, BlockPos pos, BlockState state, BakedModel model) {
        BlockPos origin = new BlockPos(SectionPos.sectionRelative(cell.getX()) + pos.getX() - cell.getX(),
            SectionPos.sectionRelative(cell.getY()) + pos.getY() - cell.getY(),
            SectionPos.sectionRelative(cell.getZ()) + pos.getZ() - cell.getZ());
        try {
            Method update = Arrays.stream(context.getClass().getMethods()).filter(m -> m.getName().equals("update")).findFirst().orElseThrow();
            if (update.getParameterCount() == 5) {
                // Sodium takes the layer from the block state: ours say which they need
                BlockState as = model instanceof SnowCaps.Model m
                    ? (m.flags() != 0 ? net.minecraft.world.level.block.Blocks.ICE : net.minecraft.world.level.block.Blocks.GLASS).defaultBlockState()
                    : state;
                update.invoke(context, pos, origin, as, model, state.getSeed(pos));
            } else {
                RenderType type = !(model instanceof SnowCaps.Model m) ? ItemBlockRenderTypes.getChunkRenderType(state)
                    : m.flags() != 0 ? RenderType.translucent() : RenderType.cutoutMipped();
                Object data = update.getParameterTypes()[5].getField("EMPTY").get(null);
                update.invoke(context, pos, origin, state, model, state.getSeed(pos), data, type);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
*///?} else {
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
public abstract class SodiumSnowOldMixin {}
//?}
