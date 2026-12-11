package io.github.profetgit.letitsnow.platform.fabric;

//? fabric {
import io.github.profetgit.letitsnow.platform.Platform;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric and Quilt (Quilt loads the Fabric jar). */
public final class FabricPlatform implements Platform {
    @Override
    public String loader() {
        return FabricLoader.getInstance().isModLoaded("quilt_loader") ? "quilt" : "fabric";
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public List<ModInfo> mods() {
        return FabricLoader.getInstance().getAllMods().stream()
            .map(m -> new ModInfo(m.getMetadata().getId(), m.getMetadata().getName())).toList();
    }
}
//?}
