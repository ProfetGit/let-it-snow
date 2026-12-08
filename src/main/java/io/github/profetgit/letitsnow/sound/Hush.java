package io.github.profetgit.letitsnow.sound;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.winter.Winter;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/**
 * Snow falling on covered ground muffles far-off sounds. Each playing sound gets a low-pass filter by its distance;
 * only a sound made indoors and heard indoors stays clear, as do sounds with no place in the world (music, buttons).
 */
public final class Hush {
    private static volatile float level;
    private static volatile Vec3 ear = Vec3.ZERO;
    private static volatile float near = 4, far = 24, gain = 0.6f, high = 0.1f;
    /** Heights of the roofs and ground around the player, copied for the sound thread. */
    private static final int ROOFS = 64, SIDE = 2 * ROOFS + 1;
    private record Roofs(int x, int z, int[] top) {}
    private static volatile Roofs roofs;
    private static volatile boolean indoors;
    private static float target;
    private static int wait;

    // sound thread only
    private static final Set<Integer> MUFFLED = new HashSet<>();
    private static int filter;
    public static volatile int applied;

    private Hush() {}

    public static float level() {
        return level;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            level = target = 0;
            return;
        }
        ear = mc.player.getEyePosition();
        near = (float) Tune.get(Tune.HUSH_NEAR);
        far = (float) Math.max(near + 1, Tune.get(Tune.HUSH_FAR));
        gain = (float) Mth.clamp(Tune.get(Tune.HUSH_GAIN), 0, 1);
        high = (float) Mth.clamp(Tune.get(Tune.HUSH_HIGH), 0, 1);
        if (--wait <= 0) {
            wait = 10;
            float now = snowy(mc.level, mc.player.blockPosition()) ? 1 : 0;
            if (now != target) LetItSnow.LOG.info("Let it snow!: hush {} at {}", now > 0 ? "on" : "off", mc.player.blockPosition().toShortString());
            target = now;
            if (now > 0 || level > 0) scan(mc.level, mc.player.blockPosition());
        }
        level = Mth.approach(level, target, 1 / 30f);
        indoors = !open(mc.player.getEyePosition());
    }

    private static void scan(ClientLevel world, BlockPos me) {
        int[] top = new int[SIDE * SIDE];
        for (int dx = 0; dx < SIDE; dx++)
            for (int dz = 0; dz < SIDE; dz++)
                top[dx * SIDE + dz] = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, me.getX() - ROOFS + dx, me.getZ() - ROOFS + dz);
        roofs = new Roofs(me.getX() - ROOFS, me.getZ() - ROOFS, top);
    }

    /** Nothing built or dug over this spot; spots too far off to know count as open. */
    public static boolean open(Vec3 at) {
        Roofs r = roofs;
        if (r == null) return true;
        int dx = Mth.floor(at.x) - r.x, dz = Mth.floor(at.z) - r.z;
        return dx < 0 || dz < 0 || dx >= SIDE || dz >= SIDE || Mth.floor(at.y) + 1 >= r.top[dx * SIDE + dz];
    }

    private static boolean snowy(ClientLevel world, BlockPos me) {
        Config c = Config.get();
        if (!c.enabled || !c.hush || !world.isRaining()) return false;
        if (!Winter.cold(world, me)) return false;
        if (Winter.progress() > 0.5f) return true;
        int covered = 0;
        for (int dx = -8; dx <= 8; dx += 4)
            for (int dz = -8; dz <= 8; dz += 4) {
                BlockPos top = new BlockPos(me.getX() + dx,
                    world.getHeight(Heightmap.Types.MOTION_BLOCKING, me.getX() + dx, me.getZ() + dz), me.getZ() + dz);
                if (world.getBlockState(top).is(Blocks.SNOW) || world.getBlockState(top.below()).is(Blocks.SNOW)
                    || world.getBlockState(top.below()).is(Blocks.SNOW_BLOCK)) covered++;
            }
        return covered >= 6;
    }

    /** Sound thread: set or lift the filter on one playing source. */
    public static void apply(int source) {
        float amount = 0;
        if (level > 0 && AL10.alGetSourcei(source, AL10.AL_SOURCE_RELATIVE) == AL10.AL_FALSE) {
            float[] x = new float[1], y = new float[1], z = new float[1];
            AL10.alGetSource3f(source, AL10.AL_POSITION, x, y, z);
            Vec3 at = new Vec3(x[0], y[0], z[0]);
            if (!indoors || open(at))
                amount = level * Mth.clamp((float) (ear.distanceTo(at) - near) / (far - near), 0, 1);
        }
        if (amount <= 0) {
            // only lift what we set, so other sound mods keep their own filters
            if (MUFFLED.remove(source)) AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            return;
        }
        if (!EXTEfx.alIsFilter(filter) || filter == 0) {
            if (!ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(ALC10.alcGetCurrentContext()), "ALC_EXT_EFX")) return;
            filter = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
        }
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, Mth.lerp(amount, 1, gain));
        EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, Mth.lerp(amount, 1, high));
        AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
        MUFFLED.add(source);
        applied++;
    }
}
