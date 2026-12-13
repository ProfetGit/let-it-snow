package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.selftest.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void let_it_snow$frame(boolean advance, CallbackInfo ci) {
        if (SelfTest.active()) SelfTest.onFrame((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void let_it_snow$tick(CallbackInfo ci) {
        LetItSnow.tick();
        if (SelfTest.active()) SelfTest.onClientTick((Minecraft) (Object) this);
    }

    @Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
    private void let_it_snow$levelChange(ClientLevel level, boolean stopSound, CallbackInfo ci) {
        LetItSnow.levelChanged();
    }
}
//?} else {
/*import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.selftest.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void let_it_snow$frame(boolean advance, CallbackInfo ci) {
        if (SelfTest.active()) SelfTest.onFrame((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void let_it_snow$tick(CallbackInfo ci) {
        LetItSnow.tick();
        if (SelfTest.active()) SelfTest.onClientTick((Minecraft) (Object) this);
    }

    @Inject(method = "updateLevelInEngines", at = @At("HEAD"))
    private void let_it_snow$levelChange(ClientLevel level, CallbackInfo ci) {
        LetItSnow.levelChanged();
    }
}
*///?}
