package io.github.profetgit.letitsnow.snow;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class Cold {
    private Cold() {}

    public static boolean at(Level level, BlockPos pos) {
        return level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel());
    }

    /** The ground as it looks under snow laid over it: grass shows its snowy sides. */
    public static BlockState under(BlockState ground) {
        return ground.hasProperty(BlockStateProperties.SNOWY) ? ground.setValue(BlockStateProperties.SNOWY, true) : ground;
    }
}
