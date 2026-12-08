package io.github.profetgit.letitsnow.client;

import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.platform.fabric.FabricPlatform;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;

/** Client entry. */
public final class LetItSnowClient implements ClientModInitializer {
    public static final Logger LOG = LetItSnow.LOG;

    @Override
    public void onInitializeClient() {
        LetItSnow.init(new FabricPlatform());
        SnowSettings.register();
    }
}
