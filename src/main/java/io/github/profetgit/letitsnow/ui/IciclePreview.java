package io.github.profetgit.letitsnow.ui;

//? if >=26.3 {
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

// A roof block: icicles grow under it in the mod's three phases, an axe breaks it, they drop and shatter.
final class IciclePreview extends Stage {
    private static final float PERIOD = 4500, BACK = 4220, PHASE_1 = 350, PHASE_2 = 1000, PHASE_3 = 1650, HIT = 2500, BREAK = 3100;
    // the roof block's floor and the ground under it, from the box's top; the ground in blocks below the roof
    private static final int ROOF = 58, GROUND = 112;
    private static final double DROP = (GROUND - ROOF) / (double) Diorama.TALL;
    private static final Identifier FALL = own("textures/particle/icicle_fall.png");
    private final Tool tool = Tool.axe();

    private static Identifier own(String path) {
        return Identifier.fromNamespaceAndPath("let_it_snow", path);
    }

    @Override
    public void render(Gfx g, Ctx c, int x, int y, int w, int h) {
        Config config = Config.get();
        boolean on = config.enabled && config.icicles;
        float time = time(c, PERIOD, config.enabled, config.icicles);
        int ox = x + (w - Diorama.W) / 2;
        float cx = ox + Diorama.AX, floor = y + ROOF, ground = y + GROUND;
        Diorama.backdrop(g, ox, y);
        Diorama.shadow(g, cx, ground, time < BREAK ? 0.75f : time < BACK ? 0.45f : 0.45f + 0.3f * (time - BACK) / (PERIOD - BACK));

        Identifier planks = tex("spruce_planks"), snow = tex("snow");
        if (time < BREAK) {
            Diorama.body(g, cx, floor, new Diorama.Look(snow, planks, planks), new double[] {1, 1, 1},
                time >= HIT ? (int) ((time - HIT) / 60) : -1);
            lip(g, cx, floor);
            int phase = time >= PHASE_3 ? 3 : time >= PHASE_2 ? 2 : time >= PHASE_1 ? 1 : 0;
            if (on && phase > 0) Diorama.hang(g, own("textures/block/icicle_" + phase + ".png"), cx, floor);
        } else {
            float age = (time - BREAK) / MS;
            Random r = new Random(41);
            for (int i = 0; i < 26; i++) debris(g, r, cx, floor + 20, i % 3 == 0 ? snow : planks, age, false);
            if (on) falling(g, cx, floor, ground, age);
            r = new Random(41);
            for (int i = 0; i < 26; i++) debris(g, r, cx, floor + 20, i % 3 == 0 ? snow : planks, age, true);
            // the next roof block comes up out of the dark, bare, so the loop closes without a cut
            if (time >= BACK) {
                float alpha = g.alpha;
                g.alpha *= (time - BACK) / (PERIOD - BACK);
                Diorama.body(g, cx, floor, new Diorama.Look(snow, planks, planks), new double[] {1, 1, 1}, -1);
                lip(g, cx, floor);
                g.alpha = alpha;
            }
        }
        tool.draw(g, ox - 5, y + ROOF - Diorama.AY, swing(time, HIT, BREAK, true));
        if (!on) Diorama.note(g, x, y, w, h, t("off.icicles"));
        g.binding(Minecraft.getInstance().options.keyAttack, ox + 30, y + 40, c.sz.fs, time >= HIT && time < BREAK);
    }

    // the game's snow hanging a little over the block's two near edges
    private static void lip(Gfx g, float cx, float floor) {
        float top = floor - Diorama.TALL;
        for (int i = 0; i < 16; i++) {
            float deep = 3 + (i * 7 % 5 % 3);
            g.rectF(cx - Diorama.HX + i * 2, top + i, 2, deep, g.a(0xFFD5E2F0));
            g.rectF(cx + i * 2, top + Diorama.HZ - i - 1, 2, deep, g.a(0xFFAFC0D8));
        }
    }

    private static void debris(Gfx g, Random r, float cx, float floor, Identifier tex, float age, boolean front) {
        double x = r.nextDouble() - 0.5, y = r.nextDouble(), z = r.nextDouble() - 0.5;
        double[] v = {x * 0.2, (y - 0.3) * 0.25, z * 0.2};
        // the chips land on the ground, not at the roof's floor
        Diorama.chip(g, r, cx, (float) (floor + DROP * Diorama.TALL - 20), tex, age, x, y + DROP - 0.5, z, v, 1, 0.98f, 0.9, 4, 14, front);
    }

    // two icicles per open side, falling with the speeds of the mod's own particle
    private static void falling(Gfx g, float cx, float floor, float ground, float age) {
        Random r = new Random(7);
        for (int side = 0; side < 2; side++) {
            for (int k = -1; k <= 1; k += 2) {
                double px = side == 0 ? k * 0.22 : 0.47, pz = side == 0 ? 0.47 : k * 0.22;
                double centre = -0.5 + r.nextDouble() * 0.3, yd = -r.nextDouble() * 0.04;
                double low = centre - 0.05, bottom = -DROP;
                double was = low;
                int tick = 0;
                float landed = -1;
                while (tick <= (int) age) {
                    was = low;
                    yd -= 0.045;
                    low += yd;
                    yd *= 0.98;
                    tick++;
                    if (low <= bottom) {
                        landed = tick;
                        break;
                    }
                }
                float sx = Diorama.sx(cx, px, pz), foot = Diorama.sy(ground, px, 0, pz);
                if (landed < 0 || age < landed) {
                    double at = landed < 0 ? was + (low - was) * (age - (int) age) : Math.max(bottom, low);
                    float cy = Diorama.sy(floor, px, at + 0.05, pz);
                    Diorama.groundShadow(g, sx, foot, 0.4f, (at - bottom) * 0.5);
                    g.pushTranslate(sx - Diorama.TALL / 2, cy - Diorama.TALL / 2);
                    g.g.pose().scale(Diorama.TALL / 16, Diorama.TALL / 16);
                    g.g.blit(RenderPipelines.GUI_TEXTURED, FALL, 0, 0, 32, 0, 16, 16, 48, 16, g.a(0xFFFFFFFF));
                    g.pop();
                } else {
                    Random chips = new Random(100 + side * 10 + k);
                    Identifier ice = tex("ice");
                    for (int i = 0; i < 7; i++) {
                        double[] v = {(chips.nextDouble() - 0.5) * 0.22, 0.08 + chips.nextDouble() * 0.16, (chips.nextDouble() - 0.5) * 0.22};
                        Diorama.chip(g, chips, cx, ground, ice, age - landed, px + (chips.nextDouble() - 0.5) * 0.3, 0.05,
                            pz + (chips.nextDouble() - 0.5) * 0.3, v, 1, 0.98f, 0.8, 4, 15, true);
                    }
                }
            }
        }
    }
}
//?}
