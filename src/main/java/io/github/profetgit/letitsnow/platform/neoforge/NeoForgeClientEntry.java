package io.github.profetgit.letitsnow.platform.neoforge;

//? neoforge {
/*import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.client.SnowSettings;
import io.github.profetgit.profetsettings.ProfetSettings;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// Client only: a dedicated server never loads this class.
@Mod(value = LetItSnow.ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntry {
    public NeoForgeClientEntry(ModContainer container) {
        LetItSnow.init(new NeoForgePlatform());
        SnowSettings.register();
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> ProfetSettings.screen(parent, LetItSnow.ID));
    }
}
*///?}
