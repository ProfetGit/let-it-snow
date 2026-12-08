package io.github.profetgit.letitsnow.fx;

import io.github.profetgit.letitsnow.RenderPass;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Texels pressed on a block's top: a see-through dark tint, so what shows is the block's own texture one step darker,
 * whatever lights it. The render-type adapter for prints: vanilla's entity-shadow type (no depth write, pulled a hair
 * towards the eye, so it cannot z-fight).
 */
public final class Decals {
    /** One world texel: its north-west corner and colour. */
    public record Texel(double x, double y, double z, int argb) {}

    private static RenderType type;

    private Decals() {}

    /** Flat rectangles on block tops, in world coordinates. */
    public interface Quads {
        void rect(double x0, double y, double z0, double x1, double z1, int argb);
    }

    public static void batch(RenderPass pass, java.util.function.Consumer<Quads> fill) {
        if (type == null) type = RenderTypes.entityShadow(Texels.white());
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> fill.accept((x0, y, z0, x1, z1, argb) -> {
            float ax = (float) (x0 - cx), bx = (float) (x1 - cx), az = (float) (z0 - cz), bz = (float) (z1 - cz), fy = (float) (y - cy);
            for (int v = 0; v < 4; v++) {
                buffer.addVertex(pose, v >= 2 ? bx : ax, fy, v == 1 || v == 2 ? bz : az).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
            }
        }));
    }

    public static void submit(RenderPass pass, List<Texel> texels) {
        if (texels.isEmpty()) return;
        if (type == null) type = RenderTypes.entityShadow(Texels.white());
        double cx = pass.cam.x, cy = pass.cam.y, cz = pass.cam.z;
        pass.ps.pushPose();
        pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> {
            for (Texel t : texels) {
                float x0 = (float) (t.x - cx), y = (float) (t.y - cy), z0 = (float) (t.z - cz);
                for (int v = 0; v < 4; v++) {
                    float vx = v >= 2 ? x0 + 0.0625f : x0;
                    float vz = v == 1 || v == 2 ? z0 + 0.0625f : z0;
                    buffer.addVertex(pose, vx, y, vz).setColor(t.argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
                }
            }
        });
        pass.ps.popPose();
    }
}
