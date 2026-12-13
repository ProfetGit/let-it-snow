package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

@SuppressWarnings("deprecation")
public final class Atlases {
    public static TextureAtlasSprite BLOCKS(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
    }

    // only ever a particle's unused first sprite: the particle atlas is not reachable this way here
    public static TextureAtlasSprite PARTICLES(ResourceLocation id) {
        return null;
    }
}
*///?}
