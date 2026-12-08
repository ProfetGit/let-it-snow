package io.github.profetgit.letitsnow.fx;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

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
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
        return whiteId = id;
    }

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
}
