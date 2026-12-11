package io.github.profetgit.letitsnow.mixin;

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
