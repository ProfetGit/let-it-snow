package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import io.github.profetgit.letitsnow.snow.Snowfall;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's snow columns make way for the mod's flakes; rain is untouched. */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void let_it_snow$flakes(ClientLevel level, float partial, Vec3 camera, WeatherRenderState state, CallbackInfo ci) {
        if (Snowfall.on()) state.snowColumns.clear();
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.letitsnow.snow.Snowfall;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's snow columns make way for the mod's flakes; rain is untouched.
@Mixin(LevelRenderer.class)
public abstract class WeatherMixin {
    @WrapOperation(method = "renderSnowAndRain", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation let_it_snow$flakes(Biome biome, BlockPos pos, Operation<Biome.Precipitation> original) {
        Biome.Precipitation p = original.call(biome, pos);
        return p == Biome.Precipitation.SNOW && Snowfall.on() ? Biome.Precipitation.NONE : p;
    }
}
*///?}
