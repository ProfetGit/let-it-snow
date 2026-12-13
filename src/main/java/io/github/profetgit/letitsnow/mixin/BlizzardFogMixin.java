package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import io.github.profetgit.letitsnow.blizzard.Blizzard;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A blizzard's white-out: the fog draws in and pales. */
@Mixin(FogRenderer.class)
public abstract class BlizzardFogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void let_it_snow$whiteout(CallbackInfoReturnable<FogData> cir, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera) {
        float b = Blizzard.whiteout();
        if (b <= 0.001f || camera.getFogType() != FogType.NONE) return;
        FogData fog = cir.getReturnValue();
        fog.environmentalStart = Mth.lerp(b, fog.environmentalStart, -12);
        fog.environmentalEnd = 1 / Mth.lerp(b, 1 / Math.max(1, fog.environmentalEnd), 1 / 38f);
        fog.skyEnd = 1 / Mth.lerp(b, 1 / Math.max(1, fog.skyEnd), 1 / 40f);
        fog.cloudEnd = 1 / Mth.lerp(b, 1 / Math.max(1, fog.cloudEnd), 1 / 90f);
        // paler, but still as dark as the night it blows through
        float light = fog.color.x * 0.3f + fog.color.y * 0.6f + fog.color.z * 0.1f;
        float pale = Math.min(0.8f, light * 1.6f + 0.04f);
        fog.color.x = Mth.lerp(b * 0.8f, fog.color.x, pale * 0.95f);
        fog.color.y = Mth.lerp(b * 0.8f, fog.color.y, pale);
        fog.color.z = Mth.lerp(b * 0.8f, fog.color.z, pale * 1.08f);
    }
}
//?} else {
/*import com.mojang.blaze3d.systems.RenderSystem;
import io.github.profetgit.letitsnow.blizzard.Blizzard;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A blizzard's white-out: the fog draws in and pales.
@Mixin(FogRenderer.class)
public abstract class BlizzardFogMixin {
    @Shadow private static float fogRed;
    @Shadow private static float fogGreen;
    @Shadow private static float fogBlue;

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void let_it_snow$near(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera) {
        float b = Blizzard.whiteout();
        if (b <= 0.001f || camera.getFluidInCamera() != FogType.NONE) return;
        float end = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Mth.lerp(b, RenderSystem.getShaderFogStart(), -12));
        RenderSystem.setShaderFogEnd(1 / Mth.lerp(b, 1 / Math.max(1, end), 1 / 38f));
    }

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void let_it_snow$pale(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera) {
        float b = Blizzard.whiteout();
        if (b <= 0.001f || camera.getFluidInCamera() != FogType.NONE) return;
        float pale = Math.min(0.8f, (fogRed * 0.3f + fogGreen * 0.6f + fogBlue * 0.1f) * 1.6f + 0.04f);
        fogRed = Mth.lerp(b * 0.8f, fogRed, pale * 0.95f);
        fogGreen = Mth.lerp(b * 0.8f, fogGreen, pale);
        fogBlue = Mth.lerp(b * 0.8f, fogBlue, pale * 1.08f);
        RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
    }
}
*///?}
