package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.breath.Fog;
import io.github.profetgit.letitsnow.breath.Puff;
import io.github.profetgit.letitsnow.prints.Prints;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.WindowGlass;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "submitTransientBlocks", at = @At("TAIL"))
    private void let_it_snow$submit(PoseStack ps, SubmitNodeCollector collector, LevelRenderState state, CallbackInfo ci) {
        RenderPass pass = new RenderPass(ps, collector, state);
        WindowGlass.submit(pass);
        io.github.profetgit.letitsnow.snow.Warmth.submit(pass);
        Prints.submit(pass);
        SnowBacks.submit(pass);
        io.github.profetgit.letitsnow.snow.Splats.submit(pass);
        io.github.profetgit.letitsnow.snow.Snowfall.submit(pass);
        Puff.submit(pass);
        Fog.submit(pass);
        io.github.profetgit.letitsnow.sky.NightSky.submit(pass);
        io.github.profetgit.letitsnow.sky.Aurora.submit(pass);
    }
}
//?} else if >=1.21 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.breath.Fog;
import io.github.profetgit.letitsnow.breath.Puff;
import io.github.profetgit.letitsnow.legacy.SingleQuadParticle;
import io.github.profetgit.letitsnow.prints.Prints;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.WindowGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    // the solid effects go in just before the water is drawn
    @Inject(method = "renderSectionLayer", at = @At("HEAD"))
    private void let_it_snow$submit(RenderType layer, double x, double y, double z, org.joml.Matrix4f view,
            org.joml.Matrix4f projection, CallbackInfo ci) {
        if (layer != RenderType.translucent()) return;
        Minecraft mc = Minecraft.getInstance();
        RenderPass pass = new RenderPass(new PoseStack(), mc.renderBuffers().bufferSource(), mc.gameRenderer.getMainCamera());
        WindowGlass.submit(pass);
        io.github.profetgit.letitsnow.snow.Warmth.submit(pass);
        Prints.submit(pass);
        SnowBacks.submit(pass);
        io.github.profetgit.letitsnow.snow.Splats.submit(pass);
        io.github.profetgit.letitsnow.snow.Snowfall.submit(pass);
        SingleQuadParticle.submit(pass);
        Puff.submit(pass);
        Fog.submit(pass);
        io.github.profetgit.letitsnow.sky.NightSky.submit(pass);
        io.github.profetgit.letitsnow.sky.Aurora.submit(pass);
        pass.flush();
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"))
    private void let_it_snow$afterWater(CallbackInfo ci) {
        RenderPass.drawLater();
    }
}
*///?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.breath.Fog;
import io.github.profetgit.letitsnow.breath.Puff;
import io.github.profetgit.letitsnow.legacy.SingleQuadParticle;
import io.github.profetgit.letitsnow.prints.Prints;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.WindowGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    // the solid effects go in just before the water is drawn
    @Inject(method = "renderChunkLayer", at = @At("HEAD"))
    private void let_it_snow$submit(RenderType layer, PoseStack view, double x, double y, double z,
            org.joml.Matrix4f projection, CallbackInfo ci) {
        if (layer != RenderType.translucent()) return;
        Minecraft mc = Minecraft.getInstance();
        RenderPass pass = new RenderPass(view, mc.renderBuffers().bufferSource(), mc.gameRenderer.getMainCamera());
        WindowGlass.submit(pass);
        io.github.profetgit.letitsnow.snow.Warmth.submit(pass);
        Prints.submit(pass);
        SnowBacks.submit(pass);
        io.github.profetgit.letitsnow.snow.Splats.submit(pass);
        io.github.profetgit.letitsnow.snow.Snowfall.submit(pass);
        SingleQuadParticle.submit(pass);
        Puff.submit(pass);
        Fog.submit(pass);
        io.github.profetgit.letitsnow.sky.NightSky.submit(pass);
        io.github.profetgit.letitsnow.sky.Aurora.submit(pass);
        pass.flush();
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"))
    private void let_it_snow$afterWater(CallbackInfo ci) {
        // the view is on the model-view stack by now, and in the held poses as well
        PoseStack stack = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        stack.pushPose();
        stack.setIdentity();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        RenderPass.drawLater();
        stack.popPose();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
    }
}
*///?}
