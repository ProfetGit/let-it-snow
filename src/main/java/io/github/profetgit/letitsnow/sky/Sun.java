package io.github.profetgit.letitsnow.sky;

import io.github.profetgit.letitsnow.pop.ShaderPack;
import net.minecraft.util.Mth;

final class Sun {
    private static java.lang.reflect.Method sunPath;
    private static Object iris;
    private static boolean irisTried;

    private Sun() {}

    /** The pack's sun path rotation in radians; 0 without a shader pack. */
    static float tilt() {
        if (!ShaderPack.active()) return 0;
        try {
            if (!irisTried) {
                irisTried = true;
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                sunPath = api.getMethod("getSunPathRotation");
            }
            return sunPath == null ? 0 : (float) sunPath.invoke(iris) * Mth.DEG_TO_RAD;
        } catch (ReflectiveOperationException e) {
            sunPath = null;
            return 0;
        }
    }
}
