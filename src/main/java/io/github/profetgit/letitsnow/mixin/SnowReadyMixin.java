package io.github.profetgit.letitsnow.mixin;

import io.github.profetgit.letitsnow.snow.SnowCaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The snow of a section is decided before the game first meshes it. */
@Mixin(RenderRegionCache.class)
public abstract class SnowReadyMixin {
    @Inject(method = "createRegion", at = @At("HEAD"))
    private void let_it_snow$snowReady(ClientLevel level, long sectionNode, CallbackInfoReturnable<RenderSectionRegion> cir) {
        SnowCaps.prepare(level, sectionNode);
    }
}
