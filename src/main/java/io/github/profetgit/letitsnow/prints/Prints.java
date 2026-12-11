package io.github.profetgit.letitsnow.prints;

import io.github.profetgit.letitsnow.Clock;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.fx.Decals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.pop.ShaderPack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Footprints on snow, sand and soft ground. Client memory only; they wear away and leave with the block. */
public final class Prints {
    /** Rows run from toe to heel; '#' is pressed deep, '+' lightly: the two opacity steps.
     *  Each foot is drawn twice, facing north and facing north-east; the other six headings are quarter turns,
     *  so the pixels never break up when an animal walks at an angle. */
    public enum Shape {
        BOOT(new String[] {"###", "###", "+#+", "...", "###"},
            new String[] {"..##.", "..###", "..##.", "#....", "##..."}),
        HOOF(new String[] {"+.+", "#.#", "#.#"},
            new String[] {".+..", "#...", "...+", "..#."}),
        SHOE(new String[] {"+##+", "#..#", "#..#"},
            new String[] {".+##", "#..#", "#..+", "..#."}),
        PAW(new String[] {".#.#.", "#...#", ".+#+.", "+###+"},
            new String[] {".#.#.", "....#", ".##..", "###.#", ".#..."}),
        CAT_PAW(new String[] {".#.#.", "#...#", ".###."},
            new String[] {".#.#.", "....#", ".##..", "..#.#", "....."}),
        BIG_PAW(new String[] {"..#.#..", ".#...#.", "..+++..", ".#####.", ".+###+."},
            new String[] {"..#.#..", ".......", "...#..#", ".####..", ".###..#", ".###...", "......."}),
        CLAW(new String[] {"#.#.#", ".+#+.", "..#.."},
            new String[] {"..#.#", "..##.", "..###", ".+...", "....."}),
        SMALL_HOOF(new String[] {"#.#", "#.#"},
            new String[] {".#.", "#.#", ".#."}),
        SMALL_SHOE(new String[] {"+#+", "#.#"},
            new String[] {".##", "#.#", ".+."}),
        SMALL_PAW(new String[] {"#.#", "...", "+#+"},
            new String[] {".#.", "+.#", "#+."}),
        SMALL_CLAW(new String[] {"#.#", ".#."},
            new String[] {".#.", ".+#", "..."}),
        DOT(new String[] {"#", "+"},
            new String[] {".#", "+."});

        final String[] straight, diagonal;

        Shape(String[] straight, String[] diagonal) {
            this.straight = straight;
            this.diagonal = diagonal;
        }
    }

    /** Shape, blocks walked per print, sideways distance of a foot from the middle. */
    private record Feet(Shape shape, double stride, double side) {}

    private static final Map<String, Feet> FEET = new HashMap<>();

    private static void feet(Shape shape, double stride, double side, String... ids) {
        for (String id : ids) FEET.put("minecraft:" + id, new Feet(shape, stride, side));
    }

    static {
        feet(Shape.BOOT, 0.6, 0.13, "player", "villager", "wandering_trader", "pillager", "vindicator", "evoker", "illusioner", "witch",
            "zombie", "zombie_villager", "husk", "drowned", "skeleton", "stray", "bogged", "wither_skeleton", "piglin", "piglin_brute",
            "zombified_piglin", "enderman", "iron_golem");
        feet(Shape.HOOF, 0.5, 0.25, "cow", "mooshroom", "pig", "sheep", "goat", "llama", "trader_llama", "hoglin", "zoglin");
        feet(Shape.HOOF, 0.75, 0.4, "camel", "sniffer");
        feet(Shape.SHOE, 0.7, 0.3, "horse", "donkey", "mule", "zombie_horse", "skeleton_horse");
        feet(Shape.PAW, 0.45, 0.16, "wolf", "fox");
        feet(Shape.CAT_PAW, 0.45, 0.14, "cat", "ocelot");
        feet(Shape.BIG_PAW, 0.7, 0.38, "polar_bear", "panda");
        feet(Shape.CLAW, 0.3, 0.1, "chicken");
        feet(Shape.HOOF, 0.75, 0.4, "camel_husk");
        feet(Shape.HOOF, 0.8, 0.5, "ravager");
        feet(Shape.BOOT, 0.6, 0.25, "strider");
        feet(Shape.SMALL_PAW, 0.45, 0.12, "rabbit", "frog");
        feet(Shape.SMALL_PAW, 0.3, 0.16, "armadillo");
        feet(Shape.SMALL_CLAW, 0.3, 0.2, "axolotl");
        feet(Shape.SMALL_CLAW, 0.25, 0.08, "parrot");
        feet(Shape.CLAW, 0.35, 0.4, "turtle");
        feet(Shape.DOT, 0.25, 0.55, "spider");
        feet(Shape.DOT, 0.2, 0.35, "cave_spider");
    }

    /** A young animal's foot: drawn smaller at the same texel size, never shrunk. */
    private static Shape young(Shape shape) {
        return switch (shape) {
            case HOOF -> Shape.SMALL_HOOF;
            case SHOE -> Shape.SMALL_SHOE;
            case PAW, CAT_PAW -> Shape.SMALL_PAW;
            case BIG_PAW -> Shape.PAW;
            case CLAW, SMALL_PAW -> Shape.SMALL_CLAW;
            case BOOT -> Shape.SMALL_SHOE;
            case SMALL_CLAW -> Shape.DOT;
            default -> shape;
        };
    }

    private static final class Part {
        BlockPos pos;
        BlockState state;
        /** On the snow this mod lays on steps, ledges and sheltered tops, which lies over the block only in the picture. */
        boolean cap;
        final List<int[]> cells = new ArrayList<>();
        double y;
    }

    private static final class Print {
        final List<Part> parts = new ArrayList<>();
        double age;
        float strength;
        boolean exposed;
    }

    private static final class Gait {
        double x, z, walked;
        int side = 1, air;
        boolean seen;
    }

    private static final List<Print> PRINTS = new ArrayList<>();
    private static final Map<Integer, Gait> GAITS = new LinkedHashMap<>();
    /** Prints made by entity type id, for the test scenes. */
    public static final Map<String, Integer> COUNTS = new HashMap<>();

    private Prints() {}

    public static void clear() {
        PRINTS.clear();
        GAITS.clear();
    }

    public static int count() {
        return PRINTS.size();
    }

    public static int countAt(BlockPos pos) {
        int n = 0;
        for (Print p : PRINTS) for (Part part : p.parts) if (part.pos.equals(pos)) n++;
        return n;
    }

    private static boolean soft(BlockState s) {
        return s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.SUSPICIOUS_SAND)
            || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.MUD) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL);
    }

    /** How bright the air over a print is, 0.08 to 1, the way the game's light curve gives it (day 1, moonlit snow about a third). */
    private static double lamp(RenderPass pass, BlockPos above) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return 1;
        double sky = Math.max(0, level.getBrightness(LightLayer.SKY, above) - level.getSkyDarken()) / 15.0, block = level.getBrightness(LightLayer.BLOCK, above) / 15.0;
        double v = Math.max(sky, block);
        return 0.08 + 0.92 * v / (4 - 3 * v);
    }

    private static int shade(int rgb, double k) {
        if (ShaderPack.active()) {
            // the print is not lit by the pack, so it dims by the light itself and turns blue with it, like the snow at night
            k = Math.sqrt(k);
            double dark = 1 - k;
            return (int) (0xB4 * k * (1 - 0.35 * dark)) << 16 | (int) (0xBC * k * (1 - 0.2 * dark)) << 8 | Math.min(255, (int) (0xCC * k * (1 + 0.3 * dark)));
        }
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static int colour(BlockState s) {
        if (s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK)) return 0x4A6490;
        if (s.is(Blocks.SAND) || s.is(Blocks.SUSPICIOUS_SAND)) return 0x5A4018;
        if (s.is(Blocks.RED_SAND)) return 0x4A1C04;
        if (s.is(Blocks.GRASS_BLOCK)) return 0x14240A;
        return 0x000000;
    }

    /** How much deeper the tint goes on blocks where it would barely show. */
    private static double depth(BlockState s) {
        if (s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK)) return 1.5;
        if (s.is(Blocks.SAND) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.RED_SAND)) return 1;
        if (s.is(Blocks.GRASS_BLOCK)) return 1.5;
        return 2.4;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || !level.tickRateManager().runsNormally()) return;
        Config c = Config.get();
        ParticleStatus particles = mc.options.particles().get();
        if (!c.enabled || !c.footprints) {
            clear();
            return;
        }
        wear(level);
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        double range = Tune.get(Tune.PRINT_RANGE);
        for (Gait g : GAITS.values()) g.seen = false;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity l) || !l.isAlive() || l.distanceToSqr(cam) > range * range) continue;
            Feet f = FEET.get(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
            if (f == null && e instanceof Player) f = FEET.get("minecraft:player");
            if (f == null) continue;
            if (l.isBaby()) f = new Feet(young(f.shape), f.stride * 0.55, f.side * 0.5);
            Gait g = GAITS.get(e.getId());
            if (g == null) {
                g = new Gait();
                g.x = e.getX();
                g.z = e.getZ();
                GAITS.put(e.getId(), g);
            }
            g.seen = true;
            walk(level, l, f, g);
        }
        GAITS.values().removeIf(g -> !g.seen);
        int cap = (int) Tune.get(Tune.PRINT_CAP) / (particles == ParticleStatus.ALL ? 1 : 2);
        while (PRINTS.size() > cap) PRINTS.remove(0);
    }

    private static void walk(ClientLevel level, LivingEntity e, Feet f, Gait g) {
        double step = Math.hypot(e.getX() - g.x, e.getZ() - g.z);
        g.x = e.getX();
        g.z = e.getZ();
        if (step > 2 || e.isInvisible() || e.isSpectator() || e.isPassenger() || e.isInWater()) {
            g.walked = 0;
            g.air = 0;
            return;
        }
        if (!e.onGround()) {
            g.air++;
            return;
        }
        float yaw = e.yBodyRot;
        double scale = e.getScale();
        if (g.air > 4) {
            // a landing leaves both feet side by side
            press(level, e, f, yaw, f.side * scale, 1);
            press(level, e, f, yaw, -f.side * scale, 1);
            g.walked = 0;
        }
        g.air = 0;
        g.walked += step;
        double stride = f.stride * scale * Tune.get(Tune.PRINT_STRIDE);
        if (g.walked < stride) return;
        g.walked = Math.min(g.walked - stride, stride);
        g.side = -g.side;
        press(level, e, f, yaw, g.side * f.side * scale, e.isCrouching() ? 0.55f : 1);
    }

    private static void press(ClientLevel level, LivingEntity e, Feet f, float yaw, double side, float strength) {
        Vec3 fwd = Vec3.directionFromRotation(0, yaw);
        double x = e.getX() - fwd.z * side, z = e.getZ() + fwd.x * side;
        if (add(level, x, e.getY(), z, fwd.x, fwd.z, f.shape, strength))
            COUNTS.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
    }

    /** The soft surface a foot at this height rests on, or null. */
    private static BlockPos ground(ClientLevel level, double x, double y, double z) {
        BlockPos under = BlockPos.containing(x, y - 0.05, z);
        // the mod's own snow on a step, slab or sheltered top: the foot stands on the block, the print lies on the snow
        double capped = SnowCaps.ground(level, under, x, z);
        if (!Double.isNaN(capped) && Math.abs(y - capped) < 0.06) return under;
        BlockPos p = BlockPos.containing(x, y + 0.01, z);
        if (!soft(level.getBlockState(p))) p = BlockPos.containing(x, y - 0.05, z);
        BlockState s = level.getBlockState(p);
        if (!soft(s)) return null;
        VoxelShape shape = s.getShape(level, p);
        if (shape.isEmpty()) return null;
        double top = p.getY() + shape.max(Direction.Axis.Y);
        if (y > top + 0.06 || y < top - 0.2) return null;
        BlockPos above = p.above();
        return level.getBlockState(above).getShape(level, above).isEmpty() ? p : null;
    }

    /** A print with its middle at x/z, toe towards fx/fz. Rasterised on the world's texel grid, split per block. */
    public static boolean add(ClientLevel level, double x, double y, double z, double fx, double fz, Shape shape, float strength) {
        int octant = Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(fx, -fz))) / 45), 8);
        String[] rows = (octant & 1) == 0 ? shape.straight : shape.diagonal;
        int w = rows[0].length(), h = rows.length;
        double cx = Math.round(x * 16), cz = Math.round(z * 16);
        Print print = new Print();
        Map<BlockPos, Part> parts = new HashMap<>();
        for (int row = 0; row < h; row++)
            for (int col = 0; col < w; col++) {
                char mark = rows[row].charAt(col);
                if (mark == '.') continue;
                double dx = col + 0.5 - w / 2.0, dz = row + 0.5 - h / 2.0;
                for (int turn = octant / 2; turn > 0; turn--) {
                    double old = dx;
                    dx = -dz;
                    dz = old;
                }
                int ix = (int) Math.floor(cx + dx), iz = (int) Math.floor(cz + dz);
                BlockPos p = ground(level, (ix + 0.5) / 16, y, (iz + 0.5) / 16);
                if (p == null) continue;
                Part part = parts.get(p);
                if (part == null) {
                    part = new Part();
                    part.pos = p;
                    part.state = level.getBlockState(p);
                    double capped = SnowCaps.ground(level, p, (ix + 0.5) / 16, (iz + 0.5) / 16);
                    part.cap = !Double.isNaN(capped) && !soft(part.state);
                    part.y = (part.cap ? capped + SnowCaps.depth(level, p) : p.getY() + part.state.getShape(level, p).max(Direction.Axis.Y)) + 0.002;
                    parts.put(p, part);
                    print.parts.add(part);
                }
                part.cells.add(new int[] {ix, iz, mark == '#' ? 1 : 0});
            }
        if (print.parts.isEmpty()) return false;
        print.strength = strength;
        PRINTS.add(print);
        return true;
    }

    private static void wear(ClientLevel level) {
        double life = Tune.get(Tune.PRINT_LIFE);
        double snowing = life / Math.max(1, Tune.get(Tune.PRINT_SNOWING));
        boolean weather = level.getRainLevel(1) > 0.2f;
        for (Iterator<Print> it = PRINTS.iterator(); it.hasNext(); ) {
            Print p = it.next();
            p.parts.removeIf(part -> level.getBlockState(part.pos) != part.state
                || (part.cap ? SnowCaps.depth(level, part.pos) == 0 : !level.getBlockState(part.pos.above()).getShape(level, part.pos.above()).isEmpty()));
            if (p.parts.isEmpty()) {
                it.remove();
                continue;
            }
            if (weather && ((Clock.ticks() & 15) == 0 || p.age == 0)) {
                BlockPos up = p.parts.get(0).pos.above();
                p.exposed = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, up).getY() <= up.getY()
                    && level.getPrecipitationAt(up) != Biome.Precipitation.NONE;
            }
            p.age += weather && p.exposed ? snowing : 1;
            if (p.age >= life) it.remove();
        }
    }

    public static void submit(RenderPass pass) {
        if (pass.camera == null || PRINTS.isEmpty()) return;
        double life = Tune.get(Tune.PRINT_LIFE), alpha = Tune.get(Tune.PRINT_ALPHA);
        double range = Tune.get(Tune.PRINT_RANGE);
        List<Decals.Texel> out = new ArrayList<>();
        for (Print p : PRINTS) {
            // the last third of a print's life: its texels go one by one
            double gone = Math.max(0, (p.age / life - 0.65) / 0.35);
            for (Part part : p.parts) {
                if (part.pos.distToCenterSqr(pass.cam) > range * range) continue;
                BlockState surface = part.cap ? Blocks.SNOW.defaultBlockState() : part.state;
                // the tint is lit like the ground it lies on: a fixed colour would shine pale on snow at night
                int rgb = shade(colour(surface), lamp(pass, part.cap ? SnowCaps.light(Minecraft.getInstance().level, part.pos) : part.pos.above()));
                double deep = depth(surface);
                if ((surface.is(Blocks.SNOW) || surface.is(Blocks.SNOW_BLOCK)) && ShaderPack.active()) deep *= Tune.get(Tune.PRINT_SHADER_SNOW);
                for (int[] c : part.cells) {
                    if (gone > 0 && ((c[0] * 73856093 ^ c[1] * 19349663) >>> 3 & 255) / 256.0 < gone) continue;
                    int a = (int) Math.min(255, 255 * alpha * deep * p.strength * (c[2] == 1 ? 0.26 : 0.14));
                    out.add(new Decals.Texel(c[0] / 16.0, part.y, c[1] / 16.0, a << 24 | rgb));
                }
            }
        }
        Decals.submit(pass, out);
    }
}
