package io.github.profetgit.letitsnow.breath;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.wind.Wind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;

/** Cold breath: where it would snow, everything that breathes fogs the air. */
public final class Breath {
    private static final int ROOF_HIGH = 48;
    private static final class Lungs {
        int next, sprinted, heavy, exhale, length;
        boolean seen;
        /** This one's own tempo. */
        final double pace = 0.85 + 0.3 * RANDOM.nextDouble();
        /** The breath going out now: how deep, how hard, and where the head pointed when it began. */
        double depth, hard;
        float yaw, pitch;
        /** The last mote of each jet, so the next one joins up with it. */
        final Puff[] last = new Puff[2];
    }

    /** How far ahead of and below the eyes the mouth is on a grown animal, in blocks. */
    private static final Map<String, double[]> MOUTHS = new HashMap<>();

    private static void mouth(String id, double ahead, double below) {
        MOUTHS.put("minecraft:" + id, new double[] {ahead, below});
    }

    static {
        mouth("cow", 0.95, 0.15);
        mouth("mooshroom", 0.95, 0.15);
        mouth("pig", 0.95, 0.15);
        mouth("sheep", 0.9, 0.1);
        mouth("chicken", 0.4, 0.05);
        mouth("horse", 1.2, 0.1);
        mouth("donkey", 1.1, 0.1);
        mouth("mule", 1.15, 0.1);
        mouth("llama", 0.8, 0.1);
        mouth("trader_llama", 0.8, 0.1);
        mouth("camel", 1.7, 0.1);
        mouth("goat", 0.8, 0.1);
        mouth("wolf", 0.7, 0.1);
        mouth("fox", 0.75, 0.08);
        mouth("cat", 0.55, 0.08);
        mouth("ocelot", 0.55, 0.08);
        mouth("polar_bear", 1.4, 0.2);
        mouth("panda", 1.15, 0.25);
        mouth("rabbit", 0.35, 0.05);
        mouth("frog", 0.35, 0.05);
        mouth("sniffer", 2.1, 0.2);
        mouth("armadillo", 0.6, 0.1);
        mouth("villager", 0.32, 0.17);
        mouth("wandering_trader", 0.32, 0.17);
    }

    /** Big muzzles blow two jets, down and apart. */
    private static final Set<String> SNORTERS = Set.of("minecraft:cow", "minecraft:mooshroom", "minecraft:horse",
        "minecraft:donkey", "minecraft:mule", "minecraft:camel", "minecraft:sniffer");

    private static final Set<String> PEOPLE = Set.of("minecraft:player", "minecraft:pillager", "minecraft:vindicator",
        "minecraft:evoker", "minecraft:illusioner", "minecraft:witch", "minecraft:piglin", "minecraft:piglin_brute");

    private static final Map<Integer, Lungs> LUNGS = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    /** Puffs by entity type id, for the test scenes. */
    public static final Map<String, Integer> COUNTS = new HashMap<>();
    private static int skip;

    private Breath() {}

    public static void clear() {
        LUNGS.clear();
    }

    private static boolean breathes(LivingEntity e) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        Config c = Config.get();
        if (c.breathersOff.contains(id)) return false;
        return MOUTHS.containsKey(id) || PEOPLE.contains(id) || e instanceof Player || c.breathersExtra.contains(id);
    }

    /** The spot where rain turns to snow. */
    public static boolean cold(ClientLevel level, BlockPos pos) {
        return io.github.profetgit.letitsnow.winter.Winter.cold(level, pos);
    }

    /** The roof overhead is rock, ice, snow or earth, or too far up to see: a cave, as cold as outside. */
    private static boolean cave(ClientLevel level, Vec3 eye) {
        BlockPos.MutableBlockPos p = BlockPos.containing(eye).mutable();
        for (int i = 0; i < 48; i++) {
            var s = level.getBlockState(p.move(Direction.UP));
            if (s.getBlock() instanceof LeavesBlock || s.getCollisionShape(level, p).isEmpty()) continue;
            return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.DIRT)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE);
        }
        return true;
    }

    /** Under a built roof with walls (or more roof) on at least three sides, so one open door still counts. */
    private static boolean indoors(ClientLevel level, Vec3 eye) {
        if (!roofed(level, eye, 0, 0) || cave(level, eye)) return false;
        int closed = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean open = false;
            for (int i = 1; i <= 8 && !open; i++) {
                BlockPos p = BlockPos.containing(eye).relative(side, i);
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
                open = !roofed(level, eye, side.getStepX() * i, side.getStepZ() * i);
            }
            if (!open) closed++;
        }
        return closed >= 3;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || !level.tickRateManager().runsNormally()) return;
        Config c = Config.get();
        if (!c.enabled || !c.breath || mc.options.particles().get() == ParticleStatus.MINIMAL) {
            LUNGS.clear();
            return;
        }
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        double range = Tune.get(Tune.BREATH_RANGE);
        List<LivingEntity> near = new ArrayList<>();
        for (Entity e : level.entitiesForRendering())
            if (e instanceof LivingEntity l && l.isAlive() && !l.isInvisible() && !l.isSpectator() && !l.isSleeping()
                && l.distanceToSqr(cam) < range * range && breathes(l)) near.add(l);
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(cam)));
        int limit = (int) Tune.get(Tune.BREATH_COUNT);
        for (Lungs l : LUNGS.values()) l.seen = false;
        for (int i = 0; i < Math.min(limit, near.size()); i++) {
            LivingEntity e = near.get(i);
            Lungs l = LUNGS.get(e.getId());
            if (l == null) {
                l = new Lungs();
                l.next = 5 + RANDOM.nextInt((int) Math.max(1, Tune.get(Tune.BREATH_IDLE)));
                LUNGS.put(e.getId(), l);
            }
            l.seen = true;
            breathe(level, e, l);
        }
        LUNGS.values().removeIf(l -> !l.seen);
    }

    private static void breathe(ClientLevel level, LivingEntity e, Lungs l) {
        double speed = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo);
        boolean running = e.isSprinting() && speed > 0.15 || speed > 0.24;
        double after = Math.max(1, Tune.get(Tune.BREATH_HEAVY));
        if (running) {
            l.sprinted++;
            l.heavy = 0;
        } else {
            if (l.sprinted > 20) {
                l.heavy = (int) after;
                l.next = Math.min(l.next, 4 + RANDOM.nextInt(8));
            }
            l.sprinted = 0;
        }
        double calm = speed > 0.03 ? Tune.get(Tune.BREATH_WALK) : Tune.get(Tune.BREATH_IDLE);
        // out of breath: 1 right after a run, settling to 0
        double winded = l.heavy / after;
        double interval = running ? Tune.get(Tune.BREATH_SPRINT)
            : l.heavy > 0 ? Mth.lerp(winded, calm, Tune.get(Tune.BREATH_PANT)) : calm;
        if (l.heavy > 0) l.heavy--;
        l.next = Math.min(l.next, (int) (interval * 1.4));
        if (l.exhale < l.length && !e.isEyeInFluid(FluidTags.WATER)) {
            // one stream: a mote every tick, gaps filled below
            puff(level, e, l, l.exhale / (double) l.length);
            l.exhale++;
        }
        if (--l.next > 0) return;
        double hard = running ? 1 : winded;
        boolean sigh = !running && l.heavy == 0 && RANDOM.nextInt(9) == 0;
        double wait = interval * l.pace * (0.72 + 0.56 * RANDOM.nextDouble()) * (sigh ? 1.35 : 1);
        l.next = (int) Math.max(8, wait);
        if (e.isEyeInFluid(FluidTags.WATER)) return;
        BlockPos at = BlockPos.containing(e.getEyePosition());
        if (e.getTicksFrozen() <= 0 && (!cold(level, at) || indoors(level, e.getEyePosition()))) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.particles().get() == ParticleStatus.DECREASED && (++skip & 1) == 0) return;
        l.hard = hard;
        l.depth = sigh ? 1.3 : 0.75 + 0.4 * RANDOM.nextDouble() + 0.15 * hard;
        // a short push of air; it is the plume that lasts, not the blowing
        l.length = sigh ? 10 : (int) Math.round(Mth.lerp(hard, 6 + RANDOM.nextInt(3), 4 + RANDOM.nextInt(2)));
        l.exhale = 0;
        l.last[0] = l.last[1] = null;
        l.yaw = e.getViewYRot(1);
        l.pitch = e.getViewXRot(1);
        COUNTS.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
    }

    private static double jitter(double by) {
        return (RANDOM.nextDouble() - 0.5) * by;
    }

    /** One mote of the breath going out, {@code u} of the way through it. */
    private static void puff(ClientLevel level, LivingEntity e, Lungs l, double u) {
        Minecraft mc = Minecraft.getInstance();
        boolean own = e == mc.player && mc.options.getCameraType().isFirstPerson();
        if (own && (!Config.get().ownBreath || mc.player.isScoping())) return;
        // quick to start, the first motes fly farthest, the last stay by the mouth
        double strength = Math.clamp((u < 0.15 ? 0.75 + u : 1 - u) * l.depth * (0.95 + 0.1 * RANDOM.nextDouble()), 0.05, 1.3);
        // the mouth moves with the body, the aim stays what it was when the breath began
        Vec3 look = Vec3.directionFromRotation(l.pitch, l.yaw);
        Vec3 flat = Vec3.directionFromRotation(0, l.yaw);
        Vec3 right = new Vec3(-flat.z, 0, flat.x);
        Vec3 up = right.cross(look);
        Vec3 eye = e.getEyePosition();
        Vec3 body = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
        // a teleport is not a run
        body = body.lengthSqr() > 2 ? Vec3.ZERO : body;
        // walking into your own breath: it shows ahead, then you pass through it
        double lead = Math.max(0, body.dot(flat)) * Tune.get(Tune.BREATH_OWN_LEAD);
        body = body.scale(Tune.get(Tune.BREATH_CARRY));
        double size = Tune.get(Tune.BREATH_SIZE) * (1 + 0.15 * l.hard);
        double out = Tune.get(Tune.BREATH_OUT) * (1 + 0.3 * l.hard);
        double rise = Tune.get(Tune.BREATH_RISE);
        float alpha = (float) Tune.get(Tune.BREATH_ALPHA);
        // the whole breath thins out together: later motes get what is left of the first one's life
        int life = (int) Math.max(8, Tune.get(Tune.BREATH_LIFE) * (0.8 + 0.3 * l.depth) - l.exhale);
        // the plume opens as it goes: each mote leans off the aim, the later ones more
        double fan = 0.32 * (0.6 + u);
        double fanX = RANDOM.nextGaussian() * fan, fanY = RANDOM.nextGaussian() * fan * 0.6;
        boolean windy = level.getBrightness(LightLayer.SKY, BlockPos.containing(eye)) >= Tune.get(Tune.BREATH_WIND_SKY);
        if (own) {
            Vec3 p = eye.add(look.scale(Tune.get(Tune.BREATH_OWN_AHEAD) + lead)).add(up.scale(-0.17));
            double v = out * (0.25 + 0.55 * strength);
            Vec3 push = look.add(up.scale(-0.28)).scale(v).add(right.scale(fanX * v)).add(up.scale(fanY * v)).add(body);
            stream(level, l, 0, p.add(right.scale(jitter(0.03))), push, rise * 0.7, windy, (float) (0.095 * size),
                alpha * (float) (Tune.get(Tune.BREATH_OWN) * (0.65 + 0.3 * Math.min(1, strength))), life, true);
            return;
        }
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        double[] m = MOUTHS.get(id);
        double scale = e.getScale() * e.getAgeScale();
        double ahead = (m == null ? e.getBbWidth() / e.getAgeScale() / e.getScale() * 0.5 : m[0]) * scale;
        double below = (m == null ? 0.17 : m[1]) * scale;
        // the head tilts about the neck, the muzzle of an animal stays roughly level
        Vec3 p = eye.add(flat.scale(ahead * (1 - 0.4 * Math.abs(look.y)))).add(0, look.y * ahead * 0.8 - below, 0);
        double small = Math.max(0.5, Math.min(1.4, scale * (e.getBbWidth() > 1.2 ? 1.3 : 1)));
        boolean snorts = SNORTERS.contains(id);
        for (int jet = snorts ? -1 : 0; jet <= (snorts ? 1 : 0); jet += 2) {
            double v = out * (0.3 + 0.8 * strength) * small * (snorts ? 0.9 : 1);
            double down = (snorts ? 0.018 + 0.022 * strength : 0.01) * small;
            double apart = jet * 0.11 * small, drift = jet * (0.005 + 0.014 * strength) * small;
            Vec3 push = look.scale(v).add(right.scale(drift + fanX * v)).add(0, fanY * v - down, 0).add(body);
            stream(level, l, Math.max(0, jet), p.add(right.scale(apart)).add(0, jitter(0.012 * small), 0), push, rise * small, windy,
                (float) (0.18 * size * small * (snorts ? 0.84 : 1) * (0.95 + 0.1 * RANDOM.nextDouble())),
                alpha * (float) (0.55 + 0.22 * Math.min(1, strength)), life, false);
        }
    }

    /** Adds a mote, with in-between ones where it would stand apart from the last mote of its jet. */
    private static void stream(ClientLevel level, Lungs l, int jet, Vec3 at, Vec3 push, double rise, boolean windy, float size,
                               float alpha, int life, boolean own) {
        Puff last = l.last[jet];
        if (last != null && last.isAlive()) {
            double gap = at.distanceTo(last.where());
            int fill = Math.min(4, (int) (gap / (size * 0.6)));
            for (int i = 1; i <= fill; i++)
                Puff.add(level, last.where().lerp(at, i / (fill + 1.0)), push, rise, windy, size, alpha, life, own);
        }
        l.last[jet] = Puff.add(level, at, push, rise, windy, size, alpha, life, own);
    }

    private static boolean roofed(ClientLevel level, Vec3 eye, int dx, int dz) {
        int x = (int) Math.floor(eye.x) + dx, z = (int) Math.floor(eye.z) + dz, from = (int) Math.floor(eye.y) + 1;
        int top = Math.min(from + ROOF_HIGH, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z));
        // far under the ground the roof is further up than is walked here
        if (level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) > from + ROOF_HIGH) return true;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = from; y < top; y++) {
            var s = level.getBlockState(p.set(x, y, z));
            if (!(s.getBlock() instanceof LeavesBlock) && !s.getCollisionShape(level, p).isEmpty()) return true;
        }
        return false;
    }
}
