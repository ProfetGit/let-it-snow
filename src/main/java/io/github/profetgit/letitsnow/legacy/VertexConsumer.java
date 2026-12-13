package io.github.profetgit.letitsnow.legacy;

//? if <1.21 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;

// The later game's vertex calls. A vertex here has to be ended, in the format's own order, so it is held until the next one.
public final class VertexConsumer {
    private final com.mojang.blaze3d.vertex.VertexConsumer out;
    private final Vector3f at = new Vector3f(), normal = new Vector3f();
    private boolean held, colored, textured, overlaid, lit, shaded;
    private int r, g, b, a, overlay, light;
    private float u, v;

    public VertexConsumer(com.mojang.blaze3d.vertex.VertexConsumer out) {
        this.out = out;
    }

    public VertexConsumer addVertex(PoseStack.Pose pose, float x, float y, float z) {
        end();
        pose.pose().transformPosition(x, y, z, at);
        held = true;
        return this;
    }

    public VertexConsumer setColor(int argb) {
        r = argb >> 16 & 255;
        g = argb >> 8 & 255;
        b = argb & 255;
        a = argb >>> 24;
        colored = true;
        return this;
    }

    public VertexConsumer setColor(float red, float green, float blue, float alpha) {
        return setColor((int) (alpha * 255) << 24 | (int) (red * 255) << 16 | (int) (green * 255) << 8 | (int) (blue * 255));
    }

    public VertexConsumer setUv(float u, float v) {
        this.u = u;
        this.v = v;
        textured = true;
        return this;
    }

    public VertexConsumer setOverlay(int packed) {
        overlay = packed;
        overlaid = true;
        return this;
    }

    public VertexConsumer setLight(int packed) {
        light = packed;
        lit = true;
        return this;
    }

    public VertexConsumer setNormal(PoseStack.Pose pose, float x, float y, float z) {
        pose.normal().transform(normal.set(x, y, z));
        shaded = true;
        return this;
    }

    public void end() {
        if (!held) return;
        out.vertex(at.x, at.y, at.z);
        if (colored) out.color(r, g, b, a);
        if (textured) out.uv(u, v);
        if (overlaid) out.overlayCoords(overlay);
        if (lit) out.uv2(light);
        if (shaded) out.normal(normal.x, normal.y, normal.z);
        out.endVertex();
        held = colored = textured = overlaid = lit = shaded = false;
    }
}
*///?}
