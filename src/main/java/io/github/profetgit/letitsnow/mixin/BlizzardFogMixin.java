package io.github.profetgit.letitsnow.mixin;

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
