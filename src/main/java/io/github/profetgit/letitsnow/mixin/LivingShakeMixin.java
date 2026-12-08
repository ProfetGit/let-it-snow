package io.github.profetgit.letitsnow.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An animal shaking snow off its back twists its whole body. */
@Mixin(LivingEntityRenderer.class)
public class LivingShakeMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void let_it_snow$noteShake(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        SnowBacks.note(entity, state, partial);
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void let_it_snow$shudder(LivingEntityRenderState state, PoseStack ps, float bodyRot, float scale, CallbackInfo ci) {
        float t = SnowBacks.twistOf(state);
        if (t == 0) return;
        ps.rotate(Axis.YP, t * (float) (Math.PI / 180));
    }
}
