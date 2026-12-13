package io.github.profetgit.letitsnow.mixin.compat;

import io.github.profetgit.letitsnow.snow.SnowCaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SnowReadyMixin for Sodium's mesher. */
@Pseudo
//? if <1.21 {
/*@Mixin(targets = {"net.caffeinemc.mods.sodium.client.world.LevelSlice", "me.jellysquid.mods.sodium.client.world.WorldSlice"}, remap = false)
*///?} else {
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
//?}
public abstract class SodiumSnowReadyMixin {
    @Inject(method = "prepare", at = @At("HEAD"), remap = false, require = 0)
    private static void let_it_snow$snowReady(Level level, SectionPos section, @Coerce Object cache, CallbackInfoReturnable<Object> cir) {
        if (level instanceof ClientLevel client) SnowCaps.prepare(client, section.asLong());
    }
}
