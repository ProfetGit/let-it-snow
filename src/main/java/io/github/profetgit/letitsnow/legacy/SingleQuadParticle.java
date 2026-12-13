package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.letitsnow.RenderPass;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

// The later game's textured quad particle. The particle engine here draws only its own few kinds of sheet, so it just moves
// these, and they are drawn with the mod's other effects.
public abstract class SingleQuadParticle extends Particle {
    public record Layer(boolean translucent, ResourceLocation textureAtlasLocation, Object pipeline) {
        public static final Layer TRANSLUCENT = new Layer(true, null, null);

        public Object pipelineProvider() {
            return null;
        }
    }

    private static final List<SingleQuadParticle> LIVE = new ArrayList<>();
    protected float quadSize = 0.1f;

    protected SingleQuadParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite unused) {
        super(level, x, y, z);
        LIVE.add(this);
    }

    protected abstract float getU0();

    protected abstract float getU1();

    protected abstract float getV0();

    protected abstract float getV1();

    protected abstract Layer getLayer();

    public float getQuadSize(float partial) {
        return quadSize;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partial) {}

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.NO_RENDER;
    }

    protected void draw(RenderPass pass, Camera camera, float partial) {
        Vec3 cam = pass.cam;
        float px = (float) (Mth.lerp(partial, xo, x) - cam.x), py = (float) (Mth.lerp(partial, yo, y) - cam.y),
            pz = (float) (Mth.lerp(partial, zo, z) - cam.z);
        float size = getQuadSize(partial), u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        int light = getLightColor(partial);
        pass.after(RenderType.entityTranslucent(getLayer().textureAtlasLocation()), (pose, out) -> {
            Vector3f c = new Vector3f();
            for (int v = 0; v < 4; v++) {
                c.set(v < 2 ? 1 : -1, v == 1 || v == 2 ? 1 : -1, 0).rotate(camera.rotation()).mul(size).add(px, py, pz);
                out.addVertex(pose, c.x, c.y, c.z).setColor(rCol, gCol, bCol, alpha).setUv(v < 2 ? u1 : u0, v == 1 || v == 2 ? v0 : v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            }
        });
    }

    public static void submit(RenderPass pass) {
        Minecraft mc = Minecraft.getInstance();
        LIVE.removeIf(p -> !p.isAlive() || p.level != mc.level);
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        for (SingleQuadParticle p : LIVE) p.draw(pass, mc.gameRenderer.getMainCamera(), partial);
    }
}
*///?}
