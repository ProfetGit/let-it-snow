package io.github.profetgit.letitsnow.winter;

import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.snow.SnowFill;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Winter that arrives: a thin snow layer drawn into the open air above natural ground, coming in patches as
 * {@link #progress} rises and leaving the same way. Only in the chunk mesh, never in the world. A layer of one has no
 * collision in the game either, so what is seen matches what is walked on.
 */
public final class Winter {
    private static volatile float progress;
    private static volatile ClientLevel world;
    private static float lapAt;
    /** Per section, the progress its mesh was built at: what is on screen there. */
    private static final Map<Long, Float> MESHED = new ConcurrentHashMap<>();
    private static final IntArrayList LAP = new IntArrayList();
    /** Sections re-meshed by the last tick and in all, for the self test. */
    public static int marked, laps;

    private Winter() {}

    /** Winter everywhere has mostly arrived here: the whole Overworld counts as cold. */
    public static boolean everywhere(Level level) {
        return progress > 0.5f && level.dimension() == Level.OVERWORLD;
    }

    public static boolean cold(Level level, BlockPos pos) {
        var biome = level.getBiome(pos).value();
        // deserts and savannas get no winter snow on the ground, so none on what stands there either
        return everywhere(level) && biome.hasPrecipitation() || biome.coldEnoughToSnow(pos, level.getSeaLevel());
    }

    private static boolean arrived;

    public static float progress() {
        return progress;
    }

    /** The snow to draw above this ground block (into a plant's cell if one stands there), or null. Mesher threads. */
    public static BlockState over(BlockAndLightGetter level, BlockPos pos, BlockState ground) {
        if (world == null || ground.isAir()) return null;
        float p = progress;
        Long section = SectionPos.asLong(pos);
        Float was = MESHED.get(section);
        if (p <= 0) {
            if (was != null) MESHED.remove(section);
            return null;
        }
        if (was == null || was != p) MESHED.put(section, p);
        return at(level, pos, ground, p);
    }

    /** Whether snow is on screen over this ground block now (a section keeps its look until re-meshed). */
    public static boolean shown(BlockAndLightGetter level, BlockPos pos) {
        Float p = MESHED.get(SectionPos.asLong(pos));
        BlockState ground = level.getBlockState(pos);
        return p != null && at(level, pos, ground, p) != null;
    }

    private static BlockState at(BlockAndLightGetter level, BlockPos pos, BlockState ground, float p) {
        ClientLevel w = world;
        if (w == null) return null;
        BlockPos above = pos.above();
        BlockState there = level.getBlockState(above);
        if (!there.isAir() && !(there.getBlock() instanceof VegetationBlock && !(there.getBlock() instanceof LilyPadBlock))) return null;
        if (!there.getFluidState().isEmpty() || !covered(pos.getX(), pos.getZ(), p)) return null;
        // open sky only, and nothing close by warm enough to keep it off
        if (level.getBrightness(LightLayer.SKY, above) < 15 || level.getBrightness(LightLayer.BLOCK, above) >= 12) return null;
        if (!holds(level, pos, ground) || !w.getBiome(pos).value().hasPrecipitation()) return null;
        // a glass roof lets the light through, not the snow
        if (w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) > above.getY()) return null;
        // real snow beside a plant already fills it
        if (!there.isAir() && SnowFill.at(level, above, there) != null) return null;
        return Blocks.SNOW.defaultBlockState();
    }

    /** Whether snow is being drawn over the ground block here: for the meshers and for copies made now. */
    public static boolean lies(BlockAndLightGetter level, BlockPos ground) {
        float p = progress;
        BlockState s = level.getBlockState(ground);
        return p > 0 && at(level, ground, s, p) != null;
    }

    /** The ground as it looks under that snow: grass shows its snowy sides. */
    public static BlockState under(BlockState ground) {
        return ground.hasProperty(BlockStateProperties.SNOWY) ? ground.setValue(BlockStateProperties.SNOWY, true) : ground;
    }

    /** Anything the game would lay snow on; leaves wear their own caps. */
    private static boolean holds(BlockAndLightGetter level, BlockPos pos, BlockState s) {
        if (s.isAir() || s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK)
            || s.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER) || !s.getFluidState().isEmpty()) return false;
        return s.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER)
            || net.minecraft.world.level.block.Block.isFaceFull(s.getCollisionShape(level, pos), net.minecraft.core.Direction.UP);
    }

    /** Each column has its own moment: drifts a few blocks wide, ragged at the edges. */
    public static boolean snowyAt(double x, double z) {
        float p = progress;
        return p > 0 && covered(Mth.floor(x), Mth.floor(z), p);
    }

    private static boolean covered(int x, int z, float p) {
        if (p >= 1) return true;
        float t = 0.7f * noise(x / 6f, z / 6f) + 0.3f * hash(x * 7 + 3, z * 13 + 5);
        return p > 0.08f + 0.84f * t;
    }

    private static float noise(float x, float z) {
        int ix = Mth.floor(x), iz = Mth.floor(z);
        float fx = Mth.smoothstep(x - ix), fz = Mth.smoothstep(z - iz);
        return Mth.lerp(fz, Mth.lerp(fx, hash(ix, iz), hash(ix + 1, iz)), Mth.lerp(fx, hash(ix, iz + 1), hash(ix + 1, iz + 1)));
    }

    private static float hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        Config c = Config.get();
        float target = c.enabled && c.winter && level.dimension() == Level.OVERWORLD ? 1 : 0;
        if (world != level) {
            // a world joined in winter is already white
            progress = target;
            // chunks meshed before this first tick came out bare
            lapAt = target > 0 ? -1 : 0;
            LAP.clear();
            MESHED.clear();
            world = level;
        }
        if (progress != target) {
            float step = (float) (1 / Math.max(20, Tune.get(Tune.WINTER_SECONDS) * 20));
            progress = target > progress ? Math.min(target, progress + step) : Math.max(target, progress - step);
        }
        if (everywhere(level) != arrived) {
            arrived = !arrived;
            SnowCaps.clear();
        }
        marked = 0;
        if (LAP.isEmpty()) {
            if (progress == lapAt) return;
            lapAt = progress;
            laps++;
            level.clearTintCaches();
            lap(mc, level);
        }
        int budget = (int) Math.max(1, Tune.get(Tune.WINTER_REMESH));
        BlockPos me = mc.player.blockPosition();
        while (marked < budget && !LAP.isEmpty()) {
            int packed = LAP.popInt();
            int cx = (me.getX() >> 4) + (short) (packed >> 16), cz = (me.getZ() >> 4) + (short) packed;
            if (!level.hasChunk(cx, cz)) continue;
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int x = 1; x < 16; x += 4)
                for (int z = 1; z < 16; z += 4) {
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (cx << 4) + x, (cz << 4) + z);
                    low = Math.min(low, h);
                    high = Math.max(high, h);
                }
            // under tree crowns the ground lies well below the map
            for (int sy = SectionPos.blockToSectionCoord(low - 12); sy <= SectionPos.blockToSectionCoord(high); sy++) {
                mc.levelExtractor.setSectionDirty(cx, sy, cz);
                marked++;
            }
        }
    }

    /** Every chunk in view, in no order, so no front sweeps across the land. */
    private static void lap(Minecraft mc, ClientLevel level) {
        int r = mc.options.getEffectiveRenderDistance();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) LAP.add(dx << 16 | dz & 0xffff);
        for (int i = LAP.size() - 1; i > 0; i--) {
            int j = level.getRandom().nextInt(i + 1), t = LAP.getInt(i);
            LAP.set(i, LAP.getInt(j));
            LAP.set(j, t);
        }
    }

    public static void clear() {
        world = null;
        progress = 0;
        LAP.clear();
        MESHED.clear();
    }
}
