package io.github.profetgit.letitsnow.fx;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=26.1 {
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
//?}
import net.minecraft.client.renderer.rendertype.RenderType;
//? if >=26.1 {
//?}
//? if >=26.4 {
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.resources.Identifier;
import java.util.HashMap;
import java.util.Map;

/** The white pixel that tinted geometry is drawn with, and drawing after the water. */
public final class Texels {
    private Texels() {}

    /** Made in code: without Fabric API the mod's own asset files are not loaded. */
    private static Identifier whiteId;

    public static Identifier white() {
        if (whiteId != null) return whiteId;
        Identifier id = Identifier.fromNamespaceAndPath(LetItSnow.ID, "white");
        NativeImage image = new NativeImage(1, 1, false);
        image.setPixel(0, 0, -1);
        register(id, image);
        return whiteId = id;
    }

//? if >=26.4 {
    private static final Map<Identifier, TextureResources> MADE = new HashMap<>();

    /** Uploads an image made in code and takes it over: nearest, repeating. Registering an id again frees the old one. */
    public static void register(Identifier id, NativeImage image) {
        TextureResources made = TextureResources.from2dImage(id::toString, image);
        image.close();
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(made));
        TextureResources old = MADE.put(id, made);
        if (old != null) old.close();
    }

//?} else if >=26.1 {
/*    public static void register(Identifier id, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
    }
*///?}

//? if >=26.1 {
    /**
     * Draws see-through geometry after the water. Drawn before it (where plain custom geometry goes), a type that writes
     * depth cuts the water out behind even its faintest pixel and shows the bed, and one that writes none is painted over
     * by water lying behind it.
     */
    public static void afterWater(RenderPass pass, RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
        if (pass.collector instanceof SubmitNodeStorage storage)
            storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(pass.ps.last().copy(), type, draw));
        else pass.collector.submitCustomGeometry(pass.ps, type, draw);
    }
//?} else {
/*    public static void register(Identifier id, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
    }

    // Draws see-through geometry after the water.
    public static void afterWater(RenderPass pass, RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
        pass.after(type, draw);
    }
*///?}
}
