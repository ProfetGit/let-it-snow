package io.github.profetgit.letitsnow.ui;

//? if >=26.3 {
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

// The small winter scenes, one per setting: a subject built of boxes in the game's own textures. Switched off, each
// plays on and shows what the game does without it.
final class WinterPreview extends Stage {
    private static final float PERIOD = 4000;
    // the ground's centre, from the box's top
    private static final int FLOOR = 100;
    private static final Identifier FLAKES = own("textures/particle/flakes.png"), SPLAT = own("textures/entity/splat.png"),
        SILL = own("textures/block/snow_sill_1.png"), FRAME = own("textures/particle/window_snow.png"),
        VANILLA_SNOW = Identifier.withDefaultNamespace("textures/environment/snow.png"),
        SHEEP = Identifier.withDefaultNamespace("textures/entity/sheep/sheep.png"),
        WOOL = Identifier.withDefaultNamespace("textures/entity/sheep/sheep_wool.png"),
        NOTE = Identifier.withDefaultNamespace("textures/particle/note.png"),
        CROSSHAIR = Identifier.withDefaultNamespace("textures/gui/sprites/hud/crosshair.png"),
        HOTBAR = Identifier.withDefaultNamespace("textures/gui/sprites/hud/hotbar.png"),
        SELECT = Identifier.withDefaultNamespace("textures/gui/sprites/hud/hotbar_selection.png"),
        CLOUD = Identifier.withDefaultNamespace("textures/particle/generic_7.png");
    private final String kind;

    WinterPreview(String kind) {
        this.kind = kind;
    }

    private static Identifier own(String path) {
        return Identifier.fromNamespaceAndPath("let_it_snow", path);
    }

    private boolean setting(Config c) {
        return switch (kind) {
            case "snowFill" -> c.snowFill;
            case "snowBacks" -> c.snowBacks;
            case "snowballSplats" -> c.snowballSplats;
            case "glassFrost" -> c.glassFrost;
            case "snowfall" -> c.snowfall;
            case "hush" -> c.hush;
            case "footprints" -> c.footprints;
            case "breath" -> c.breath;
            case "ownBreath" -> c.breath && c.ownBreath;
            default -> true;
        };
    }

    @Override
    public void render(Gfx g, Ctx c, int x, int y, int w, int h) {
        Config config = Config.get();
        boolean on = config.enabled && setting(config);
        float time = time(c, PERIOD, config.enabled, setting(config));
        int ox = x + (w - Diorama.W) / 2;
        float cx = ox + Diorama.AX, floor = y + FLOOR;
        Diorama.backdrop(g, ox, y);
        switch (kind) {
            case "enabled" -> {
                ground(g, cx, floor + 4, 2.3);
                house(g, cx, floor + 4, time, on);
                if (on) flakes(g, cx, floor, time, 55);
                else curtain(g, cx, floor, time);
            }
            case "snowFill" -> {
                garden(g, cx, floor - 2, time, on);
                flakes(g, cx, floor, time, 40);
            }
            case "snowBacks" -> {
                ground(g, cx, floor, 2.4);
                boolean shaking = time > 2900 && time < 3400;
                float shake = shaking ? (float) Math.sin(time / 28.0) * 2 : 0;
                float fill = on && time < 2900 ? Math.min(1, time / 2400f) : 0;
                // the sheep to the left, the player to the right
                float sheepX = Diorama.sx(cx, -0.5, 0.25) + shake, sheepY = Diorama.sy(floor, -0.5, 0, 0.25);
                sheep(g, sheepX, sheepY, fill);
                double px = 0.55, pz = -0.35;
                player(g, cx - shake, floor, px, pz, 0, 0.11 * fill);
                if (on && time >= 2900) {
                    Random r = new Random(3);
                    for (int i = 0; i < 44; i++) {
                        double[] v = {(r.nextDouble() - 0.5) * 0.2, 0.05 + r.nextDouble() * 0.1, (r.nextDouble() - 0.5) * 0.2};
                        boolean mine = i % 2 == 0;
                        Diorama.chip(g, r, mine ? cx : sheepX, mine ? floor : sheepY, tex("snow"), (time - 2900) / MS,
                            (mine ? px : 0) + r.nextDouble() * 0.5 - 0.25, mine ? 1.7 : 1.2, (mine ? pz : 0) + r.nextDouble() * 0.5 - 0.25, v, 1, 0.98f, 1, 4, 20, true);
                    }
                }
                flakes(g, cx, floor, time, 40);
            }
            case "snowballSplats" -> {
                ground(g, cx, floor, 2.4);
                U = 0.62;
                // a real wall of blocks, three wide and two high, facing the thrower
                tiled(g, cx, floor, -1.4, 0, -1.2, 1.6, 2, -0.2, tex("stone_bricks"));
                // two throws; where each lands on the wall, in blocks
                double[][] spots = {{-0.85, 0.4}, {0.35, 1.0}};
                float[] throwAt = {400, 1700};
                int arm = time < throwAt[1] - 250 ? frame(time - (throwAt[0] - 250), Diorama.THROW_FRAMES) : frame(time - (throwAt[1] - 250), Diorama.THROW_FRAMES);
                for (int n = 0; n < 2; n++) {
                    float hit = throwAt[n] + 450;
                    double wx = spots[n][0] + 0.375, wy = spots[n][1] + 0.375;
                    float hx = Diorama.sx(cx, wx * U, -0.2 * U), hy = Diorama.sy(floor, wx * U, wy * U, -0.2 * U);
                    if (time >= hit && on) {
                        float slide = Math.max(0, (time - hit - 1200) / 1100f);
                        double down = Math.min(spots[n][1], slide * 0.6);
                        float a = g.alpha;
                        g.alpha *= Math.max(0, Math.min(1, 2 - 2 * slide)) * Math.min(1, (PERIOD - time) / 400f);
                        splat(g, cx, floor, spots[n][0], spots[n][1] - down, -0.19, n);
                        g.alpha = a;
                    }
                    if (time >= throwAt[n] && time < hit) {
                        float k = (time - throwAt[n]) / (hit - throwAt[n]);
                        float bx = ox + 34 + (hx - ox - 34) * k, by = y + 62 + (hy - y - 62) * k - 40 * k * (1 - k);
                        Diorama.item(g, itemTex("snowball"), bx, by + 7, 0.6, 0.6, 1);
                    } else if (time >= hit) {
                        Random r = new Random(9 + n);
                        for (int i = 0; i < 16; i++) {
                            double[] v = {(r.nextDouble() - 0.5) * 0.18, r.nextDouble() * 0.14, r.nextDouble() * 0.1};
                            Diorama.chip(g, r, cx, floor, tex("snow"), (time - hit) / MS, wx * U, wy * U, -0.15 * U, v, 1, 0.98f, 1, 4, 20, true);
                        }
                    }
                }
                Diorama.ARM.draw(g, ox - 12, y + 12, time < throwAt[0] - 250 ? 0 : arm);
                flakes(g, cx, floor, time, 25);
            }
            case "glassFrost" -> {
                ground(g, cx, floor, 2.5);
                U = 0.44;
                window(g, cx, floor, time, on);
                flakes(g, cx, floor, time, 30);
            }
            case "snowfall" -> {
                ground(g, cx, floor + 8, 2.5);
                // far flakes behind everything, near ones in front: the depth is what the mod adds
                if (on) snow(g, ox, y, time, 70, new int[] {0, 0, 1}, 0.55f, 1, 31);
                // one block for both: a player is under two blocks, a spruce six
                U = 0.37;
                spruce(g, cx, floor + 8, -0.45, 0.05);
                P = U / 16;
                player(g, cx, floor + 8, 0.8, -0.15, 0);
                P = 0.0575;
                if (on) snow(g, ox, y, time, 34, new int[] {1, 2, 2, 3}, 1, 2, 77);
                else curtain(g, cx, floor, time);
            }
            case "hush" -> {
                // a jukebox a way off: with the mod its sound dies in the snow before it gets to you
                ground(g, cx, floor, 2.6);
                snow(g, ox, y, time, 40, new int[] {0, 0, 1}, 0.55f, 1, 41);
                U = 0.55;
                P = U / 16;
                tiled(g, cx, floor, -2.1, 0, 0, -1.1, 1, 1, tex("jukebox_side"));
                flat(g, tex("jukebox_top"), Diorama.sx(cx, -2.1 * U, 0), Diorama.sy(floor, -2.1 * U, U, 0),
                    (float) U * Diorama.HX, (float) U * Diorama.HZ, (float) -U * Diorama.HX, (float) U * Diorama.HZ, 1, 1, 0xFFFFF5E3);
                float jx = Diorama.sx(cx, -1.6 * U, 0.5 * U), jy = Diorama.sy(floor, -1.6 * U, 1.1 * U, 0.5 * U);
                float ex = Diorama.sx(cx, 0.75, -0.4), ey = Diorama.sy(floor, 0.75, 1.55 * U, -0.4);
                double toward = Math.atan2(ey - jy, ex - jx);
                float far = (float) Math.hypot(ex - jx, ey - jy);
                for (int i = 0; i < 4; i++) {
                    float k = (time / 2000f + i / 4f) % 1;
                    float r = 14 + k * (far - 14);
                    float strength = on ? Math.max(0, 1 - k / 0.55f) : Math.min(1, (1 - k) * 4);
                    if (strength <= 0) continue;
                    for (int j = -14; j <= 14; j++) {
                        double angle = toward + j * 0.045;
                        g.rectF(Math.round(jx + r * (float) Math.cos(angle)) - 1, Math.round(jy + r * (float) Math.sin(angle)) - 1, 3, 3,
                            g.a((int) (230 * strength) << 24 | 0x9FE0FF));
                    }
                }
                int[] colours = {0xFF6FD66F, 0xFF6FB8F0, 0xFFE8C860};
                for (int i = 0; i < 3; i++) {
                    float k = (time / 2000f + i / 3f) % 1;
                    float a = g.alpha;
                    g.alpha *= Math.min(1, (1 - k) * 2) * Math.min(1, k * 6);
                    g.pushTranslate(jx - 10 + i * 9 + (float) Math.sin(k * 7 + i) * 3, jy - 6 - k * 26);
                    g.g.blit(GuiPipeline.TEXTURED, NOTE, -4, -4, 0, 0, 8, 8, 8, 8, g.a(colours[i]));
                    g.pop();
                    g.alpha = a;
                }
                player(g, cx, floor, 0.75, -0.4, 0);
                P = 0.0575;
                snow(g, ox, y, time, 24, new int[] {1, 2, 2, 3}, 1, 2, 53);
            }
            case "footprints" -> {
                // a long strip of snow; you walk down it toward the eye and the mod's boot prints stay behind
                float gy = floor - 4;
                Diorama.shadow(g, cx, gy, 3f);
                box(g, cx, gy, -0.55, -0.14, -1.7, 0.55, 0, 1.5, tex("snow"));
                float walk = Math.min(1, time / 3200f);
                double z = -1.45 + 2.5 * walk, p = P;
                String[] boot = {"###", "###", "+#+", "...", "###"};
                if (on) for (int i = 0; i < 9; i++) {
                    double at = -1.45 + i * 0.3;
                    if (at > z - 0.1) break;
                    float a = g.alpha;
                    g.alpha *= Math.min(1, (PERIOD - time) / 600f);
                    double left = (i % 2 == 0 ? -2.2 : 2.2) * p - 1.5 * p;
                    // rows run from toe to heel, and the toe points the way you walk
                    for (int row = 0; row < boot.length; row++)
                        for (int col = 0; col < 3; col++) {
                            char mark = boot[row].charAt(col);
                            if (mark == '.') continue;
                            double px = left + col * p, pz = at - row * p;
                            top(g, cx, gy, px, 0.001, pz, px + p, pz + p, mark == '#' ? 0xD0607498 : 0x808090B0);
                        }
                    g.alpha = a;
                }
                float a = g.alpha;
                g.alpha *= Math.min(1, Math.min(time / 250f, (PERIOD - time) / 400f));
                // vanilla's walk: legs and arms swing from hip and shoulder, one swing to a step
                double stride = Math.sin((z + 1.45) / 0.3 * Math.PI), ease = Math.min(1, (1 - walk) * 8);
                walker(g, cx, gy, 0, z, 0.75 * stride * ease);
                g.alpha = a;
                flakes(g, cx, floor, time, 24);
            }
            case "breath" -> {
                // you, standing close: a cloud from the mouth every couple of seconds
                ground(g, cx, floor + 6, 2);
                P = 0.07;
                double p = P;
                player(g, cx, floor + 6, 0.2, -0.2, 0);
                float mx = Diorama.sx(cx, 0.2, -0.2 + 4 * p), my = Diorama.sy(floor + 6, 0.2, 26 * p, -0.2 + 4 * p);
                P = 0.0575;
                if (on) for (int i = 0; i < 2; i++) {
                    // two puffs a breath, the second a moment behind
                    float k = (time - 300 - i * 2000) / 1500f;
                    puff(g, mx - 3, my + 1, k, -40, -6, 1.5f);
                    puff(g, mx - 3, my + 1, k - 0.12f, -28, -2, 1.1f);
                }
                flakes(g, cx, floor, time, 24);
            }
            case "ownBreath" -> {
                // through your own eyes: a spruce ahead, the crosshair, your hand and hotbar; your breath rises into view
                // the view sits high, so the breath has the dark under it to show against
                U = 0.24;
                ground(g, cx, floor - 30, 1.6);
                spruce(g, cx, floor - 30, -0.2, -0.2);
                flakes(g, cx, floor, time, 40);
                if (on) for (int i = 0; i < 2; i++) {
                    float k = (time - 300 - i * 2000) / 1600f;
                    puff(g, cx - 6, y + 118, k, -10, -40, 3);
                    puff(g, cx + 10, y + 120, k - 0.1f, 16, -32, 2.3f);
                }
                g.g.blit(GuiPipeline.TEXTURED, CROSSHAIR, (int) cx - 7, y + 62, 0, 0, 15, 15, 15, 15, g.a(0xFFFFFFFF));
                // the hand, up from the lower right
                Identifier skin = skin();
                float hx = ox + 138, hy = y + 82;
                // turned half round, so the hand is the end that reaches into the view
                region(g, skin, hx + 47, hy + 31, -17, 7, -30, -38, 44, 20, 4, 12, 64, 0xFFE4DAD6);
                region(g, skin, hx + 58, hy + 36, -11, -5, -30, -38, 48, 20, 4, 12, 64, 0xFFA8A2B8);
                region(g, skin, hx, hy, 17, -7, 11, 5, 44, 16, 4, 4, 64, 0xFFFFF5E3);
                g.g.blit(GuiPipeline.TEXTURED, HOTBAR, (int) cx - 91, y + 113, 0, 0, 182, 22, 182, 22, g.a(0xFFFFFFFF));
                g.g.blit(GuiPipeline.TEXTURED, SELECT, (int) cx - 92, y + 112, 0, 0, 24, 23, 24, 23, g.a(0xFFFFFFFF));
            }
            default -> {
            }
        }
        if (!on) Diorama.note(g, x, y, w, h, t("off." + kind));
    }

    // one block of the little house, in the stage's blocks
    private static double U = 0.36;
    // one pixel of the player, in the stage's blocks
    private static double P = 0.0575;
    // colours what flat() draws: the game's leaf textures are grey
    private static int TINT = 0xFFFFFF;

    // a cottage: plank walls, a door and a lit window, a roof of stairs and a chimney. With the mod: snow on every
    // step, icicles under the eave, snow on the window
    private static void house(Gfx g, float cx, float floor, float time, boolean on) {
        U = 0.36;
        Identifier wall = tex("spruce_planks"), roof = tex("dark_oak_planks"), log = tex("spruce_log"), snow = tex("snow");
        tiled(g, cx, floor, -2, 0, -1.5, 2, 2, 1.5, wall);
        for (double x : new double[] {-2.1, 1.7}) tiled(g, cx, floor, x, 0, 1.2, x + 0.4, 2, 1.6, log);
        panel(g, cx, floor, -1.4, 0, 1.5, 0.9, 1, tex("spruce_door_bottom"), 0xFFD2C2BC);
        panel(g, cx, floor, -1.4, 1, 1.5, 0.9, 0.8, tex("spruce_door_top"), 0xFFD2C2BC);
        // a lamp-lit window: warm light, brighter low down, behind a wooden frame and cross
        Identifier plain = tex("white_concrete");
        panel(g, cx, floor, 0.2, 0.55, 1.5, 1.1, 1.05, log, 0xFFB09078);
        panel(g, cx, floor, 0.3, 0.65, 1.505, 0.9, 0.85, plain, 0xFFE89A40);
        panel(g, cx, floor, 0.3, 0.65, 1.506, 0.9, 0.5, plain, 0xFFFFC465);
        panel(g, cx, floor, 0.3, 0.65, 1.507, 0.9, 0.22, plain, 0xFFFFDC8C);
        panel(g, cx, floor, 0.71, 0.65, 1.508, 0.08, 0.85, log, 0xFFB09078);
        panel(g, cx, floor, 0.3, 1.05, 1.509, 0.9, 0.08, log, 0xFFB09078);
        if (on) {
            panel(g, cx, floor, 0.2, 0.55, 1.51, 1.1, 0.2, snow, 0xE8E8F0FF);
            for (int i = 0; i < 3; i++) {
                panel(g, cx, floor, 0.2, 0.75 + i * 0.11, 1.51, 0.33 - i * 0.11, 0.11, snow, 0xC8E8F0FF);
                panel(g, cx, floor, 0.97 + i * 0.11, 0.75 + i * 0.11, 1.51, 0.33 - i * 0.11, 0.11, snow, 0xC8E8F0FF);
            }
            icicles(g, cx, floor, time);
        }
        // the stairs: four half steps up to the ridge
        for (int k = 0; k < 4; k++) {
            double y = 2 + k * 0.5, deep = 2 - k * 0.5;
            tiled(g, cx, floor, -2.4, y, -deep, 2.4, y + 0.5, deep, roof);
            if (on) {
                // snow spilling over the front of the step, the mod's own side art; the gable end stays bare
                skirt(g, cx, floor, -2.4, 2.4, y + 0.5, -deep, deep, false);
                tiled(g, cx, floor, -2.4, y + 0.5, k < 3 ? deep - 0.5 : -deep, 2.32, y + 0.62, deep + 0.04, snow);
            }
        }
        tiled(g, cx, floor, 0.9, 3, -1.1, 1.6, 4.7, -0.4, tex("bricks"));
        if (on) {
            skirt(g, cx, floor, 0.9, 1.6, 4.7, -1.1, -0.4, true);
            tiled(g, cx, floor, 0.85, 4.7, -1.15, 1.65, 4.86, -0.35, snow);
        }
        for (int i = 0; i < 3; i++) {
            float k = (time / 2000f + i / 3f) % 1;
            puff(g, Diorama.sx(cx, 1.25 * U, -0.75 * U), Diorama.sy(floor, 1.25 * U, 4.9 * U, -0.75 * U), k, 14, -22, 0.8f);
        }
    }

    // snow hanging down from the top edge of the two faces toward the eye, up to half a block
    private static void skirt(Gfx g, float cx, float floor, double x0, double x1, double top, double z0, double z1, boolean end) {
        for (int i = 0; x0 + i < x1 - 1e-6; i++) {
            double x = x0 + i, w = Math.min(1, x1 - x);
            flat(g, side(i), Diorama.sx(cx, x * U, z1 * U), Diorama.sy(floor, x * U, top * U, z1 * U),
                (float) (w * U) * Diorama.HX, (float) (w * U) * Diorama.HZ, 0, (float) (0.5 * U) * Diorama.TALL, w, 0.5, 0xFFE4E4F0);
        }
        for (int i = 0; end && z0 + i < z1 - 1e-6; i++) {
            double z = z0 + i, d = Math.min(1, z1 - z);
            flat(g, side(i + 1), Diorama.sx(cx, x1 * U, (z + d) * U), Diorama.sy(floor, x1 * U, top * U, (z + d) * U),
                (float) (d * U) * Diorama.HX, (float) (-d * U) * Diorama.HZ, 0, (float) (0.5 * U) * Diorama.TALL, d, 0.5, 0xFFB0B4D0);
        }
    }

    private static Identifier side(int i) {
        return own("textures/block/snow_cap_side_" + i % 3 + ".png");
    }

    // the mod's own icicle art under the front eave and the gable edge, growing through its three phases
    private static void icicles(Gfx g, float cx, float floor, float time) {
        int phase = time > 1500 ? 3 : time > 700 ? 2 : 1;
        int[] mix = {0, -1, 0, 0, -1};
        for (int i = 0; i * 1.0 < 4.8 - 1e-6; i++) {
            double x = -2.4 + i, w = Math.min(1, 2.4 - x);
            flat(g, ice(Math.max(1, phase + mix[i])), Diorama.sx(cx, x * U, 2 * U), Diorama.sy(floor, x * U, 2 * U, 2 * U),
                (float) (w * U) * Diorama.HX, (float) (w * U) * Diorama.HZ, 0, (float) U * Diorama.TALL, w, 1, 0xFFFFFFFF);
        }
        for (int i = 0; i < 4; i++) {
            double z = 2 - i;
            flat(g, ice(Math.max(1, phase + mix[4 - i])), Diorama.sx(cx, 2.4 * U, z * U), Diorama.sy(floor, 2.4 * U, 2 * U, z * U),
                (float) U * Diorama.HX, (float) -U * Diorama.HZ, 0, (float) U * Diorama.TALL, 1, 1, 0xFFB8C0E0);
        }
    }

    private static Identifier ice(int phase) {
        return own("textures/block/icicle_" + phase + ".png");
    }

    // a strip of garden under snow: a fence, flowers and grass. The game leaves the ground bare where they stand; the
    // mod lays the snow around them
    private static void garden(Gfx g, float cx, float floor, float time, boolean on) {
        U = 0.55;
        Identifier snow = tex("snow"), wood = tex("oak_planks"), grassTop = tex("grass_block_top");
        Diorama.shadow(g, cx, floor + 6, 2.6f);
        tiled(g, cx, floor, -2.5, -0.5, -1.5, 2.5, 0, 1.5, tex("grass_block_snow"));
        float rise = Math.min(1, time / 1400f);
        // back to front, so what stands nearer covers what is behind
        for (int d = 0; d <= 6; d++)
            for (int ix = 0; ix < 5; ix++) {
                int iz = d - ix;
                if (iz < 0 || iz > 2) continue;
                double x = -2.5 + ix, z = -1.5 + iz;
                boolean fence = iz == 1 && ix >= 1 && ix <= 3;
                String plant = ix == 0 && iz == 2 || ix == 3 && iz == 0 ? "poppy" : ix == 4 && iz == 2 || ix == 0 && iz == 0 ? "short_grass"
                    : ix == 2 && iz == 2 ? "dandelion" : null;
                boolean taken = fence || plant != null;
                flat(g, grassTop, Diorama.sx(cx, x * U, z * U), Diorama.sy(floor, x * U, 0, z * U),
                    (float) U * Diorama.HX, (float) U * Diorama.HZ, (float) -U * Diorama.HX, (float) U * Diorama.HZ, 1, 1, 0xFF6FA85C);
                if (!taken) tiled(g, cx, floor, x, 0, z, x + 1, 0.125, z + 1, snow);
                else if (on) tiled(g, cx, floor, x, 0, z, x + 1, 0.125 * rise, z + 1, snow);
                if (fence) {
                    if (ix > 1) for (double y : new double[] {0.375, 0.75})
                        tiled(g, cx, floor, x - 0.375, y, z + 0.44, x + 0.375, y + 0.19, z + 0.56, wood);
                    tiled(g, cx, floor, x + 0.375, 0, z + 0.375, x + 0.625, 1, z + 0.625, wood);
                    if (on) tiled(g, cx, floor, x + 0.36, 1, z + 0.36, x + 0.64, 1 + 0.12 * rise, z + 0.64, snow);
                } else if (plant != null) {
                    float size = (float) (U * Diorama.UNIT);
                    g.pushTranslate(Diorama.sx(cx, (x + 0.5) * U, (z + 0.5) * U) - size / 2, Diorama.sy(floor, (x + 0.5) * U, 0, (z + 0.5) * U) - size);
                    g.g.pose().scale(size / 16, size / 16);
                    // lifted onto the snow when the snow is there to stand in
                    g.g.blit(GuiPipeline.TEXTURED, tex(plant), 0, on ? Math.round(-1.5f * rise) : 0, 0, 0, 16, 16, 16, 16,
                        g.a(plant.equals("short_grass") ? 0xFF7FB568 : 0xFFFFFFFF));
                    g.pop();
                }
            }
    }

    private static void sheep(Gfx g, float cx, float floor, float fill) {
        for (double[] leg : new double[][] {{-0.3, -0.45}, {0.06, -0.45}, {-0.3, 0.12}, {0.06, 0.12}})
            part(g, cx, floor, leg[0], 0, leg[1], leg[0] + 0.24, 0.55, leg[1] + 0.24, SHEEP, 32, 0, 16, 4, 12, 4);
        wool(g, cx, floor, -0.36, 0.5, -0.55, 0.36, 1.15, 0.38);
        if (fill > 0) box(g, cx, floor, -0.32, 1.15, -0.5, 0.32, 1.15 + 0.11 * fill, 0.34, tex("snow"));
        part(g, cx, floor, -0.22, 0.85, 0.34, 0.22, 1.29, 0.8, SHEEP, 32, 0, 0, 6, 6, 8);
    }

    // one of the mod's own splats on the wall, a texel to a texel; x/y its lower left corner in house blocks
    private static void splat(Gfx g, float cx, float floor, double x, double y, double z, int which) {
        double side = 0.75;
        g.g.pose().pushMatrix();
        g.g.pose().mul(new Matrix3x2f((float) (side * U) * Diorama.HX / 12, (float) (side * U) * Diorama.HZ / 12, 0,
            (float) (side * U) * Diorama.TALL / 12, Diorama.sx(cx, x * U, z * U), Diorama.sy(floor, x * U, (y + side) * U, z * U)));
        g.g.blit(GuiPipeline.TEXTURED, SPLAT, 0, 0, which * 12, 0, 12, 12, 36, 20, g.a(0xFFFFFFFF));
        g.g.pose().popMatrix();
    }

    // a wall of blocks four wide and four high with a two by two window set half a block back
    private static void window(Gfx g, float cx, float floor, float time, boolean on) {
        Identifier wall = tex("spruce_planks"), glass = tex("glass"), plain = tex("white_concrete"), snow = tex("snow");
        tiled(g, cx, floor, -2, 0, -1, -1, 4, 0, wall);
        tiled(g, cx, floor, -1, 0, -1, 1, 1, 0, wall);
        // the lamp-lit room behind
        panel(g, cx, floor, -1, 1, -0.14, 2, 2, plain, 0xFFE0903C);
        panel(g, cx, floor, -1, 1, -0.135, 2, 1.2, plain, 0xFFFFB858);
        panel(g, cx, floor, -1, 1, -0.13, 2, 0.5, plain, 0xFFFFD47C);
        for (int ix = 0; ix < 2; ix++)
            for (int iy = 0; iy < 2; iy++) panel(g, cx, floor, ix - 1, iy + 1, -0.12, 1, 1, glass, 0xFFFFFFFF);
        if (on) {
            // snow banked into the corners of the whole window, a pixel at a time
            float grow = Math.min(1, time / 1500f);
            int[] low = {13, 11, 9, 7, 6, 5, 4, 3, 3, 2, 2, 2, 1, 1, 1, 1}, high = {7, 5, 3, 2, 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0};
            g.g.pose().pushMatrix();
            g.g.pose().mul(new Matrix3x2f((float) (2 * U) * Diorama.HX / 32, (float) (2 * U) * Diorama.HZ / 32, 0, (float) (2 * U) * Diorama.TALL / 32,
                Diorama.sx(cx, -U, -0.11 * U), Diorama.sy(floor, -U, 3 * U, -0.11 * U)));
            for (int i = 0; i < 16; i++) for (int column : new int[] {i, 31 - i}) {
                int deep = Math.round(low[i] * grow), hang = Math.round(high[i] * grow);
                g.rect(column, 32 - deep, 1, deep, g.a(0xFFF4FAFF));
                g.rect(column, 31 - deep, 1, 1, g.a(0x90F4FAFF));
                if (hang > 0) g.rect(column, 0, 1, hang, g.a(0xFFF4FAFF));
            }
            g.g.pose().popMatrix();
            tiled(g, cx, floor, -1, 1, -0.12, 1, 1 + 0.16 * grow, 0.2, snow);
        }
        tiled(g, cx, floor, -1, 3, -1, 1, 4, 0, wall);
        tiled(g, cx, floor, 1, 0, -1, 2, 4, 0, wall);
        // the mod's snow dripping over the top edge of the wall, and off the sill
        if (on) skirt(g, cx, floor, -2, 2, 4, -1, 0, false);
        tiled(g, cx, floor, -2, 4, -1, 2, 4.14, 0, snow);
        if (on) skirt(g, cx, floor, -1, 1, 1, -0.12, 0.2, false);
    }

    // a small spruce with snow on every step of it, standing at x/z in the stage's blocks
    private static void spruce(Gfx g, float cx, float floor, double x, double z) {
        float sx = Diorama.sx(cx, x, z), sy = Diorama.sy(floor, x, 0, z);
        tiled(g, sx, sy, -0.5, 0, -0.5, 0.5, 1.5, 0.5, tex("spruce_log"));
        // half width, bottom, top: skirts of leaves three wide, a thin crown
        double[][] tiers = {{1.5, 1.5, 2.5}, {1.5, 2.5, 3.5}, {0.5, 3.5, 4.5}, {0.5, 4.5, 5.4}};
        for (double[] t : tiers) {
            TINT = 0x5C8A5C;
            tiled(g, sx, sy, -t[0], t[1], -t[0], t[0], t[2], t[0], tex("spruce_leaves"));
            tiled(g, sx, sy, -t[0], t[1], -t[0], t[0], t[2], t[0], tex("spruce_leaves"));
            TINT = 0xFFFFFF;
            tiled(g, sx, sy, -t[0], t[2], -t[0], t[0], t[2] + 0.12, t[0], tex("snow"));
        }
    }

    // flakes across the whole box, falling whole turns a loop so it closes without a cut
    private static void snow(Gfx g, int boxX, int boxY, float time, int count, int[] shapes, float alpha, int turns, int seed) {
        Random r = new Random(seed);
        for (int i = 0; i < count; i++) {
            float bx = r.nextFloat() * 184 + 7, by = r.nextFloat() * 140, sway = 3 + r.nextFloat() * 5;
            int shape = shapes[r.nextInt(shapes.length)];
            float fy = (by + time / PERIOD * 140 * turns) % 140;
            float fx = bx + (float) Math.sin(time / PERIOD * Math.PI * 2 * turns + i) * sway;
            float a = g.alpha;
            g.alpha *= alpha * Math.min(1, Math.min(fy, 140 - fy) / 18);
            g.pushTranslate(boxX + fx, boxY + 4 + fy);
            g.g.blit(GuiPipeline.TEXTURED, FLAKES, -4, -4, shape * 8, 0, 8, 8, 40, 8, g.a(0xFFFFFFFF));
            g.pop();
            g.alpha = a;
        }
    }

    // a box in house blocks, its texture repeating once a block so no pixel is stretched
    private static void tiled(Gfx g, float cx, float floor, double x0, double y0, double z0, double x1, double y1, double z1, Identifier tex) {
        for (double x = x0; x < x1 - 1e-6; x += 1) {
            double w = Math.min(1, x1 - x);
            for (double y = y0; y < y1 - 1e-6; y += 1) {
                double h = Math.min(1, y1 - y);
                flat(g, tex, Diorama.sx(cx, x * U, z1 * U), Diorama.sy(floor, x * U, (y + h) * U, z1 * U),
                    (float) (w * U) * Diorama.HX, (float) (w * U) * Diorama.HZ, 0, (float) (h * U) * Diorama.TALL, w, h, 0xFFD2C2BC);
            }
            for (double z = z0; z < z1 - 1e-6; z += 1) {
                double d = Math.min(1, z1 - z);
                flat(g, tex, Diorama.sx(cx, x * U, z * U), Diorama.sy(floor, x * U, y1 * U, z * U),
                    (float) (w * U) * Diorama.HX, (float) (w * U) * Diorama.HZ, (float) (-d * U) * Diorama.HX, (float) (d * U) * Diorama.HZ, w, d, 0xFFFFF5E3);
            }
        }
        for (double z = z0; z < z1 - 1e-6; z += 1) {
            double d = Math.min(1, z1 - z);
            for (double y = y0; y < y1 - 1e-6; y += 1) {
                double h = Math.min(1, y1 - y);
                flat(g, tex, Diorama.sx(cx, x1 * U, (z + d) * U), Diorama.sy(floor, x1 * U, (y + h) * U, (z + d) * U),
                    (float) (d * U) * Diorama.HX, (float) (-d * U) * Diorama.HZ, 0, (float) (h * U) * Diorama.TALL, d, h, 0xFF918AA3);
            }
        }
    }

    // something flat on the front wall: x/y its lower left corner, z how far out it sits
    private static void panel(Gfx g, float cx, float floor, double x, double y, double z, double w, double h, Identifier tex, int tint) {
        flat(g, tex, Diorama.sx(cx, x * U, z * U), Diorama.sy(floor, x * U, (y + h) * U, z * U),
            (float) (w * U) * Diorama.HX, (float) (w * U) * Diorama.HZ, 0, (float) (h * U) * Diorama.TALL, 1, 1, tint);
    }

    // a parallelogram showing the part of the texture that {@code w} x {@code h} blocks cover
    private static void flat(Gfx g, Identifier tex, float ox, float oy, float ux, float uy, float vx, float vy, double w, double h, int tint) {
        int tw = Math.max(1, (int) Math.round(w * 16)), th = Math.max(1, (int) Math.round(h * 16));
        g.g.pose().pushMatrix();
        g.g.pose().mul(new Matrix3x2f(ux / tw, uy / tw, vx / th, vy / th, ox, oy));
        int mixed = tint & 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) mixed |= (tint >> shift & 255) * (TINT >> shift & 255) / 255 << shift;
        g.g.blit(GuiPipeline.TEXTURED, tex, 0, 0, 0, 0, tw, th, 16, 16, g.a(mixed));
        g.g.pose().popMatrix();
    }

    private static void ground(Gfx g, float cx, float floor, double size) {
        Diorama.shadow(g, cx, floor, (float) size);
        box(g, cx, floor, -size / 2, -0.14, -size / 2, size / 2, 0, size / 2, tex("snow"));
    }

    private static void face(Gfx g, Identifier tex, float ox, float oy, float ux, float uy, float vx, float vy, int tint) {
        g.g.pose().pushMatrix();
        g.g.pose().mul(new Matrix3x2f(ux / 16, uy / 16, vx / 16, vy / 16, ox, oy));
        g.g.blit(GuiPipeline.TEXTURED, tex, 0, 0, 0, 0, 16, 16, 16, 16, g.a(tint));
        g.g.pose().popMatrix();
    }

    // a box in block space: its top and the two faces toward the eye
    private static void box(Gfx g, float cx, float floor, double x0, double y0, double z0, double x1, double y1, double z1, Identifier tex) {
        float tall = (float) ((y1 - y0) * Diorama.TALL);
        face(g, tex, Diorama.sx(cx, x0, z0), Diorama.sy(floor, x0, y1, z0), (float) (x1 - x0) * Diorama.HX, (float) (x1 - x0) * Diorama.HZ,
            (float) (z0 - z1) * Diorama.HX, (float) (z1 - z0) * Diorama.HZ, 0xFFFFF5E3);
        face(g, tex, Diorama.sx(cx, x0, z1), Diorama.sy(floor, x0, y1, z1), (float) (x1 - x0) * Diorama.HX, (float) (x1 - x0) * Diorama.HZ, 0, tall, 0xFFD2C2BC);
        face(g, tex, Diorama.sx(cx, x1, z1), Diorama.sy(floor, x1, y1, z1), (float) (z1 - z0) * Diorama.HX, (float) (z0 - z1) * Diorama.HZ, 0, tall, 0xFF918AA3);
    }

    private static void top(Gfx g, float cx, float floor, double x0, double y, double z0, double x1, double z1, int color) {
        g.g.pose().pushMatrix();
        g.g.pose().mul(new Matrix3x2f((float) (x1 - x0) * Diorama.HX / 8, (float) (x1 - x0) * Diorama.HZ / 8,
            (float) (z0 - z1) * Diorama.HX / 8, (float) (z1 - z0) * Diorama.HZ / 8, Diorama.sx(cx, x0, z0), Diorama.sy(floor, x0, y, z0)));
        g.rect(0, 0, 8, 8, g.a(color));
        g.g.pose().popMatrix();
    }

    private static Identifier skin() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? mc.player.getSkin().body().texturePath() : DefaultPlayerSkin.getDefaultTexture();
    }

    // the player, facing down-left, standing at x/z; {@code step} swings the legs and arms
    private static void player(Gfx g, float cx, float floor, double x, double z, double step) {
        player(g, cx, floor, x, z, step, 0);
    }

    // the same with {@code lie} blocks of snow on the shoulders and the head, each laid where nearer parts can cover it
    private static void player(Gfx g, float cx, float floor, double x, double z, double step, double lie) {
        Identifier skin = skin();
        double p = P;
        double legs = 12 * p, chest = 24 * p, crown = 32 * p;
        part(g, cx, floor, x - 4 * p, 0, z - 2 * p + step, x, legs, z + 2 * p + step, skin, 64, 0, 16, 4, 12, 4);
        part(g, cx, floor, x, 0, z - 2 * p - step, x + 4 * p, legs, z + 2 * p - step, skin, 64, 16, 48, 4, 12, 4);
        part(g, cx, floor, x - 8 * p, legs, z - 2 * p - step / 2, x - 4 * p, chest, z + 2 * p - step / 2, skin, 64, 40, 16, 4, 12, 4);
        if (lie > 0) box(g, cx, floor, x - 8 * p, chest, z - 2 * p, x - 4 * p, chest + lie, z + 2 * p, tex("snow"));
        part(g, cx, floor, x - 4 * p, legs, z - 2 * p, x + 4 * p, chest, z + 2 * p, skin, 64, 16, 16, 8, 12, 4);
        part(g, cx, floor, x + 4 * p, legs, z - 2 * p + step / 2, x + 8 * p, chest, z + 2 * p + step / 2, skin, 64, 32, 48, 4, 12, 4);
        if (lie > 0) box(g, cx, floor, x + 4 * p, chest, z - 2 * p, x + 8 * p, chest + lie, z + 2 * p, tex("snow"));
        part(g, cx, floor, x - 4 * p, chest, z - 4 * p, x + 4 * p, crown, z + 4 * p, skin, 64, 0, 0, 8, 8, 8);
        part(g, cx, floor, x - 4.4 * p, chest - 0.4 * p, z - 4.4 * p, x + 4.4 * p, crown + 0.4 * p, z + 4.4 * p, skin, 64, 32, 0, 8, 8, 8);
        if (lie > 0) box(g, cx, floor, x - 4.4 * p, crown + 0.4 * p, z - 4.4 * p, x + 4.4 * p, crown + 0.4 * p + lie, z + 4.4 * p, tex("snow"));
    }

    // the player mid-step, walking toward the eye: {@code swing} radians at the hip, the arms the other way
    private static void walker(Gfx g, float cx, float floor, double x, double z, double swing) {
        Identifier skin = skin();
        double p = P, legs = 12 * p, chest = 24 * p, crown = 32 * p;
        limb(g, cx, floor, x - 4 * p, x, legs, z, swing, skin, 0, 16);
        limb(g, cx, floor, x, x + 4 * p, legs, z, -swing, skin, 16, 48);
        limb(g, cx, floor, x - 8 * p, x - 4 * p, chest, z, -swing * 0.8, skin, 40, 16);
        part(g, cx, floor, x - 4 * p, legs, z - 2 * p, x + 4 * p, chest, z + 2 * p, skin, 64, 16, 16, 8, 12, 4);
        part(g, cx, floor, x - 4 * p, chest, z - 4 * p, x + 4 * p, crown, z + 4 * p, skin, 64, 0, 0, 8, 8, 8);
        part(g, cx, floor, x - 4.4 * p, chest - 0.4 * p, z - 4.4 * p, x + 4.4 * p, crown + 0.4 * p, z + 4.4 * p, skin, 64, 32, 0, 8, 8, 8);
        limb(g, cx, floor, x + 4 * p, x + 8 * p, chest, z, swing * 0.8, skin, 32, 48);
    }

    // a 4 x 12 x 4 arm or leg hanging from {@code top}, turned {@code angle} about it: positive swings the end forward
    private static void limb(Gfx g, float cx, float floor, double x0, double x1, double top, double z, double angle,
                             Identifier skin, int u, int v) {
        double p = P, len = 12 * p, half = 2 * p;
        float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
        // down the limb, and across it from back to front, each as it lands on the screen
        float lx = (float) (-len * sin) * Diorama.HX, ly = (float) (len * sin) * Diorama.HZ + (float) (len * cos) * Diorama.TALL;
        float dx = (float) (-2 * half * cos) * Diorama.HX, dy = (float) (2 * half * cos) * Diorama.HZ - (float) (2 * half * sin) * Diorama.TALL;
        double fy = top + half * sin, fz = z + half * cos;
        float wx = (float) (x1 - x0) * Diorama.HX, wy = (float) (x1 - x0) * Diorama.HZ;
        region(g, skin, Diorama.sx(cx, x0, z - half * cos), Diorama.sy(floor, x0, top - half * sin, z - half * cos), wx, wy, dx, dy,
            u + 4, v, 4, 4, 64, 0xFFFFF5E3);
        region(g, skin, Diorama.sx(cx, x0, fz), Diorama.sy(floor, x0, fy, fz), wx, wy, lx, ly, u + 4, v + 4, 4, 12, 64, 0xFFE4DAD6);
        region(g, skin, Diorama.sx(cx, x1, fz), Diorama.sy(floor, x1, fy, fz), -dx, -dy, lx, ly, u + 8, v + 4, 4, 12, 64, 0xFFA8A2B8);
    }

    // a box wearing an entity texture: u, v and the part's w x h x d are the model's own layout
    private static void part(Gfx g, float cx, float floor, double x0, double y0, double z0, double x1, double y1, double z1,
                             Identifier tex, int texH, int u, int v, int w, int h, int d) {
        float tall = (float) ((y1 - y0) * Diorama.TALL), wideX = (float) (x1 - x0), deep = (float) (z1 - z0);
        region(g, tex, Diorama.sx(cx, x0, z0), Diorama.sy(floor, x0, y1, z0), wideX * Diorama.HX, wideX * Diorama.HZ,
            -deep * Diorama.HX, deep * Diorama.HZ, u + d, v, w, d, texH, 0xFFFFF5E3);
        region(g, tex, Diorama.sx(cx, x0, z1), Diorama.sy(floor, x0, y1, z1), wideX * Diorama.HX, wideX * Diorama.HZ, 0, tall,
            u + d, v + d, w, h, texH, 0xFFE4DAD6);
        region(g, tex, Diorama.sx(cx, x1, z1), Diorama.sy(floor, x1, y1, z1), deep * Diorama.HX, -deep * Diorama.HZ, 0, tall,
            u + d + w, v + d, d, h, texH, 0xFFA8A2B8);
    }

    private static void region(Gfx g, Identifier tex, float ox, float oy, float ux, float uy, float vx, float vy,
                               int u, int v, int w, int h, int texH, int tint) {
        g.g.pose().pushMatrix();
        g.g.pose().mul(new Matrix3x2f(ux / w, uy / w, vx / h, vy / h, ox, oy));
        g.g.blit(GuiPipeline.TEXTURED, tex, 0, 0, u, v, w, h, 64, texH, g.a(tint));
        g.g.pose().popMatrix();
    }

    // the sheep's fleece: the same patch of its wool texture on each face
    private static void wool(Gfx g, float cx, float floor, double x0, double y0, double z0, double x1, double y1, double z1) {
        float tall = (float) ((y1 - y0) * Diorama.TALL), wideX = (float) (x1 - x0), deep = (float) (z1 - z0);
        region(g, WOOL, Diorama.sx(cx, x0, z0), Diorama.sy(floor, x0, y1, z0), wideX * Diorama.HX, wideX * Diorama.HZ,
            -deep * Diorama.HX, deep * Diorama.HZ, 34, 8, 8, 8, 32, 0xFFFFF8EC);
        region(g, WOOL, Diorama.sx(cx, x0, z1), Diorama.sy(floor, x0, y1, z1), wideX * Diorama.HX, wideX * Diorama.HZ, 0, tall,
            36, 8, 8, 8, 32, 0xFFDCD6D8);
        region(g, WOOL, Diorama.sx(cx, x1, z1), Diorama.sy(floor, x1, y1, z1), deep * Diorama.HX, -deep * Diorama.HZ, 0, tall,
            34, 8, 12, 8, 32, 0xFFB0AAC0);
    }

    // a cloud of breath, 0..1 through its life: it leaves along dx/dy, swells and thins
    private static void puff(Gfx g, float x, float y, float k, float dx, float dy, float size) {
        if (k <= 0 || k >= 1) return;
        float a = g.alpha;
        g.alpha *= Math.min(1, k * 5) * (1 - k) * 0.8f;
        Random r = new Random(5);
        float out = 1 - (1 - k) * (1 - k);
        for (int i = 0; i < 8; i++) {
            int s = Math.round((4 + 6 * k) * size * (0.7f + 0.5f * r.nextFloat()));
            float px = x + dx * out + (r.nextFloat() - 0.5f) * 12 * k * size, py = y + dy * out + (r.nextFloat() - 0.5f) * 7 * k * size;
            g.g.blit(GuiPipeline.TEXTURED, CLOUD, Math.round(px - s / 2f), Math.round(py - s / 2f), 0, 0, s, s, 8, 8, 8, 8, g.a(0xB0EEF4FF));
        }
        g.alpha = a;
    }

    private static void flakes(Gfx g, float cx, float floor, float time, int count) {
        Random r = new Random(12);
        for (int i = 0; i < count; i++) {
            float bx = r.nextFloat() * 150 - 75, by = r.nextFloat() * 100, speed = 1 + r.nextInt(2);
            int shape = r.nextInt(4);
            // whole turns of the box per loop, so the loop closes
            float fy = (by + time / PERIOD * 100 * speed) % 100;
            float fx = bx + (float) Math.sin(time / PERIOD * Math.PI * 4 + i) * 4;
            float a = g.alpha;
            g.alpha *= Math.min(1, Math.min(fy, 100 - fy) / 14) * 0.9f;
            g.g.blit(GuiPipeline.TEXTURED, FLAKES, (int) (cx + fx), (int) (floor - 88 + fy), shape * 8, 0, 8, 8, 8, 8, 40, 8, g.a(0xFFFFFFFF));
            g.alpha = a;
        }
    }

    // the game's own snow: flat sheets of one picture scrolling down
    private static void curtain(Gfx g, float cx, float floor, float time) {
        float scroll = time / PERIOD * 256;
        float a = g.alpha;
        g.alpha *= 0.85f;
        // the sheets one pixel to a pixel, overlapping as the game's columns do around you
        for (int col = -2; col < 2; col++)
            for (int layer = 0; layer < 2; layer++)
                g.g.blit(GuiPipeline.TEXTURED, VANILLA_SNOW, (int) cx + col * 48 + layer * 21, (int) floor - 94, layer * 17,
                    -(int) (scroll * (layer + 1)), 48, 108, 48, 108, 64, 256, g.a(0xFFFFFFFF));
        g.alpha = a;
    }
}
//?}
