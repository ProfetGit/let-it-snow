package io.github.profetgit.letitsnow.winter;

import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Grass and fern standing in arrived winter snow turn to dry straw with snow caught on the tips. Picture only. */
public final class WinterPlants {
    private record Cached(TextureAtlasSprite sprite, BlockStateModel model) {}

    private static final Map<String, Cached> MODELS = new ConcurrentHashMap<>();

    private WinterPlants() {}

    /** The model to draw for this plant while snow lies under it, or null. */
    public static BlockStateModel at(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        String name = name(state);
        if (name == null) return null;
        boolean upper = state.getBlock() instanceof DoublePlantBlock && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
        if (!Winter.lies(level, pos.below(upper ? 2 : 1))) return null;
        TextureAtlasSprite sprite = SnowCaps.sprite(name);
        Cached c = MODELS.get(name);
        // a resource reload stitches new sprites
        if (c == null || c.sprite != sprite) MODELS.put(name, c = new Cached(sprite, SnowCaps.cross(sprite)));
        return c.model;
    }

    private static String name(BlockState s) {
        Block b = s.getBlock();
        if (b == Blocks.SHORT_GRASS) return "winter_grass";
        if (b == Blocks.FERN) return "winter_fern";
        if (b != Blocks.TALL_GRASS && b != Blocks.LARGE_FERN) return null;
        String half = s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? "_top" : "_bottom";
        return (b == Blocks.TALL_GRASS ? "winter_tall_grass" : "winter_large_fern") + half;
    }
}
