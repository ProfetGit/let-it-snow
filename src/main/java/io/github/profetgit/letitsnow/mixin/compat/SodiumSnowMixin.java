package io.github.profetgit.letitsnow.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.compat.IrisCompat;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.snow.SnowFill;
import io.github.profetgit.letitsnow.winter.Winter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The snow fill (see SnowFillMixin) in Sodium's mesher. One mesher task runs on one thread. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false, priority = 1500)
public abstract class SodiumSnowMixin {
    @Unique
    private Object let_it_snow$slice;

    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState let_it_snow$slice(LevelSlice slice, int x, int y, int z, Operation<BlockState> original) {
        let_it_snow$slice = slice;
        return original.call(slice, x, y, z);
    }

    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;renderModel(Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)V"))
    private void let_it_snow$snow(BlockRenderer renderer, BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, Operation<Void> original) {
        BlockState winter = let_it_snow$slice == null ? null : Winter.over((BlockAndTintGetter) let_it_snow$slice, pos, state);
        if (winter == null && let_it_snow$slice != null) winter = SnowCaps.layer((BlockGetter) let_it_snow$slice, pos, state);
        BlockStateModel cap = let_it_snow$slice == null ? null : SnowCaps.at((BlockGetter) let_it_snow$slice, pos, state);
        BlockState shown = winter == null ? let_it_snow$slice == null ? state : SnowCaps.snowy((BlockGetter) let_it_snow$slice, pos, state, cap) : Winter.under(state);
        BlockStateModel drawn = shown != state ? Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(shown) : model;
        if (let_it_snow$slice != null) drawn = SnowFill.lifted((BlockAndTintGetter) let_it_snow$slice, pos, state, drawn);
        original.call(renderer, drawn, shown, pos, origin);
        if (let_it_snow$slice == null) return;
        if (winter != null) {
            // pos is the mesher's own object, which the call below moves
            BlockPos here = pos.immutable();
            IrisCompat.terrain(renderer, winter, here.above());
            original.call(renderer, Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(winter), winter, here.above(), origin.above());
            IrisCompat.terrain(renderer, state, here);
        }
        BlockStateModel ice = Icicles.at(pos);
        if (ice != null) {
            BlockState as = Blocks.ICE.defaultBlockState();
            BlockPos below = pos.below();
            IrisCompat.terrain(renderer, as, below);
            original.call(renderer, ice, as, below, origin.below());
            // the renderer reads pos back from the mesher's own object
            IrisCompat.terrain(renderer, state, pos);
        }
        BlockGetter slice = (BlockGetter) let_it_snow$slice;
        BlockState snow = SnowFill.at(slice, pos, state);
        BlockStateModel sill = io.github.profetgit.letitsnow.snow.SillSnow.at(slice, pos, state);
        if (snow == null && cap == null && sill == null) return;
        // Iris tagged the renderer with the plant's id just before; without this the snow would wave with it
        BlockState as = Blocks.SNOW.defaultBlockState();
        IrisCompat.terrain(renderer, as, pos);
        if (snow != null) original.call(renderer, Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(snow), snow, pos, origin);
        // lit from the open air above it
        if (cap != null) original.call(renderer, cap, as, SnowCaps.light(slice, pos), origin);
        if (sill != null) original.call(renderer, sill, as, pos, origin);
        IrisCompat.terrain(renderer, state, pos);
    }
}
