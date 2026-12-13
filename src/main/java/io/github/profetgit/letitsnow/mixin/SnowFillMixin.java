package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.snow.SnowFill;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla's mesher: after a thin block standing in snow, the snow around it is meshed into the same cell. */
@Mixin(value = SectionCompiler.class, priority = 1500)
public abstract class SnowFillMixin {
    @Shadow @Final private BlockStateModelSet blockModelSet;

    //? if neoforge {
    /*@WrapOperation(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;", require = 0, at = @At(value = "INVOKE",
    *///?} else {
    @WrapOperation(method = "compile", require = 0, at = @At(value = "INVOKE",
    //?}
        target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"))
    private void let_it_snow$snow(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
            BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed, Operation<Void> original) {
        if (io.github.profetgit.letitsnow.snow.Warmth.melted(pos, state)) {
            BlockState ground = io.github.profetgit.letitsnow.snow.Warmth.thawed(level.getBlockState(pos.below()));
            original.call(renderer, output, x, y - 1, z, level, pos.below(), ground,
                io.github.profetgit.letitsnow.snow.Warmth.floor(ground, pos.below(), blockModelSet.get(ground)), ground.getSeed(pos.below()));
            return;
        }
        if (io.github.profetgit.letitsnow.snow.Warmth.at(pos.above())) {
            state = io.github.profetgit.letitsnow.snow.Warmth.thawed(state);
            model = blockModelSet.get(state);
        }
        BlockState winter = SnowCaps.layer(level, pos, state);
        BlockStateModel cap = SnowCaps.at(level, pos, state);
        BlockState shown = winter == null ? SnowCaps.snowy(level, pos, state, cap) : io.github.profetgit.letitsnow.snow.Cold.under(state);
        original.call(renderer, output, x, y, z, level, pos, shown, shown != state ? blockModelSet.get(shown) : SnowFill.lifted(level, pos, state, model), seed);
        BlockStateModel rim = io.github.profetgit.letitsnow.snow.Warmth.edge(pos, state, model);
        if (rim != null) original.call(renderer, output, x, y, z, level, pos, state, rim, seed);
        if (winter != null) original.call(renderer, output, x, y + 1, z, level, pos.above(), winter,
            io.github.profetgit.letitsnow.snow.SnowFill.shape(level, pos.above(), level.getBlockState(pos.above()), winter, blockModelSet.get(winter)), 0L);
        BlockStateModel ice = Icicles.at(pos);
        if (ice != null) original.call(renderer, output, x, y - 1, z, level, pos.below(), Blocks.SNOW.defaultBlockState(), ice, 0L);
        BlockState snow = SnowFill.at(level, pos, state);
        if (snow != null && !io.github.profetgit.letitsnow.snow.Warmth.at(pos)) original.call(renderer, output, x, y, z, level, pos, snow,
            io.github.profetgit.letitsnow.snow.SnowFill.shape(level, pos, state, snow, blockModelSet.get(snow)), snow.getSeed(pos));
        BlockStateModel sill = io.github.profetgit.letitsnow.snow.SillSnow.at(level, pos, state);
        if (sill != null) original.call(renderer, output, x, y, z, level, pos, Blocks.SNOW.defaultBlockState(), sill, 0L);
        // lit from the open air above it (or its own cell under a block)
        if (cap != null) {
            BlockPos lit = SnowCaps.light(level, pos);
            if (lit.getY() == pos.getY()) original.call(renderer, output, x, y, z, level, lit, Blocks.SNOW.defaultBlockState(), cap, 0L);
            else {
                SnowCaps.Split parts = SnowCaps.split(cap);
                if (parts.high() != null) original.call(renderer, output, x, y + 1, z, level, lit, Blocks.SNOW.defaultBlockState(), parts.high(), 0L);
                if (parts.low() != null) original.call(renderer, output, x, y, z, level, pos, Blocks.SNOW.defaultBlockState(), parts.low(), 0L);
            }
        }
    }
}
//?} else if >=1.21 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.letitsnow.snow.Meshing;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's mesher. Hooked where it asks what shape a block has: the same call on every loader, once a cell.
@Mixin(value = SectionCompiler.class, priority = 1500)
public abstract class SnowFillMixin {
    @Shadow @Final private BlockRenderDispatcher blockRenderer;

    @Shadow
    private BufferBuilder getOrBeginLayer(Map<RenderType, BufferBuilder> map, SectionBufferBuilderPack pack, RenderType type) {
        throw new AssertionError();
    }

    // taken where it is made: Forge has a second Map among the locals
    @ModifyExpressionValue(method = "compile*", require = 0, at = @At(value = "NEW", target = "it/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap"))
    private Reference2ObjectArrayMap<RenderType, BufferBuilder> let_it_snow$layers(Reference2ObjectArrayMap<RenderType, BufferBuilder> made,
            @Share("layers") LocalRef<Map<RenderType, BufferBuilder>> layers) {
        layers.set(made);
        return made;
    }

    @WrapOperation(method = "compile*", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState let_it_snow$cell(RenderChunkRegion region, BlockPos pos, Operation<BlockState> original,
            @Share("cell") LocalRef<BlockPos> cell) {
        cell.set(pos);
        return original.call(region, pos);
    }

    @WrapOperation(method = "compile*", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape let_it_snow$snow(BlockState state, Operation<RenderShape> original, @Share("cell") LocalRef<BlockPos> cell,
            @Share("layers") LocalRef<Map<RenderType, BufferBuilder>> layers, @Local PoseStack pose,
            @Local(argsOnly = true) SectionBufferBuilderPack pack, @Local(argsOnly = true) RenderChunkRegion region) {
        RenderShape shape = original.call(state);
        // signs are drawn by their block entity, the snow on and around them by the mesher
        if (shape != RenderShape.MODEL && !(state.getBlock() instanceof SignBlock)) return shape;
        boolean drawn = Meshing.draw(region, cell.get().immutable(), state, blockRenderer, pose,
            type -> getOrBeginLayer(layers.get(), pack, type));
        return drawn ? RenderShape.INVISIBLE : shape;
    }
}
*///?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.letitsnow.snow.Meshing;
import it.unimi.dsi.fastutil.objects.ReferenceArraySet;
import java.util.Set;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ChunkBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's mesher. Hooked where it asks what shape a block has: the same call on every loader, once a cell.
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask", priority = 1500)
public abstract class SnowFillMixin {
    @ModifyExpressionValue(method = "compile", require = 0, at = @At(value = "NEW", target = "it/unimi/dsi/fastutil/objects/ReferenceArraySet"))
    private ReferenceArraySet<RenderType> let_it_snow$layers(ReferenceArraySet<RenderType> made,
            @Share("layers") LocalRef<Set<RenderType>> layers) {
        layers.set(made);
        return made;
    }

    @WrapOperation(method = "compile", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState let_it_snow$cell(RenderChunkRegion region, BlockPos pos, Operation<BlockState> original,
            @Share("cell") LocalRef<BlockPos> cell) {
        cell.set(pos);
        return original.call(region, pos);
    }

    @WrapOperation(method = "compile", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape let_it_snow$snow(BlockState state, Operation<RenderShape> original, @Share("cell") LocalRef<BlockPos> cell,
            @Share("layers") LocalRef<Set<RenderType>> layers, @Local PoseStack pose,
            @Local(argsOnly = true) ChunkBufferBuilderPack pack, @Local RenderChunkRegion region) {
        RenderShape shape = original.call(state);
        // signs are drawn by their block entity, the snow on and around them by the mesher
        if (shape != RenderShape.MODEL && !(state.getBlock() instanceof SignBlock)) return shape;
        boolean drawn = Meshing.draw(region, cell.get().immutable(), state, Minecraft.getInstance().getBlockRenderer(), pose, type -> {
            BufferBuilder buffer = pack.builder(type);
            if (layers.get().add(type)) buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            return buffer;
        });
        return drawn ? RenderShape.INVISIBLE : shape;
    }
}
*///?}
