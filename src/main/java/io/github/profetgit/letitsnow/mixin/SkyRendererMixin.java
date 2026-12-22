package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import io.github.profetgit.letitsnow.sky.NightSky;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void let_it_snow$stars(RenderPass pass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
                                         MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci) {
        NightSky.drawStars(pass, poseStack, starAngle);
        NightSky.drawGlows(pass);
        io.github.profetgit.letitsnow.sky.Aurora.drawLights(pass);
    }
}
//?} else {
/*import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

// no counterpart before 26.1
@Mixin(Minecraft.class)
public abstract class SkyRendererMixin {}
*///?}
