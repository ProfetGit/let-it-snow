package io.github.profetgit.letitsnow.snow;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.letitsnow.LetItSnow;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;

/** An icicle whose roof is gone: it drops and shatters on the ground. */
final class IcicleFall extends SingleQuadParticle {
    static int shattered;
    private static Layer layer;
    private static boolean failed;
    private static Object art;
    private final int frame;

    private IcicleFall(ClientLevel level, double x, double y, double z, TextureAtlasSprite unused, int phase) {
        super(level, x, y, z, unused);
        frame = phase - 1;
        quadSize = 0.5f;
        lifetime = 200;
        hasPhysics = true;
        setSize(0.1f, 0.1f);
        xd = (random.nextDouble() - 0.5) * 0.02;
        zd = (random.nextDouble() - 0.5) * 0.02;
        yd = -random.nextDouble() * 0.04;
    }

    static void add(ClientLevel level, double x, double y, double z, int phase) {
        Object now = SnowCaps.snow();
        if (now != art) {
            art = now;
            layer = null;
            failed = false;
        }
        if (failed) return;
        Minecraft mc = Minecraft.getInstance();
        if (layer == null) layer = layer();
        if (layer == null) return;
        TextureAtlasSprite any = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(Identifier.withDefaultNamespace("generic_5"));
        mc.particleEngine.add(new IcicleFall(level, x, y, z, any, phase));
    }

    private static Layer layer() {
        Identifier id = Identifier.fromNamespaceAndPath(LetItSnow.ID, "icicle_fall");
        try (InputStream in = Minecraft.getInstance().getResourceManager()
                .open(Identifier.fromNamespaceAndPath(LetItSnow.ID, "textures/particle/icicle_fall.png"))) {
            NativeImage image = NativeImage.read(in);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
            return new Layer(true, id, RenderPipelines.TRANSLUCENT_PARTICLE, RenderPipelines.OIT_PARTICLE);
        } catch (Exception e) {
            failed = true;
            LetItSnow.LOG.warn("Icicle texture missing", e);
            return null;
        }
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) {
            remove();
            return;
        }
        yd -= 0.045;
        move(xd, yd, zd);
        yd *= 0.98;
        if (onGround) shatter();
    }

    private void shatter() {
        shattered++;
        remove();
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
        for (int i = 0; i < 6 + 4 * frame; i++)
            level.addParticle(ice, x + (random.nextDouble() - 0.5) * 0.5, y + 0.1, z + (random.nextDouble() - 0.5) * 0.5, 0, 0, 0);
        level.playLocalSound(x, y, z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.25f + 0.1f * frame, 1.6f - 0.15f * frame + random.nextFloat() * 0.2f, false);
    }

    @Override
    protected float getU0() {
        return frame / 3f;
    }

    @Override
    protected float getU1() {
        return (frame + 1) / 3f;
    }

    @Override
    protected float getV0() {
        return 0;
    }

    @Override
    protected float getV1() {
        return 1;
    }

    @Override
    protected Layer getLayer() {
        return layer;
    }
}
