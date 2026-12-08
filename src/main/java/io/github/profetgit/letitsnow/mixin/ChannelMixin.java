package io.github.profetgit.letitsnow.mixin;

import com.mojang.blaze3d.audio.Channel;
import io.github.profetgit.letitsnow.sound.Hush;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The snowy hush: filtered as a sound starts, then kept up to date every tick while it plays. */
@Mixin(Channel.class)
public class ChannelMixin {
    @Shadow @Final private int source;

    @Inject(method = {"play", "updateStream"}, at = @At("HEAD"))
    private void letitsnow$hush(CallbackInfo ci) {
        Hush.apply(source);
    }
}
