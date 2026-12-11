package io.github.profetgit.letitsnow.snow;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.breath.Puff;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Loose snow thrown up by feet: a spray behind anything running through it, and a burst where something lands in it. */
public final class Kick {
    /** The highest point of every body now in the air, by entity id. */
    private static final Int2DoubleOpenHashMap AIR = new Int2DoubleOpenHashMap();
    /** Bursts and sprays since the game started, for the test scenes. */
    public static int landed, sprayed;

    private Kick() {}

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        Config c = Config.get();
        if (level == null || mc.player == null || mc.isPaused() || !c.enabled || !c.snowKick) {
            AIR.clear();
            return;
        }
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity body) || body.isSpectator() || body.distanceToSqr(mc.player) > 32 * 32) continue;
            if (body.isPassenger() || body.isInWater()) {
                AIR.remove(body.getId());
                continue;
            }
            if (!body.onGround()) {
                AIR.put(body.getId(), Math.max(body.getY(), AIR.getOrDefault(body.getId(), body.getY())));
                continue;
            }
            // others arrive a few ticks behind the word that they are down: wait until they have stopped sinking
            if (AIR.containsKey(body.getId()) && body.yo - body.getY() > 0.02) continue;
            boolean was = AIR.containsKey(body.getId());
            double fall = was ? AIR.remove(body.getId()) - body.getY() : 0;
            if (!snowy(level, body)) continue;
            double dx = body.getX() - body.xo, dz = body.getZ() - body.zo, speed = Math.hypot(dx, dz);
            // a hop is enough for a puff; a long drop throws more
            if (fall > 0.5) burst(level, body, Math.min(1, (fall - 0.5) / 3 + 0.35));
            else if (speed > (body == mc.player ? 0.24 : 0.17)) spray(level, body, dx / speed, dz / speed);
        }
    }

    private static boolean snowy(ClientLevel level, LivingEntity body) {
        BlockPos at = body.blockPosition();
        BlockState here = level.getBlockState(at);
        if (Warmth.at(at)) return false;
        BlockState under = level.getBlockState(at.below());
        return here.is(Blocks.SNOW) || here.is(Blocks.POWDER_SNOW) || under.is(Blocks.SNOW) || under.is(Blocks.SNOW_BLOCK);
    }

    private static void burst(ClientLevel level, LivingEntity body, double force) {
        RandomSource r = level.getRandom();
        double wide = body.getBbWidth() / 2, y = body.getY() + 0.12;
        int flakes = (int) (20 + 40 * force);
        for (int i = 0; i < flakes; i++) {
            double a = r.nextDouble() * Math.PI * 2, out = 0.06 + r.nextDouble() * 0.16 * (0.5 + force);
            level.addParticle(ParticleTypes.SNOWFLAKE, body.getX() + Math.cos(a) * wide, y, body.getZ() + Math.sin(a) * wide,
                Math.cos(a) * out, 0.05 + r.nextDouble() * 0.22 * force, Math.sin(a) * out);
        }
        // a low ring of white powder rolling out and settling
        int clouds = (int) (10 + 14 * force);
        for (int i = 0; i < clouds; i++) {
            double a = (i + r.nextDouble()) / clouds * Math.PI * 2, out = 0.05 + 0.1 * force * (0.6 + r.nextDouble() * 0.6);
            powder(level, new Vec3(body.getX() + Math.cos(a) * wide, y, body.getZ() + Math.sin(a) * wide),
                new Vec3(Math.cos(a) * out, 0.015 + r.nextDouble() * 0.03 * force, Math.sin(a) * out),
                (float) (0.13 + 0.1 * force + r.nextDouble() * 0.06), 16 + r.nextInt(14));
        }
        // and a few clumps thrown clear
        for (int i = 0; i < 4 + 8 * force; i++)
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), body.getX() + (r.nextDouble() - 0.5) * wide * 2, y, body.getZ() + (r.nextDouble() - 0.5) * wide * 2, 0, 0, 0);
        level.playLocalSound(body.getX(), body.getY(), body.getZ(), net.minecraft.sounds.SoundEvents.SNOW.breakSound().orElseThrow().value(), SoundSource.PLAYERS, (float) (0.3 + 0.5 * force), (float) (0.8 + r.nextDouble() * 0.2), false);
        landed++;
    }

    private static void spray(ClientLevel level, LivingEntity body, double fx, double fz) {
        RandomSource r = level.getRandom();
        double wide = body.getBbWidth() / 2;
        for (int i = 0; i < 5; i++) {
            double side = (r.nextDouble() - 0.5) * 2 * wide;
            level.addParticle(ParticleTypes.SNOWFLAKE, body.getX() - fx * 0.25 - fz * side, body.getY() + 0.1, body.getZ() - fz * 0.25 + fx * side,
                -fx * 0.07 + (r.nextDouble() - 0.5) * 0.06, 0.08 + r.nextDouble() * 0.12, -fz * 0.07 + (r.nextDouble() - 0.5) * 0.06);
        }
        for (int i = 0; i < 2; i++) {
            double side = (r.nextDouble() - 0.5) * 2 * wide;
            powder(level, new Vec3(body.getX() - fx * 0.3 - fz * side, body.getY() + 0.12, body.getZ() - fz * 0.3 + fx * side),
                new Vec3(-fx * 0.04 + (r.nextDouble() - 0.5) * 0.03, 0.02 + r.nextDouble() * 0.03, -fz * 0.04 + (r.nextDouble() - 0.5) * 0.03),
                (float) (0.09 + r.nextDouble() * 0.08), 12 + r.nextInt(10));
        }
        if (r.nextInt(4) == 0)
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), body.getX() - fx * 0.3, body.getY() + 0.1, body.getZ() - fz * 0.3, 0, 0, 0);
        sprayed++;
    }

    /** A soft white cloud of loose snow: it loses its push, then sinks back. */
    private static void powder(ClientLevel level, Vec3 at, Vec3 push, float size, int life) {
        Puff.add(level, at, push, -0.006, false, size, 1, life, false).setColor(0.8f, 0.86f, 0.96f);
    }

    public static void clear() {
        AIR.clear();
    }
}
