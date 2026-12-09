package io.github.profetgit.letitsnow.blizzard;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.wind.Wind;
import io.github.profetgit.letitsnow.snow.Cold;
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
 * Snow driven sideways by the mod's wind: in thunder or the strongest gusts of snowfall, streaks of vanilla snowflake
 * particles race across the land (they are particles, so shader packs draw them) and each gust lifts loose snow off the ground.
 */
public final class Blizzard {
    private static final RandomSource RANDOM = RandomSource.create();
    private static float level;
    private static double fed;
    /** Particles added since the game started, for the test scenes. */
    public static int spawned;

    private Blizzard() {}

    /** 0 calm .. 1 full blizzard, eased so it never pops. */
    public static float level() {
        return level;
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
            double t = Wind.time(world, 1);
            double force = Tune.get(Tune.BLIZZARD_FORCE);
            if (force > 0) target = (float) force;
            else {
                double edge = Tune.get(Tune.BLIZZARD_GUST);
                double blow = Math.clamp((Wind.gust(t, me.getX(), me.getZ()) - edge) / Math.max(0.05, 1 - edge), 0, 1);
                double thunder = world.getThunderLevel(1);
                target = (float) (rain * Math.min(1, thunder + (1 - thunder) * 0.7 * blow * blow * (3 - 2 * blow)));
            }
        }
        level = Mth.approach(level, target, target > level ? 1 / 100f : 1 / 60f);
        if (level < 0.02f) return;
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
