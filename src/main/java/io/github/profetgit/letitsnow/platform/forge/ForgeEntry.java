package io.github.profetgit.letitsnow.platform.forge;

//? forge {
/*import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.client.SnowSettings;
import io.github.profetgit.profetsettings.ProfetSettings;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(LetItSnow.ID)
public final class ForgeEntry {
    public ForgeEntry(FMLJavaModLoadingContext context) {
        if (!FMLEnvironment.dist.isClient()) return;
        LetItSnow.init(new ForgePlatform());
        SnowSettings.register();
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> ProfetSettings.screen(parent, LetItSnow.ID)));
    }
}
*///?}
