package io.github.profetgit.letitsnow.compat;

import io.github.profetgit.letitsnow.LetItSnow;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.state.BlockState;

/** Tells the shader pack which block extra terrain geometry belongs to. Reflective, no Iris dependency. */
public final class IrisCompat {
    private static volatile java.lang.reflect.Method terrainBegin, idsMap;
    private static volatile Object settings;
    private static volatile Class<?> encoder;

    /** Sets Iris's block id on Sodium's chunk block renderer. Mesher threads. */
    public static void terrain(Object renderer, BlockState state, net.minecraft.core.BlockPos pos) {
        if (!LetItSnow.platform().isModLoaded("iris")) return;
        try {
            if (idsMap == null) {
                // looked up once: the mesher asks for many blocks
                ClassLoader loader = renderer.getClass().getClassLoader();
                encoder = Class.forName("net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface", false, loader);
                Class<?> type = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", true, loader);
                settings = type.getField("INSTANCE").get(null);
                idsMap = type.getMethod("getBlockStateIds");
            }
            if (!encoder.isInstance(renderer)) return;
            Object map = idsMap.invoke(settings);
            if (map == null) return;
            if (terrainBegin == null) terrainBegin = encoder.getMethod("beginBlock", int.class, byte.class, byte.class, int.class, int.class, int.class);
            terrainBegin.invoke(renderer, ((Object2IntMap<?>) map).getOrDefault(state, -1), (byte) 0, (byte) state.getLightEmission(),
                pos.getX(), pos.getY(), pos.getZ());
        } catch (ReflectiveOperationException e) {
            LetItSnow.LOG.debug("Let it snow!: no Iris terrain id ({})", e.toString());
        }
    }

    private IrisCompat() {}
}
