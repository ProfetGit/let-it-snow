package io.github.profetgit.letitsnow.fx;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;

/** Light for effects. A solid block's own cell has none, so anything that reads it there is drawn black. */
public final class Light {
    private Light() {}

    /** The game's light at this cell; inside a solid block, the brightest of the open air around it. */
    public static int at(BlockAndLightGetter level, BlockPos pos) {
        int light = LightCoordsUtil.getLightCoords(level, pos);
        return light != 0 || !level.getBlockState(pos).canOcclude() ? light : around(level, pos);
    }

    /** Corners too: where a wall meets a ceiling a cell touches open air only diagonally. */
    public static int around(BlockAndLightGetter level, BlockPos pos) {
        // block light sits in the low half of the packed value, sky light in the high
        int block = 0, sky = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    int l = LightCoordsUtil.getLightCoords(level, at.setWithOffset(pos, dx, dy, dz));
                    block = Math.max(block, l & 0xFFFF);
                    sky = Math.max(sky, l >>> 16);
                }
        return sky << 16 | block;
    }
}
