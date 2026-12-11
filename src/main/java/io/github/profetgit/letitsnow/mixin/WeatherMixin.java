package io.github.profetgit.letitsnow.mixin;

import io.github.profetgit.letitsnow.snow.Snowfall;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's snow columns make way for the mod's flakes; rain is untouched. */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void let_it_snow$flakes(ClientLevel level, float partial, Vec3 camera, WeatherRenderState state, CallbackInfo ci) {
        if (Snowfall.on()) state.snowColumns.clear();
    }
}
