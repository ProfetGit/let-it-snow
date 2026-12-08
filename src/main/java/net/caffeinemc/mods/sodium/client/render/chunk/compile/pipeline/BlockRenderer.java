// Compile-time stand-in for a Sodium class; excluded from the jar. The real one comes from Sodium.
package net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline;

public class BlockRenderer {
    public void renderModel(net.minecraft.client.renderer.block.dispatch.BlockStateModel model, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.core.BlockPos pos, net.minecraft.core.BlockPos origin) {
        throw new AssertionError();
    }
}
