package io.github.profetgit.letitsnow.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.Splats;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An animal shaking snow off its back twists its whole body; snowball splats are drawn on the posed model. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingShakeMixin<S extends LivingEntityRenderState, M extends EntityModel<? super S>> {
    @Shadow protected M model;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void let_it_snow$noteShake(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        SnowBacks.note(entity, state, partial);
        Splats.note(entity, state);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private void let_it_snow$splats(S state, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        Splats.draw(this.model, state, ps, collector);
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void let_it_snow$shudder(LivingEntityRenderState state, PoseStack ps, float bodyRot, float scale, CallbackInfo ci) {
        float t = SnowBacks.twistOf(state);
        if (t == 0) return;
        ps.rotate(Axis.YP, t * (float) (Math.PI / 180));
    }
}
