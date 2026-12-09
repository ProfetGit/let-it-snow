package io.github.profetgit.letitsnow.mixin;

import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    /** Every block change the level reports to the renderer, with the state it replaced. */
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void let_it_snow$changed(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        SnowCaps.changed(pos, oldState, newState);
        Icicles.changed(pos, oldState, newState);
    }
}
