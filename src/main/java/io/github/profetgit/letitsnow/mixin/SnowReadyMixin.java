package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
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
//?} else if >=1.21 {
/*import com.llamalad7.mixinextras.sugar.Local;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The snow of a section is decided before the game first meshes it.
@Mixin(RenderRegionCache.class)
public abstract class SnowReadyMixin {
    @Inject(method = "createRegion*", at = @At("HEAD"))
    private void let_it_snow$snowReady(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) Level level,
            @Local(argsOnly = true) SectionPos section) {
        if (level instanceof ClientLevel client) SnowCaps.prepare(client, section.asLong());
    }
}
*///?} else {
/*import com.llamalad7.mixinextras.sugar.Local;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The snow of a section is decided before the game first meshes it.
@Mixin(RenderRegionCache.class)
public abstract class SnowReadyMixin {
    @Inject(method = "createRegion*", at = @At("HEAD"))
    private void let_it_snow$snowReady(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) Level level,
            @Local(argsOnly = true, ordinal = 0) BlockPos from) {
        // the region starts one block outside its section
        if (level instanceof ClientLevel client) SnowCaps.prepare(client, SectionPos.of(from.offset(1, 1, 1)).asLong());
    }
}
*///?}
