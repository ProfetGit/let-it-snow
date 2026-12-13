package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class Legacy {
    // NativeImage holds ABGR here
    public static void setPixel(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, swap(argb));
    }

    public static int getPixel(NativeImage image, int x, int y) {
        return swap(image.getPixelRGBA(x, y));
    }

    private static int swap(int c) {
        return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
    }

    public static com.mojang.blaze3d.vertex.PoseStack.Pose copy(com.mojang.blaze3d.vertex.PoseStack.Pose pose) {
        com.mojang.blaze3d.vertex.PoseStack held = new com.mojang.blaze3d.vertex.PoseStack();
        held.last().pose().set(pose.pose());
        held.last().normal().set(pose.normal());
        return held.last();
    }

    public static int rgb(float[] c) {
        return (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
    }

    public static boolean solid(BlockState state) {
        return state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    // the client never updates Level.skyDarken: the same 0..11 from the daylight it does know
    public static int skyDarken(Level level) {
        if (!(level instanceof net.minecraft.client.multiplayer.ClientLevel client)) return level.getSkyDarken();
        return Math.round((1 - Math.clamp((client.getSkyDarken(1) - 0.2f) / 0.8f, 0, 1)) * 11);
    }
}
*///?}
