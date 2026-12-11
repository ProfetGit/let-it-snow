package io.github.profetgit.letitsnow.client;

//? fabric {
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.platform.fabric.FabricPlatform;
import net.fabricmc.api.ClientModInitializer;

/** Client entry (Fabric and Quilt). NeoForge and Forge have their own entry classes in platform/. */
public final class LetItSnowClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LetItSnow.init(new FabricPlatform());
        SnowSettings.register();
    }
}
//?}
