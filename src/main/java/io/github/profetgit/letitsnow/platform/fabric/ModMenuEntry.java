package io.github.profetgit.letitsnow.platform.fabric;

//? fabric {
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.profetsettings.ProfetSettings;

public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> ProfetSettings.screen(parent, LetItSnow.ID);
    }
}
//?}
