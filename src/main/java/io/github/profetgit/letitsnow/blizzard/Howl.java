package io.github.profetgit.letitsnow.blizzard;

import io.github.profetgit.letitsnow.wind.Wind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The blizzard's wind: the game's gliding wind, pitched down, swelling and falling with the gusts. */
final class Howl extends AbstractTickableSoundInstance {
    private float swell;

    Howl() {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        looping = true;
        delay = 0;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0.01f;
        pitch = 0.6f;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        float loud = Blizzard.howling();
        if (mc.level == null || mc.player == null || loud <= 0.01f && volume <= 0.02f) {
            stop();
            return;
        }
        double gust = Wind.gust(Wind.time(mc.level, 1), mc.player.getX(), mc.player.getZ());
        swell += (float) ((gust - swell) * 0.05);
        volume = Math.max(0.01f, loud * (0.3f + 0.4f * swell));
        pitch = 0.55f + 0.25f * swell;
    }
}
