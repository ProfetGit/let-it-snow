package io.github.profetgit.letitsnow.snow;

import com.mojang.blaze3d.platform.Transparency;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Snow on the sill under a window pane, outside only: the same cap that lies on fences, meshed with the chunk so the
 * game and shader packs light it like any snow. It covers the sill and hangs raggedly down the front of the block.
 * {@code weather.WindowGlass} says which sides of a pane have it and how deep.
 * Models are cached: after hot-swapping a change to their shape, reload resources (F3+T) to see it.
 */
public final class SillSnow {
    /** Per pane: for each horizontal direction two bits, 0 bare, 1 snow, 2 heavy snow. */
    private static final Map<Long, Integer> PANES = new ConcurrentHashMap<>();
    private static final Map<Key, Cap> CACHE = new ConcurrentHashMap<>();

    private record Key(int sides, int arms, int clump) {}

    private record Cap(TextureAtlasSprite top, BlockStateModel model) {}

    private SillSnow() {}

    /** True when this changes what is meshed. */
    public static boolean put(long pos, int sides) {
        Integer was = sides == 0 ? PANES.remove(pos) : PANES.put(pos, sides);
        return (was == null ? 0 : was) != sides;
    }

    public static int sides(long pos) {
        return PANES.getOrDefault(pos, 0);
    }

    public static Iterable<Long> positions() {
        return PANES.keySet();
    }

    public static int count() {
        return PANES.size();
    }

    public static void clear() {
        PANES.clear();
    }

    /** The snow to mesh with this pane, lit from the pane's own cell, or null. */
    public static BlockStateModel at(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof IronBarsBlock)) return null;
        Integer sides = PANES.get(pos.asLong());
        if (sides == null) return null;
        BlockPos under = pos.below();
        BlockState below = level.getBlockState(under);
        if (SnowCaps.soil(below) || !below.isFaceSturdy(level, under, Direction.UP)) return null;
        int arms = 0;
        if (state.getValue(IronBarsBlock.NORTH)) arms |= 1 << Direction.NORTH.get2DDataValue();
        if (state.getValue(IronBarsBlock.SOUTH)) arms |= 1 << Direction.SOUTH.get2DDataValue();
        if (state.getValue(IronBarsBlock.WEST)) arms |= 1 << Direction.WEST.get2DDataValue();
        if (state.getValue(IronBarsBlock.EAST)) arms |= 1 << Direction.EAST.get2DDataValue();
        // neighbouring panes take different hems
        Key key = new Key(sides, arms, Math.floorMod(pos.getX() + pos.getZ() + pos.getY(), 3));
        TextureAtlasSprite top = SnowCaps.snow();
        Cap cap = CACHE.get(key);
        if (cap == null || cap.top != top) CACHE.put(key, cap = new Cap(top, build(key, top)));
        return cap.model;
    }

    private static boolean arm(Key key, Direction d) {
        return (key.arms & 1 << d.get2DDataValue()) != 0;
    }

    private static BlockStateModel build(Key key, TextureAtlasSprite top) {
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int depth = key.sides >> d.get2DDataValue() * 2 & 3;
            if (depth == 0) continue;
            boolean alongX = d.getAxis() == Direction.Axis.Z, positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            boolean low = arm(key, alongX ? Direction.WEST : Direction.NORTH), high = arm(key, alongX ? Direction.EAST : Direction.SOUTH);
            float a0 = low ? 0 : 7, a1 = high ? 16 : 9;
            // from the pane's face out to a hair beyond the block's
            float near = positive ? 9 : -SnowCaps.PROUD, far = positive ? 16 + SnowCaps.PROUD : 7;
            float up = 2, down = depth == 2 ? 4 : 2;
            Vector3f from = new Vector3f(alongX ? a0 : near, -down, alongX ? near : a0), to = new Vector3f(alongX ? a1 : far, up, alongX ? far : a1);
            SnowCaps.face(quads, top, Transparency.NONE, from, to, Direction.UP,
                new CuboidFace.UVs(clamp(from.x), clamp(from.z), clamp(to.x), clamp(to.z)));
            TextureAtlasSprite hem = SnowCaps.sprite((depth == 2 ? "snow_sill_deep_" : "snow_sill_") + key.clump);
            CuboidFace.UVs uv = new CuboidFace.UVs(a0, 0, a1, up + down);
            SnowCaps.face(quads, hem, Transparency.TRANSPARENT, from, to, d, uv);
            // the side against the pane, seen from the room: a tenth of a texel off the glass, so the two never fight
            float at = positive ? near + 0.1f : far - 0.1f;
            SnowCaps.face(quads, top, Transparency.NONE, new Vector3f(alongX ? a0 : at, 0, alongX ? at : a0), new Vector3f(alongX ? a1 : at, up, alongX ? at : a1),
                d.getOpposite(), new CuboidFace.UVs(a0, 16 - up, a1, 16));
            // the cut end of the layer, where the pane stops short of its block
            if (!low) SnowCaps.face(quads, hem, Transparency.TRANSPARENT, from, to, alongX ? Direction.WEST : Direction.NORTH,
                new CuboidFace.UVs(0, 0, Math.min(16, far - near), up + down));
            if (!high) SnowCaps.face(quads, hem, Transparency.TRANSPARENT, from, to, alongX ? Direction.EAST : Direction.SOUTH,
                new CuboidFace.UVs(0, 0, Math.min(16, far - near), up + down));
        }
        return new SnowCaps.Model(List.copyOf(quads), new Material.Baked(top, false), 0, true);
    }

    private static float clamp(float v) {
        return Math.clamp(v, 0, 16);
    }
}
