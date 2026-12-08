package io.github.profetgit.letitsnow.mixin;

import io.github.profetgit.letitsnow.winter.Winter;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public abstract class BiomeMixin {
    /** Where winter's snow has arrived, grass takes the snowy plains' colour, from whatever colour map is loaded. */
    @Inject(method = "getGrassColor", at = @At("RETURN"), cancellable = true)
    private void let_it_snow$winter(double x, double z, CallbackInfoReturnable<Integer> cir) {
        if (Winter.snowyAt(x, z)) cir.setReturnValue(GrassColor.get(0, 0.5));
    }
}
