package io.github.profetgit.letitsnow.platform.forge;

import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.client.SnowSettings;
import io.github.profetgit.letitsnow.platform.Platform;
import io.github.profetgit.profetsettings.ProfetSettings;
import java.nio.file.Path;
import java.util.List;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(LetItSnow.ID)
public final class ForgeEntry implements Platform {
    public ForgeEntry() {
        if (!FMLEnvironment.dist.isClient()) return;
        LetItSnow.init(this);
        SnowSettings.register();
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> ProfetSettings.screen(parent, LetItSnow.ID)));
    }

    @Override
    public String loader() {
        return "forge";
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public List<ModInfo> mods() {
        return ModList.get().getMods().stream().map(m -> new ModInfo(m.getModId(), m.getDisplayName())).toList();
    }
}
