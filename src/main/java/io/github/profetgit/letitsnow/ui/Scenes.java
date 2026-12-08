package io.github.profetgit.letitsnow.ui;

//? if >=26.3 {
import io.github.profetgit.profetsettings.ModDef;

public final class Scenes {
    private Scenes() {}

    public static void add(ModDef m) {
        m.scene("icicles", d -> new IciclePreview());
    }
}
//?}
