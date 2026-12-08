package io.github.profetgit.letitsnow.pop;

import io.github.profetgit.letitsnow.LetItSnow;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Whether an Iris shader pack is in use (reflective, no Iris dependency). */
public final class ShaderPack {
    private static MethodHandle inUse;
    private static boolean tried;

    private ShaderPack() {}

    public static boolean active() {
        if (!tried) {
            tried = true;
            // Oculus (Iris for Embeddium, 1.20.1 Forge) keeps Iris's classes under its own mod id
            if (LetItSnow.platform().isModLoaded("iris") || LetItSnow.platform().isModLoaded("oculus")) {
                try {
                    try {
                        inUse = MethodHandles.publicLookup().findStatic(Class.forName("net.irisshaders.iris.Iris"), "isPackInUseQuick",
                            MethodType.methodType(boolean.class));
                    } catch (NoSuchMethodException old) {
                        // older Oculus builds (1.7.0) only answer through the public API
                        Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                        inUse = MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class))
                            .bindTo(api.getMethod("getInstance").invoke(null));
                    }
                } catch (Throwable t) {
                    LetItSnow.LOG.warn("Let it snow!: can't ask Iris whether a shader pack is on ({})", t.toString());
                }
            }
        }
        if (inUse == null) return false;
        try {
            return (boolean) inUse.invokeExact();
        } catch (Throwable t) {
            inUse = null;
            return false;
        }
    }
}
