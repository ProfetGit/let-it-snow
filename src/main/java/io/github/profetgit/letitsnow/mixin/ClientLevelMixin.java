package io.github.profetgit.letitsnow.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.biome.Biome;
import io.github.profetgit.letitsnow.winter.Winter;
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
    /** Winter everywhere: what would rain falls as snow. This client's picture only. */
    @Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
    private void let_it_snow$winter(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (cir.getReturnValue() == Biome.Precipitation.RAIN && Winter.everywhere((ClientLevel) (Object) this))
            cir.setReturnValue(Biome.Precipitation.SNOW);
    }

    /** Every block change the level reports to the renderer, with the state it replaced. */
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void let_it_snow$changed(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        SnowCaps.changed(pos, oldState, newState);
        Icicles.changed(pos, oldState, newState);
    }
}
