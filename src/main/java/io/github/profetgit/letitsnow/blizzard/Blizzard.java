package io.github.profetgit.letitsnow.blizzard;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.wind.Wind;
import io.github.profetgit.letitsnow.snow.Cold;
import io.github.profetgit.letitsnow.snow.Snowfall;
import net.minecraft.world.level.LightLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Snow driven sideways by the mod's wind: in a thunderstorm {@code Snowfall} drives its flakes into streaks and the fog closes in. With the mod's
 * snowfall off, vanilla snowflake particles blow across the land instead.
 */
public final class Blizzard {
    private static final RandomSource RANDOM = RandomSource.create();
    private static float level;
    private static float outside;
    private static float thick = 1;
    private static Howl howl;
    private static double fed;
    /** Particles added since the game started, for the test scenes. */
    public static int spawned;

    private Blizzard() {}

    /** 0 calm .. 1 full blizzard, eased so it never pops. */
    public static float level() {
        return level;
    }

    /** How thick the white-out is here: the blizzard, less under cover. */
    public static float whiteout() {
        return Math.min(1, level * thick) * outside * outside;
    }

    /** 0..1 how hard the wind is heard: quieter under cover, never silent while the storm is on. */
    static float howling() {
        return level * (0.25f + 0.75f * outside);
    }

    public static void tick(Minecraft mc) {
        ClientLevel world = mc.level;
        Config c = Config.get();
        if (world == null || mc.player == null || !c.enabled || !c.blizzard || mc.isPaused()) {
            level = Mth.approach(level, 0, 0.05f);
            return;
        }
        BlockPos me = mc.player.blockPosition();
        float rain = world.getRainLevel(1);
        float target = 0;
        if (rain > 0 && Cold.at(world, me)) {
            double force = Tune.get(Tune.BLIZZARD_FORCE);
            if (force > 0) target = (float) force;
            else {
                double edge = Tune.get(Tune.BLIZZARD_GUST);
                double t = Wind.time(world, 1);
                double blow = Math.clamp((Wind.gust(t, me.getX(), me.getZ()) - edge) / Math.max(0.05, 1 - edge), 0, 1);
                target = (float) (rain * world.getThunderLevel(1) * (0.8 + 0.2 * blow));
            }
        }
        // the white-out closes in only where the sky can be seen
        outside = Mth.approach(outside, world.getBrightness(LightLayer.SKY, BlockPos.containing(mc.player.getEyePosition())) / 15f, 0.03f);
        double here = Wind.gust(Wind.time(world, 1), me.getX(), me.getZ());
        thick = Mth.approach(thick, (float) (0.8 + 0.3 * here), 0.01f);
        if (level > 0.02f && (howl == null || !mc.getSoundManager().isActive(howl))) mc.getSoundManager().play(howl = new Howl());
        level = Mth.approach(level, target, target > level ? 1 / 100f : 1 / 60f);
        // the mod's own flakes make the blizzard; these particles stand in when they are off
        if (level < 0.02f || Snowfall.on()) return;
        ParticleStatus status = mc.options.particles().get();
        if (status == ParticleStatus.MINIMAL) return;
        double t = Wind.time(world, 1);
        double dir = Wind.direction(t);
        double range = Tune.get(Tune.BLIZZARD_RANGE);
        fed += Tune.get(Tune.BLIZZARD_DENSITY) * level * (status == ParticleStatus.DECREASED ? 0.5 : 1);
        int count = (int) fed;
        fed -= count;
        for (int i = 0; i < count; i++) {
            double x = me.getX() + 0.5 + (RANDOM.nextDouble() * 2 - 1) * range;
            double z = me.getZ() + 0.5 + (RANDOM.nextDouble() * 2 - 1) * range;
            double gust = Wind.gust(t, x, z);
            double speed = Tune.get(Tune.BLIZZARD_SPEED) * (0.5 + gust) * (0.7 + 0.6 * RANDOM.nextDouble());
            int top = world.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            double y;
            double lift = 0;
            if (RANDOM.nextInt(3) == 0) {
                // loose snow rising off the ground where the snow lies
                BlockPos ground = new BlockPos((int) Math.floor(x), top, (int) Math.floor(z));
                var s = world.getBlockState(ground);
                var under = world.getBlockState(ground.below());
                if (!s.is(Blocks.SNOW) && !under.is(Blocks.SNOW_BLOCK) && !under.is(Blocks.SNOW)) continue;
                y = top + 0.1 + RANDOM.nextDouble() * 0.5;
                lift = 0.02 + 0.05 * gust;
                speed *= 0.6;
            } else {
                y = me.getY() + 1 + (RANDOM.nextDouble() * 2 - 1) * 7;
                if (y < top) continue;
            }
            world.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, Math.cos(dir) * speed, lift - 0.01, Math.sin(dir) * speed);
            spawned++;
        }
    }

    public static void clear() {
        level = 0;
        fed = 0;
    }
}
