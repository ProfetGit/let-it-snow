package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import io.github.profetgit.letitsnow.sky.Aurora;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The northern lights colour the sky's light: land under open sky takes on a little green, caves and rooms do not. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class AuroraLightMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void let_it_snow$aurora(LightmapRenderState state, float partial, CallbackInfo ci) {
        float s = Aurora.strength();
        if (s <= 0.001f || !state.needsUpdate) return;
        // slow breathing, like the curtains overhead
        s *= 0.85f + 0.15f * (float) Math.sin(io.github.profetgit.letitsnow.Clock.now() * 0.02);
        float[] c = Aurora.light();
        state.skyLightColor = new Vector3f(state.skyLightColor).add(c[0] * s, c[1] * s, c[2] * s);
    }
}
//?} else {
/*import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

// no counterpart before 26.1
@Mixin(Minecraft.class)
public abstract class AuroraLightMixin {}
*///?}
