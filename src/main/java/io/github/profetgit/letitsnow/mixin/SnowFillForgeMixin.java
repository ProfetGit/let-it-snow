package io.github.profetgit.letitsnow.mixin;

//? forge {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.snow.SnowFill;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraftforge.client.model.data.ModelData;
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

// Forge's mesher call (it adds a ModelData argument), same as SnowFillMixin: after a thin block standing in snow, the snow around it is meshed into the same cell.
@Mixin(value = SectionCompiler.class, priority = 1500)
public abstract class SnowFillForgeMixin {
    @Shadow @Final private BlockStateModelSet blockModelSet;

    private static void c(Operation<Void> o, ModelData md, ModelBlockRenderer r, BlockQuadOutput out, float x, float y, float z,
            BlockAndTintGetter l, BlockPos p, BlockState s, BlockStateModel m, long seed) {
        o.call(r, out, x, y, z, l, p, s, m, seed, md);
    }

    @WrapOperation(method = "compile", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;JLnet/minecraftforge/client/model/data/ModelData;)V"))
    private void let_it_snow$snow(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
            BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed, ModelData md, Operation<Void> original) {
        if (io.github.profetgit.letitsnow.snow.Warmth.melted(pos, state)) {
            BlockState ground = io.github.profetgit.letitsnow.snow.Warmth.thawed(level.getBlockState(pos.below()));
            c(original, md, renderer, output, x, y - 1, z, level, pos.below(), ground,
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
        c(original, md, renderer, output, x, y, z, level, pos, shown, shown != state ? blockModelSet.get(shown) : SnowFill.lifted(level, pos, state, model), seed);
        BlockStateModel rim = io.github.profetgit.letitsnow.snow.Warmth.edge(pos, state, model);
        if (rim != null) c(original, md, renderer, output, x, y, z, level, pos, state, rim, seed);
        if (winter != null) c(original, md, renderer, output, x, y + 1, z, level, pos.above(), winter,
            io.github.profetgit.letitsnow.snow.SnowFill.shape(level, pos.above(), level.getBlockState(pos.above()), winter, blockModelSet.get(winter)), 0L);
        BlockStateModel ice = Icicles.at(pos);
        if (ice != null) c(original, md, renderer, output, x, y - 1, z, level, pos.below(), Blocks.SNOW.defaultBlockState(), ice, 0L);
        BlockState snow = SnowFill.at(level, pos, state);
        if (snow != null && !io.github.profetgit.letitsnow.snow.Warmth.at(pos)) c(original, md, renderer, output, x, y, z, level, pos, snow,
            io.github.profetgit.letitsnow.snow.SnowFill.shape(level, pos, state, snow, blockModelSet.get(snow)), snow.getSeed(pos));
        BlockStateModel sill = io.github.profetgit.letitsnow.snow.SillSnow.at(level, pos, state);
        if (sill != null) c(original, md, renderer, output, x, y, z, level, pos, Blocks.SNOW.defaultBlockState(), sill, 0L);
        // lit from the open air above it (or its own cell under a block)
        if (cap != null) {
            BlockPos lit = SnowCaps.light(level, pos);
            if (lit.getY() == pos.getY()) c(original, md, renderer, output, x, y, z, level, lit, Blocks.SNOW.defaultBlockState(), cap, 0L);
            else {
                SnowCaps.Split parts = SnowCaps.split(cap);
                if (parts.high() != null) c(original, md, renderer, output, x, y + 1, z, level, lit, Blocks.SNOW.defaultBlockState(), parts.high(), 0L);
                if (parts.low() != null) c(original, md, renderer, output, x, y, z, level, pos, Blocks.SNOW.defaultBlockState(), parts.low(), 0L);
            }
        }
    }
}
*///?} else if >=1.21 {
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SectionCompiler.class)
public abstract class SnowFillForgeMixin {}
//?} else {
/*import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
public abstract class SnowFillForgeMixin {}
*///?}
