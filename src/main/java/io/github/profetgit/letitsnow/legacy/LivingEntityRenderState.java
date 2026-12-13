package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class LivingEntityRenderState {
    public final double x, y, z;
    public final boolean isInvisible;
    public final int lightCoords;
    public final float boundingBoxHeight;

    public LivingEntityRenderState(LivingEntity e, float partial, int light) {
        Vec3 at = e.getPosition(partial);
        x = at.x;
        y = at.y;
        z = at.z;
        isInvisible = e.isInvisible();
        lightCoords = light;
        boundingBoxHeight = e.getBbHeight();
    }
}
*///?}
