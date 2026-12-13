package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;

public final class LightCoordsUtil {
    public static int getLightCoords(BlockAndTintGetter level, BlockPos pos) {
        return LevelRenderer.getLightColor(level, pos);
    }

    public static int pack(int block, int sky) {
        return block << 4 | sky << 20;
    }

    public static int block(int light) {
        return light >> 4 & 15;
    }

    public static int sky(int light) {
        return light >> 20 & 15;
    }
}
*///?}
