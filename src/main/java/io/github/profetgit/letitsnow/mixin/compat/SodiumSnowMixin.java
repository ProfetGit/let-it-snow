package io.github.profetgit.letitsnow.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.compat.IrisCompat;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.snow.SnowFill;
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

    //? if <26.1 {
    /*// signs are drawn by their block entity, the snow on and around them by the mesher
    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private net.minecraft.world.level.block.RenderShape let_it_snow$signs(BlockState state, Operation<net.minecraft.world.level.block.RenderShape> original) {
        return state.getBlock() instanceof net.minecraft.world.level.block.SignBlock
            ? net.minecraft.world.level.block.RenderShape.MODEL : original.call(state);
    }
    *///?}

    @WrapOperation(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;renderModel(Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)V"))
    private void let_it_snow$snow(BlockRenderer renderer, BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, Operation<Void> original) {
        //? if <26.1
        /*original = io.github.profetgit.letitsnow.snow.Quads.layered(original);*/
        if (let_it_snow$slice != null && io.github.profetgit.letitsnow.snow.Warmth.melted(pos, state)) {
            BlockPos here = pos.immutable();
            BlockState ground = io.github.profetgit.letitsnow.snow.Warmth.thawed(((BlockGetter) let_it_snow$slice).getBlockState(here.below()));
            IrisCompat.terrain(renderer, ground, here.below());
            original.call(renderer, io.github.profetgit.letitsnow.snow.Warmth.floor(ground, here.below(), Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(ground)), ground, here.below(), origin.below());
            IrisCompat.terrain(renderer, state, here);
            return;
        }
        if (let_it_snow$slice != null && io.github.profetgit.letitsnow.snow.Warmth.at(pos.above())) {
            state = io.github.profetgit.letitsnow.snow.Warmth.thawed(state);
            model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        }
        BlockState winter = null;
        if (let_it_snow$slice != null) winter = SnowCaps.layer((BlockGetter) let_it_snow$slice, pos, state);
        BlockStateModel cap = let_it_snow$slice == null ? null : SnowCaps.at((BlockGetter) let_it_snow$slice, pos, state);
        BlockState shown = winter == null ? let_it_snow$slice == null ? state : SnowCaps.snowy((BlockGetter) let_it_snow$slice, pos, state, cap) : io.github.profetgit.letitsnow.snow.Cold.under(state);
        BlockStateModel drawn = shown != state ? Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(shown) : model;
        if (let_it_snow$slice != null) drawn = SnowFill.lifted((BlockAndTintGetter) let_it_snow$slice, pos, state, drawn);
        original.call(renderer, drawn, shown, pos, origin);
        if (let_it_snow$slice == null) return;
        BlockStateModel rim = io.github.profetgit.letitsnow.snow.Warmth.edge(pos, state, model);
        if (rim != null) original.call(renderer, rim, state, pos, origin);
        if (winter != null) {
            // pos is the mesher's own object, which the call below moves
            BlockPos here = pos.immutable();
            IrisCompat.terrain(renderer, winter, here.above());
            original.call(renderer, SnowFill.shape((BlockGetter) let_it_snow$slice, here.above(), ((BlockGetter) let_it_snow$slice).getBlockState(here.above()), winter, Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(winter)), winter, here.above(), origin.above());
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
        BlockState snow = io.github.profetgit.letitsnow.snow.Warmth.at(pos) ? null : SnowFill.at(slice, pos, state);
        BlockStateModel sill = io.github.profetgit.letitsnow.snow.SillSnow.at(slice, pos, state);
        if (snow == null && cap == null && sill == null) return;
        // Iris tagged the renderer with the plant's id just before; without this the snow would wave with it
        BlockState as = Blocks.SNOW.defaultBlockState();
        IrisCompat.terrain(renderer, as, pos);
        if (snow != null) original.call(renderer, SnowFill.shape(slice, pos, state, snow, Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(snow)), snow, pos, origin);
        // lit from the open air above it
        if (cap != null) {
            BlockPos lit = SnowCaps.light(slice, pos);
            if (lit.getY() == pos.getY()) original.call(renderer, cap, as, lit, origin);
            else {
                SnowCaps.Split parts = SnowCaps.split(cap);
                if (parts.high() != null) original.call(renderer, parts.high(), as, lit, origin.above());
                if (parts.low() != null) original.call(renderer, parts.low(), as, pos, origin);
            }
        }
        if (sill != null) original.call(renderer, sill, as, pos, origin);
        IrisCompat.terrain(renderer, state, pos);
    }
}
