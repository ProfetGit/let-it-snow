package io.github.profetgit.letitsnow.selftest;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.blizzard.Blizzard;
import io.github.profetgit.letitsnow.snow.Snowfall;
import io.github.profetgit.letitsnow.breath.Fog;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.Splats;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.sound.Hush;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class Scenarios {
    static final int Y = 100;

    private Scenarios() {}

    static void cmd(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), c);
    }

    static Script build() {
        Script s = new Script();
        String shots = System.getProperty("let_it_snow.selftest.shots", "");
        if (!shots.isEmpty()) return PageShots.build(s, shots);
        s.run(mc -> {
            boolean hills = System.getProperty("let_it_snow.selftest.scene", "").contains("skyhills");
            if (mc.level == null && hills) TestCompat.createNaturalWorld(mc, "let_it_snowhills-" + System.currentTimeMillis());
            if (mc.level == null) TestCompat.createWorld(mc, "let_it_snowtest-" + System.currentTimeMillis());
        })
            .until("world to load", 2400, mc -> {
                // another mod's first-run guide (Punchy) pauses the game
                if (mc.player != null && mc.gui.screen() != null && mc.gui.screen().getClass().getSimpleName().equals("TutorialScreen")) mc.gui.setScreen(null);
                return mc.player != null && mc.level != null && mc.gui.screen() == null;
            })
            .waitTicks(40)
            .check("world loaded", mc -> mc.player.isAlive() ? null : "player not alive");
        s.server(srv -> {
            cmd(srv, "gamerule random_tick_speed 0");
            cmd(srv, "gamerule advance_time false");
            cmd(srv, "time set " + System.getProperty("let_it_snow.selftest.time", "6000"));
            cmd(srv, "forceload add -16 -16 16 16");
        }).until("platform chunks", 1200, mc -> {
            ServerLevel l = mc.getSingleplayerServer().overworld();
            for (int[] c : new int[][] {{-14, -14}, {14, 14}, {0, 0}}) if (!l.hasChunkAt(new BlockPos(c[0], Y, c[1]))) return false;
            return true;
        }).server(srv -> {
            cmd(srv, "fill -12 " + (Y - 1) + " -12 12 " + (Y - 1) + " 12 minecraft:stone");
            cmd(srv, "fill -12 " + Y + " -12 12 " + (Y + 6) + " 12 minecraft:air");
            cmd(srv, "tp @p 0.5 " + Y + " -3.5 0 8");
            cmd(srv, "gamemode creative @p");
            cmd(srv, "gamerule send_command_feedback false");
        }).waitTicks(40);
        String only = System.getProperty("let_it_snow.selftest.scene", "all");
        if (only.equals("all") || only.contains("smoke")) smoke(s);
        if (only.equals("all") || only.contains("icicles")) icicles(s);
        if (only.equals("all") || only.contains("snowbacks")) snowBacks(s);
        if (only.contains("snowplayer")) snowPlayer(s);
        if (only.equals("all") || only.contains("splats") && !only.contains("splatsclip")) splats(s);
        if (only.contains("splatsclip")) splatsClip(s);
        if (only.contains("skyhills")) skyHills(s);
        else if (only.contains("sky")) sky(s);
        if (only.contains("dark")) dark(s);
        if (only.equals("all") || only.contains("hush")) hush(s);
        if (only.equals("all") || only.contains("blizzard")) blizzard(s);
        if (only.equals("all") || only.contains("fog") && !only.contains("fogclip")) fog(s);
        if (only.contains("fogclip")) fogClip(s);
        if (only.contains("snowfall")) snowfall(s);
        if (only.contains("snowcost")) snowCost(s);
        if (only.contains("auroraland")) auroraLand(s);
        if (only.contains("iceflakes")) iceFlakes(s);
        if (only.contains("aurorastyles")) auroraStyles(s);
        if (only.contains("warmth")) warmth(s);
        if (only.contains("kick")) kick(s);
        if (only.equals("all") || only.contains("worldtop")) worldTop(s);
        if (only.contains("modmenu")) modMenu(s);
        if (only.contains("menudepth")) MenuDepth.build(s);
        // needs a 1920x1080 window: only when named
        if (only.contains("ui")) UiScenes.ui(s);
        return s;
    }

    /** A window just under the build limit, so the window scan reaches past the top of the world. */
    private static void worldTop(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "fill -1 316 2 1 318 2 minecraft:glass");
            cmd(srv, "tp @p 0.5 316 -3.5 0 0");
        }).waitTicks(100)
            .check("alive at the top of the world", mc -> mc.player.getY() > 315 ? null : "y " + mc.player.getY());
    }

    private static void hush(Script s) {
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "fill -8 " + Y + " -8 8 " + (Y + 6) + " 8 minecraft:air");
            cmd(srv, "tp @p 0.5 " + Y + " -3.5 0 0");
            cmd(srv, "weather rain");
        }).until("hush outdoors", 600, mc -> Hush.level() >= 1)
            .run(mc -> {
                mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.05);
                mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.BLOCKS).set(1.0);
                Hush.applied = 0;
            })
            .server(srv -> cmd(srv, "playsound minecraft:block.bell.use block @p 0 " + Y + " 20 4"))
            .until("far sound muffled", 100, mc -> Hush.applied > 0)
            .server(srv -> cmd(srv, "fill -3 " + (Y + 3) + " -6 3 " + (Y + 3) + " 0 minecraft:spruce_planks"))
            .waitTicks(40)
            .check("still hushed indoors", mc -> Hush.level() >= 1 ? null : "level " + Hush.level())
            .check("outside is open, inside is not", mc -> Hush.open(new net.minecraft.world.phys.Vec3(0.5, Y, 6.5))
                && !Hush.open(new net.minecraft.world.phys.Vec3(0.5, Y, -3.5)) ? null : "roof not seen")
            .server(srv -> cmd(srv, "weather clear"));
    }

    private static void fog(Script s) {
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -12 " + Y + " -12 12 " + (Y + 6) + " 12 minecraft:air");
            cmd(srv, "fill -4 " + Y + " 3 4 " + (Y + 3) + " 3 minecraft:stone");
            cmd(srv, "fill -2 " + (Y + 1) + " 3 2 " + (Y + 2) + " 3 minecraft:glass");
            cmd(srv, "gamemode creative @p");
            cmd(srv, "tp @p 0.5 " + Y + " 2.35 0 -2");
            cmd(srv, "weather clear");
            Config.get().tune.put(Tune.BREATH_IDLE, 12.0);
            Config.get().tune.put(Tune.BREATH_WALK, 12.0);
            Config.get().tune.put(Tune.FOG_HOLD, 40.0);
            Config.get().tune.put(Tune.FOG_FADE, 60.0);
        }).waitTicks(110)
            .check("breath fogs the glass", mc -> Fog.count() > 0 ? null : "no mist, made " + Fog.made)
            .capture("fog", 6).until("fog frames", 400, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .server(srv -> {
                Config.get().breathFog = false;
                Config.get().tune.put(Tune.BREATH_IDLE, 100000.0);
                Config.get().tune.put(Tune.BREATH_WALK, 100000.0);
            })
            .waitTicks(200)
            .check("mist clears", mc -> Fog.count() == 0 ? null : Fog.count() + " patches left")
            .server(srv -> {
                Config.get().breathFog = true;
                Config.get().tune.remove(Tune.BREATH_IDLE);
                Config.get().tune.remove(Tune.BREATH_WALK);
                Config.get().tune.remove(Tune.FOG_HOLD);
                Config.get().tune.remove(Tune.FOG_FADE);
            });
    }

    /** A villager breathes on a window with a pool behind it; named only, run with --var cam=2.6:1.8:0.9:45:7. */
    private static void fogClip(Script s) {
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -12 " + Y + " -12 12 " + (Y + 6) + " 12 minecraft:air");
            cmd(srv, "fill -5 " + Y + " 3 5 " + (Y + 3) + " 11 minecraft:stone");
            cmd(srv, "fill -4 " + Y + " 4 4 " + (Y + 2) + " 10 minecraft:water");
            cmd(srv, "fill -4 " + (Y - 1) + " 4 4 " + (Y - 1) + " 10 minecraft:sand");
            cmd(srv, "setblock 0 " + (Y + 1) + " 10 minecraft:sea_lantern");
            cmd(srv, "fill -3 " + Y + " 3 3 " + (Y + 2) + " 3 minecraft:glass");
            cmd(srv, "fill -3 " + Y + " 2 3 " + (Y + 2) + " 2 minecraft:air");
            summon(srv, "minecraft:villager", 0.5, 2.45, 0, "");
            cmd(srv, "weather clear");
            Config.get().tune.put(Tune.BREATH_IDLE, 28.0);
        }).waitTicks(40)
            .run(mc -> {
                SelfTest.aim();
                mc.gui.hud.getChat().clearMessages(true);
            })
            .waitTicks(60)
            .run(mc -> mc.gui.hud.getChat().clearMessages(true))
            .capture("fogclip", 660).until("fogclip frames", 3000, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .check("mist made", mc -> Fog.made > 0 ? null : "no mist")
            .server(srv -> Config.get().tune.remove(Tune.BREATH_IDLE));
    }

    /** A cabin at dusk in the snowfall; the first capture is vanilla's, the second the mod's. */
    private static void snowfall(Script s) {
        s.server(Scenarios::cabin).waitTicks(200)
            .run(mc -> {
                Config.get().snowfall = false;
                mc.gui.hud.getChat().clearMessages(true);
            }).waitTicks(5)
            .capture("snow_before", 1).until("before", 200, mc -> !SelfTest.capturing())
            .run(mc -> Config.get().snowfall = true).waitTicks(5)
            .capture("snow_after", 300).until("snowfall frames", 3000, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .check("flakes drawn", mc -> Snowfall.drawn > 300 ? null : "only " + Snowfall.drawn)
            .server(srv -> cmd(srv, "weather thunder")).waitTicks(240)
            .capture("snow_storm", 180).until("storm frames", 3000, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .check("blizzard in thunder", mc -> Blizzard.level() > 0.7f ? null : "level " + Blizzard.level())
            .server(srv -> cmd(srv, "weather clear"));
    }

    private static void cabin(MinecraftServer srv) {
        cmd(srv, "gamemode spectator @p");
        cmd(srv, "kill @e[type=!player]");
        cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 20) + " 16 minecraft:snowy_plains");
        cmd(srv, "fill -14 " + (Y - 1) + " -14 14 " + (Y - 1) + " 20 minecraft:snow_block");
        cmd(srv, "fill -14 " + Y + " -14 14 " + (Y + 8) + " 20 minecraft:air");
        cmd(srv, "fill -3 " + Y + " 6 3 " + (Y + 3) + " 11 minecraft:spruce_planks hollow");
        cmd(srv, "fill -4 " + (Y + 4) + " 5 4 " + (Y + 4) + " 12 minecraft:spruce_slab");
        cmd(srv, "fill -2 " + (Y + 1) + " 6 -1 " + (Y + 2) + " 6 minecraft:glass");
        cmd(srv, "fill 1 " + Y + " 6 1 " + (Y + 1) + " 6 minecraft:air");
        cmd(srv, "setblock 0 " + (Y + 2) + " 9 minecraft:lantern[hanging=false]");
        cmd(srv, "setblock 0 " + (Y + 1) + " 9 minecraft:spruce_fence");
        cmd(srv, "setblock 3 " + Y + " 3 minecraft:spruce_fence");
        cmd(srv, "setblock 3 " + (Y + 1) + " 3 minecraft:lantern");
        cmd(srv, "setblock -7 " + Y + " 10 minecraft:spruce_log");
        cmd(srv, "fill -9 " + (Y + 1) + " 8 -5 " + (Y + 3) + " 12 minecraft:spruce_leaves[persistent=true]");
        cmd(srv, "time set 13000");
        cmd(srv, "weather rain");
        cmd(srv, "tp @p 0.5 " + (Y + 0.6) + " -4.5 0 -4");
    }

    /** What the snowfall costs a frame: ms in submit, world lookups, frame gap; snowfall off against on, in rain and thunder. */
    private static void snowCost(Script s) {
        s.server(Scenarios::cabin).waitTicks(200);
        measure(s, "rain off", false);
        measure(s, "rain on", true);
        s.server(srv -> cmd(srv, "weather thunder")).waitTicks(240);
        measure(s, "thunder off", false);
        measure(s, "thunder on", true);
        s.check("submit cost", mc -> perFrame[0] < 2.5 && perFrame[1] < 4.5 ? null : "rain " + perFrame[0] + " ms, thunder " + perFrame[1] + " ms")
            .server(srv -> cmd(srv, "weather clear"));
    }

    private static final double[] perFrame = new double[2];

    private static void measure(Script s, String name, boolean on) {
        s.run(mc -> {
            Config.get().snowfall = on;
            Snowfall.nanos = Snowfall.frames = Snowfall.lookups = 0;
            SelfTest.meter = new java.util.ArrayList<>();
        }).until(name + " frames", 3000, mc -> SelfTest.meter.size() >= 200)
            .run(mc -> {
                java.util.List<Float> gaps = SelfTest.meter;
                SelfTest.meter = null;
                double gap = gaps.stream().mapToDouble(Float::doubleValue).average().orElse(0);
                long f = Math.max(1, Snowfall.frames);
                double ms = Snowfall.nanos / 1e6 / f;
                if (on) perFrame[name.startsWith("rain") ? 0 : 1] = ms;
                SelfTest.record("snowcost " + name, true, String.format("submit %.3f ms, lookups/frame %d, frame %.2f ms, drawn %d, submitted %d",
                    ms, Snowfall.lookups / f, gap, Snowfall.drawn, Snowfall.frames));
            });
    }

    /** A campfire and a lit furnace on a snowy lawn: bare damp ground around them, snow further out. */
    private static void warmth(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "gamerule doDaylightCycle false");
            cmd(srv, "gamerule randomTickSpeed 0");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 20) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -10 " + (Y - 1) + " -10 10 " + (Y - 1) + " 10 minecraft:grass_block[snowy=true]");
            cmd(srv, "fill -10 " + Y + " -10 10 " + (Y + 8) + " 10 minecraft:air");
            cmd(srv, "fill -10 " + Y + " -10 10 " + Y + " 10 minecraft:snow[layers=1]");
            cmd(srv, "setblock -3 " + Y + " 2 minecraft:campfire[lit=true]");
            cmd(srv, "setblock 4 " + Y + " 3 minecraft:furnace[lit=true,facing=north]");
            cmd(srv, "time set 6000");
            cmd(srv, "tp @p 0.5 " + (Y + 4) + " -4.5 0 32");
        }).waitTicks(5).run(mc -> mc.gui.hud.getChat().clearMessages(true))
            .capture("warm_melt", 240).until("melting", 2000, mc -> !SelfTest.capturing())
            .waitTicks(400)
            .check("snow melted by the fires", mc -> io.github.profetgit.letitsnow.snow.Warmth.at(new BlockPos(-2, Y, 2)) ? null : "not melted")
            .capture("warm_on", 1).until("warm", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten());
    }

    /** A cow dropped into the snow, then a villager hurried across it. */
    private static void kick(Script s) {
        int[] before = {0, 0};
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fill -10 " + (Y - 1) + " -10 10 " + (Y - 1) + " 10 minecraft:snow_block");
            cmd(srv, "fill -10 " + Y + " -10 10 " + (Y + 8) + " 10 minecraft:air");
            cmd(srv, "time set 6000");
            cmd(srv, "weather clear");
            cmd(srv, "tp @p 0.5 " + (Y + 1.6) + " -3.5 0 22");
            summon(srv, "minecraft:villager", -5, 0.5, -90, "");
        }).waitTicks(60).run(mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            before[0] = io.github.profetgit.letitsnow.snow.Kick.landed;
            before[1] = io.github.profetgit.letitsnow.snow.Kick.sprayed;
        })
            .capture("kick", 200)
            .server(srv -> cmd(srv, "summon minecraft:cow 0.5 " + (Y + 4) + " 1.5")).waitTicks(30)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-4.65) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-4.30) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-3.95) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-3.60) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-3.25) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-2.90) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-2.55) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-2.20) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-1.85) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-1.50) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-1.15) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-0.80) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-0.45) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (-0.10) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (0.25) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (0.60) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (0.95) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (1.30) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (1.65) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (2.00) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (2.35) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (2.70) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (3.05) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (3.40) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (3.75) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (4.10) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (4.45) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (4.80) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .server(srv -> cmd(srv, "tp @e[type=villager,limit=1] " + (5.15) + " " + Y + " 0.5 -90 0")).waitTicks(1)
            .until("kick frames", 2000, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .check("landing burst", mc -> io.github.profetgit.letitsnow.snow.Kick.landed > before[0] ? null : "none")
            .check("running spray", mc -> io.github.profetgit.letitsnow.snow.Kick.sprayed > before[1] ? null : "none");
    }

    /** The five looks, one picture each. */
    private static void auroraStyles(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fill -14 " + (Y - 1) + " -30 14 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "weather clear");
            cmd(srv, "time set 18000");
            cmd(srv, "tp @p 0.5 " + (Y + 6) + " 8 180 -24");
            io.github.profetgit.letitsnow.sky.Aurora.force = 1;
        }).waitTicks(80).run(mc -> mc.gui.hud.getChat().clearMessages(true));
        for (int i = 0; i < 5; i++) {
            int n = i;
            s.run(mc -> io.github.profetgit.letitsnow.sky.Aurora.forceStyle = n).waitTicks(20)
                .capture("style" + (n + 1), 1).until("style " + n, 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten());
        }
        s.run(mc -> {
            io.github.profetgit.letitsnow.sky.Aurora.forceStyle = -1;
            io.github.profetgit.letitsnow.sky.Aurora.force = -1;
        });
    }

    /** Looking down at ice over a lamp-lit bed while it snows: no flake may show what is under the ice. */
    private static void iceFlakes(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fillbiome -16 " + (Y - 6) + " -16 16 " + (Y + 20) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -10 " + Y + " -10 10 " + (Y + 8) + " 10 minecraft:air");
            cmd(srv, "fill -9 " + (Y - 4) + " -9 9 " + (Y - 4) + " 9 minecraft:black_concrete");
            cmd(srv, "fill -9 " + (Y - 3) + " -9 9 " + (Y - 2) + " 9 minecraft:air");
            cmd(srv, "fill -9 " + (Y - 1) + " -9 9 " + (Y - 1) + " 9 minecraft:ice");
            cmd(srv, "time set noon");
            cmd(srv, "weather rain");
            cmd(srv, "tp @p 0.5 " + (Y + 2) + " 0.5 0 55");
        }).waitTicks(220).run(mc -> mc.gui.hud.getChat().clearMessages(true))
            .capture("ice_flakes", 1).until("ice frames", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten());
    }

    /** From a height, looking north over snow: without the aurora, then with it. */
    private static void auroraLand(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 20) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -14 " + (Y - 1) + " -30 14 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "fill -14 " + Y + " -30 14 " + (Y + 8) + " 8 minecraft:air");
            cmd(srv, "fill -3 " + Y + " -14 3 " + (Y + 3) + " -10 minecraft:spruce_planks");
            cmd(srv, "weather clear");
            cmd(srv, "time set 18000");
            cmd(srv, "tp @p 0.5 " + (Y + 14) + " 8 180 4");
            io.github.profetgit.letitsnow.sky.Aurora.force = 0;
        }).waitTicks(100).run(mc -> mc.gui.hud.getChat().clearMessages(true))
            .capture("aurora_off", 1).until("off", 200, mc -> !SelfTest.capturing())
            .run(mc -> io.github.profetgit.letitsnow.sky.Aurora.force = 1).waitTicks(20)
            .capture("aurora_on", 1).until("on", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .run(mc -> io.github.profetgit.letitsnow.sky.Aurora.force = -1);
    }

    private static void blizzard(Script s) {
        int[] before = {0};
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -12 " + (Y - 1) + " -12 12 " + (Y - 1) + " 12 minecraft:grass_block");
            cmd(srv, "fill -12 " + Y + " -12 12 " + (Y + 6) + " 12 minecraft:air");
            cmd(srv, "fill -1 " + Y + " 2 1 " + (Y + 2) + " 4 minecraft:spruce_log");
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "tp @p 0.5 " + (Y + 2) + " -3.5 -90 8");
            cmd(srv, "weather rain");
            Config.get().tune.put(Tune.BLIZZARD_FORCE, 1.0);
        }).waitTicks(120)
            .run(mc -> before[0] = 0)
            .waitTicks(100)
            .check("blizzard rises", mc -> Blizzard.level() > 0.8f ? null : "level " + Blizzard.level())
            .check("flakes blown", mc -> Snowfall.drawn - before[0] > 600 ? null : "only " + Snowfall.drawn)
            .capture("blizzard", 8).until("blizzard frames", 400, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .server(srv -> {
                Config.get().blizzard = false;
                Config.get().tune.remove(Tune.BLIZZARD_FORCE);
                cmd(srv, "weather clear");
            })
            .waitTicks(160)
            .check("blizzard off", mc -> Blizzard.level() < 0.05f ? null : "level " + Blizzard.level());
        s.server(srv -> Config.get().blizzard = true);
    }

    private static void smoke(Script s) {
        s.check("mod loaded", mc -> io.github.profetgit.letitsnow.LetItSnow.platform().isModLoaded("let_it_snow") ? null : "let_it_snow not loaded")
            .check("player alive", mc -> mc.player.isAlive() ? null : "player not alive")
            .check("snow mesher hooked", mc -> TestCompat.meshed() ? null : "no mesher mixin ran")
            .capture("smoke", 1)
            .until("smoke frame written", 200, mc -> !SelfTest.capturing())
            .waitTicks(10);
    }

    private static void modMenu(Script s) {
        s.run(mc -> {
            try {
                for (java.lang.reflect.Method m : Class.forName("com.terraformersmc.modmenu.ModMenu").getMethods()) {
                    if (m.getName().equals("getConfigScreen")) mc.gui.setScreen((net.minecraft.client.gui.screens.Screen) m.invoke(null, "let_it_snow", null));
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }).waitTicks(20)
            .check("Mod Menu opens the settings", mc -> mc.gui.screen() instanceof io.github.profetgit.profetsettings.ProfetSettingsScreen ? null : "screen " + mc.gui.screen())
            .capture("modmenu", 1)
            .until("modmenu frame written", 200, mc -> !SelfTest.capturing())
            .run(mc -> mc.gui.setScreen(null));
    }

    private static void icicles(Script s) {
        int[] base = new int[1];
        BlockPos roof = new BlockPos(0, Y + 3, 1);
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "fill -3 " + Y + " 3 3 " + (Y + 2) + " 6 minecraft:cobblestone hollow");
            cmd(srv, "fill -4 " + (Y + 3) + " 2 4 " + (Y + 3) + " 7 minecraft:spruce_planks");
            cmd(srv, "fill -4 " + (Y + 3) + " 1 4 " + (Y + 3) + " 1 minecraft:spruce_stairs[facing=south]");
            cmd(srv, "tp @p 0.5 " + (Y + 1) + " -4.5 0 -8");
        }).waitTicks(100).run(mc -> mc.gui.hud.getChat().clearMessages(false))
            .check("icicles found", mc -> Icicles.count(0) >= 5 ? null : "only " + Icicles.count(0))
            .server(srv -> {
                Config.get().tune.put(Tune.ICE_PHASE, 100.0);
                cmd(srv, "weather rain");
            }).until("first icicles", 900, mc -> Icicles.count(1) >= 5).server(srv -> cmd(srv, "weather clear")).waitTicks(110)
            .capture("ice_young", 1).until("young", 200, mc -> !SelfTest.capturing())
            .server(srv -> {
                Config.get().tune.put(Tune.ICE_PHASE, 40.0);
                cmd(srv, "weather rain");
            }).waitTicks(300).server(srv -> cmd(srv, "weather clear")).waitTicks(120)
            .check("icicles grew", mc -> Icicles.count(3) >= 2 ? null : "long " + Icicles.count(3))
            .capture("ice_old", 1).until("old", 200, mc -> !SelfTest.capturing())
            .run(mc -> base[0] = Icicles.shattered())
            .server(srv -> cmd(srv, "fill -2 " + (Y + 3) + " 1 2 " + (Y + 3) + " 1 minecraft:air"))
            .waitTicks(7).capture("ice_fall", 1).until("fall", 200, mc -> !SelfTest.capturing()).waitTicks(60)
            .check("icicles shattered", mc -> Icicles.shattered() > base[0] ? null : "none shattered")
            .capture("ice_after", 1).until("after ice", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .server(srv -> {
                Config.get().tune.put(Tune.SNOW_PHASE, 60.0);
                cmd(srv, "fill -4 " + Y + " -1 -1 " + Y + " -1 minecraft:spruce_slab");
                cmd(srv, "fill 0 " + Y + " -1 3 " + Y + " -1 minecraft:oak_stairs[facing=south]");
                cmd(srv, "setblock 4 " + Y + " -1 minecraft:oak_trapdoor");
                cmd(srv, "setblock -4 " + Y + " 0 minecraft:stone_brick_stairs[facing=east]");
                cmd(srv, "tp @p 0.5 " + (Y + 1) + " -4.5 0 32");
                cmd(srv, "weather rain");
            }).waitTicks(300).server(srv -> cmd(srv, "weather clear")).waitTicks(110)
            .check("ledges snowed", mc -> SnowCaps.phase(new BlockPos(-2, Y, -1)) >= 2 ? null
                : "phase " + SnowCaps.phase(new BlockPos(-2, Y, -1)))
            .capture("ledges", 1).until("ledge frame", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .server(srv -> {
                cmd(srv, "fill -9 " + Y + " -1 -7 " + (Y + 2) + " -1 minecraft:spruce_log");
                cmd(srv, "fill -9 " + (Y + 1) + " -2 -5 " + (Y + 1) + " 0 minecraft:spruce_leaves[persistent=true]");
                cmd(srv, "fill -8 " + (Y + 3) + " -2 -6 " + (Y + 3) + " 0 minecraft:spruce_leaves[persistent=true]");
                cmd(srv, "fill -8 " + (Y + 4) + " -2 -6 " + (Y + 4) + " 0 minecraft:snow");
                cmd(srv, "tp @p -6.5 " + (Y + 2) + " -7.5 0 12");
                cmd(srv, "weather rain");
            }).waitTicks(260).server(srv -> cmd(srv, "weather clear")).waitTicks(110)
            .capture("leaves", 1).until("leaf frame", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .run(mc -> { Config.get().tune.remove(Tune.ICE_PHASE); Config.get().tune.remove(Tune.SNOW_PHASE); });
    }

    private static void snowBacks(Script s) {
        int[] shook = new int[1];
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "kill @e[type=!player]");
            summon(srv, "cow", -2.5, 2, 180, "");
            summon(srv, "sheep", 0.5, 2, 180, "");
            summon(srv, "horse", 3.5, 2, 180, "");
            cmd(srv, "tp @p 0.5 " + (Y + 3.2) + " -3.5 0 28");
            Config.get().tune.put(Tune.BACKS_FILL, 100.0);
            cmd(srv, "weather rain");
        }).until("some snow", 900, mc -> SnowBacks.most() > 0.35f)
            .capture("backs_young", 1).until("young", 200, mc -> !SelfTest.capturing())
            .until("thick snow", 900, mc -> SnowBacks.most() > 0.8f)
            .capture("backs_full", 1).until("full", 200, mc -> !SelfTest.capturing())
            .run(mc -> shook[0] = SnowBacks.shaken)
            .until("shake", 600, mc -> SnowBacks.shaken > shook[0])
            .capture("backs_shake", 40).until("shaking", 200, mc -> !SelfTest.capturing())
            .waitTicks(40).check("snow shaken off", mc -> SnowBacks.shaken > shook[0] ? null : "never shook")
            .server(srv -> cmd(srv, "weather clear"));
    }

    /** Snowballs at a wall, a window, a fence and three animals; they sit, slide off and are gone. */
    private static void splats(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "weather clear");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:grass_block");
            cmd(srv, "fill -8 " + Y + " -8 8 " + (Y + 6) + " 8 minecraft:air");
            cmd(srv, "fill -4 " + Y + " 4 4 " + (Y + 3) + " 4 minecraft:spruce_planks");
            cmd(srv, "fill -1 " + (Y + 1) + " 4 0 " + (Y + 2) + " 4 minecraft:glass_pane[east=true,west=true]");
            cmd(srv, "setblock 1 " + Y + " 2 minecraft:oak_fence");
            cmd(srv, "setblock -3 " + (Y + 2) + " 4 minecraft:snow_block");
            summon(srv, "cow", -2.2, 2.2, 90, "");
            summon(srv, "villager", 2.7, 2.2, 180, "");
            summon(srv, "sheep", 4.2, 1.6, 100, "");
            cmd(srv, "tp @p 0.5 " + (Y + 0.6) + " -2.5 0 4");
            Config.get().tune.put(Tune.SPLAT_HOLD, 80.0);
            Config.get().tune.put(Tune.SPLAT_SLIDE, 80.0);
        }).run(mc -> {
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            }).waitTicks(40)
            .capture("splats_throw", 110)
            .server(srv -> {
                ball(srv, 2.3, 2.6, 0.5);
                ball(srv, -0.4, 2.1, 0.5);
                ball(srv, 1.5, 0.75, 0);
                ball(srv, -2.4, 0.9, 0);
                ball(srv, 2.7, 1.1, 0);
                ball(srv, 4.2, 0.9, -0.5);
                ball(srv, -1.6, 3.2, 0.5);
            })
            .until("thrown", 300, mc -> !SelfTest.capturing())
            .check("splats on the wall, window and fence", mc -> Splats.onBlocks() >= 3 ? null : "on blocks " + Splats.onBlocks())
            .check("splats on the animals", mc -> Splats.onBodies() >= 3 ? null : "on bodies " + Splats.onBodies())
            .capture("splats_wide", 1).until("wide", 200, mc -> !SelfTest.capturing())
            .server(srv -> {
                cmd(srv, "tp @p -2.2 " + (Y - 0.2) + " -0.4 0 10");
                ball(srv, -2.5, 1.0, 0);
            }).waitTicks(20)
            .capture("splats_cow", 1).until("cow", 200, mc -> !SelfTest.capturing())
            .server(srv -> {
                cmd(srv, "tp @p 0.2 " + (Y + 0.4) + " 1.2 0 2");
                ball(srv, -0.6, 2.1, 2);
                ball(srv, 0.9, 1.6, 2);
            }).waitTicks(20)
            .capture("splats_close", 1).until("close", 200, mc -> !SelfTest.capturing())
            .server(srv -> {
                cmd(srv, "tp @p 3.4 " + (Y - 0.2) + " -0.8 0 10");
                ball(srv, 2.7, 1.6, 0);
                ball(srv, 4.2, 0.8, -0.5);
            }).waitTicks(20)
            .capture("splats_mobs", 1).until("mobs", 200, mc -> !SelfTest.capturing())
            .server(srv -> cmd(srv, "tp @p 0.2 " + (Y + 0.4) + " 1.2 0 2"))
            .waitTicks(65)
            .capture("splats_slide", 1).until("slide", 200, mc -> !SelfTest.capturing())
            .until("all gone", 400, mc -> Splats.onBlocks() == 0 && Splats.onBodies() == 0)
            .server(srv -> {
                // a player as the target: seen from in front, hit in the chest and the face
                cmd(srv, "kill @e[type=!player]");
                cmd(srv, "gamemode creative @p");
                cmd(srv, "tp @p 0.5 " + Y + " -2.5 0 0");
            }).run(mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                Config.get().tune.put(Tune.SPLAT_HOLD, 200.0);
            }).waitTicks(30)
            .server(srv -> {
                cmd(srv, "summon snowball 0.5 " + (Y + 1.1) + " 0.8 {Motion:[0.0d,0.07d,-0.7d]}");
                cmd(srv, "summon snowball 0.55 " + (Y + 1.7) + " 0.8 {Motion:[0.0d,0.07d,-0.7d]}");
            }).waitTicks(20)
            .check("splat on a player", mc -> Splats.onBodies() >= 1 ? null : "on bodies " + Splats.onBodies())
            .capture("splats_player", 1).until("player", 200, mc -> !SelfTest.capturing())
            .run(mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                Config.get().tune.remove(Tune.SPLAT_HOLD);
                Config.get().tune.remove(Tune.SPLAT_SLIDE);
                if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
    }

    /** Named only: a snowball fight filmed, balls one after another, then the splats sliding off. */
    private static void splatsClip(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "weather clear");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:grass_block");
            cmd(srv, "fill -8 " + Y + " -8 8 " + (Y + 6) + " 8 minecraft:air");
            cmd(srv, "fill -4 " + Y + " 4 4 " + (Y + 3) + " 4 minecraft:spruce_planks");
            cmd(srv, "fill -1 " + (Y + 1) + " 4 0 " + (Y + 2) + " 4 minecraft:glass_pane[east=true,west=true]");
            summon(srv, "cow", -1.6, 2.4, 90, "");
            summon(srv, "villager", 1.6, 2.4, 180, "");
            cmd(srv, "tp @p 0.0 " + (Y + 0.15) + " -0.1 0 6");
            Config.get().tune.put(Tune.SPLAT_HOLD, 60.0);
            Config.get().tune.put(Tune.SPLAT_SLIDE, 90.0);
        }).run(mc -> {
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            }).waitTicks(60)
            .run(mc -> mc.gui.hud.getChat().clearMessages(true))
            .capture("splatsclip", 600)
            .waitTicks(10).server(srv -> ball(srv, -0.6, 2.6, -0.5))
            .waitTicks(8).server(srv -> ball(srv, -1.6, 0.95, -0.5))
            .waitTicks(8).server(srv -> ball(srv, 0.7, 2.3, -0.5))
            .waitTicks(8).server(srv -> ball(srv, 1.6, 1.75, -0.5))
            .waitTicks(8).server(srv -> ball(srv, 0.1, 2.4, -0.5))
            .until("splatsclip frames", 3000, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .check("filmed", mc -> null)
            .run(mc -> {
                Config.get().tune.remove(Tune.SPLAT_HOLD);
                Config.get().tune.remove(Tune.SPLAT_SLIDE);
                if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
    }

    /** Named only: northern lights and the deeper night sky, with improved transparency off and then on. */
    private static void sky(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "weather clear");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:snowy_plains");
            cmd(srv, "time set 18000");
            cmd(srv, "tp @p 0.5 " + (Y + 2) + " 0.5 180 -35");
            Config.get().auroraNights = 1;
        }).run(mc -> {
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            }).waitTicks(300)
            .capture("sky_plain", 1).until("sky", 200, mc -> !SelfTest.capturing())
            .run(mc -> mc.options.improvedTransparency().set(true))
            .waitTicks(100)
            .capture("sky_oit", 1).until("sky oit", 200, mc -> !SelfTest.capturing())
            .check("sky drawn", mc -> null)
            .run(mc -> {
                mc.options.improvedTransparency().set(false);
                Config.get().auroraNights = 3;
                if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            })
            .server(srv -> cmd(srv, "time set 6000"));
    }

    /** Named only: the deep night sky over real hills; no star may show on land, also not on Voxy's far land (add-on voxy). */
    private static void skyHills(Script s) {
        int[] ground = {80};
        int[] chunks = {6};
        s.run(mc -> {
            chunks[0] = mc.options.renderDistance().get();
            mc.options.renderDistance().set(12);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        }).server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "weather clear");
            cmd(srv, "time set 18000");
            cmd(srv, "tp @p 200.5 140 200.5 180 20");
        }).waitTicks(900).server(srv -> {
            ServerLevel l = srv.overworld();
            ground[0] = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 200, 200);
            cmd(srv, "tp @p 200.5 " + (ground[0] + 12) + " 200.5 180 20");
        }).run(mc -> {
            mc.options.renderDistance().set(4);
            io.github.profetgit.letitsnow.sky.Aurora.force = 0;
        }).waitTicks(200);
        for (int pitch : new int[] {60, 15, -5}) {
            s.server(srv -> cmd(srv, "tp @p 200.5 " + (ground[0] + 12) + " 200.5 180 " + pitch))
                .run(mc -> {
                    Config.get().nightSky = false;
                    io.github.profetgit.letitsnow.sky.NightSky.force = 0;
                }).waitTicks(20)
                .capture("off_" + pitch, 1).until("off " + pitch, 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
                .run(mc -> {
                    Config.get().nightSky = true;
                    io.github.profetgit.letitsnow.sky.NightSky.force = 1;
                }).waitTicks(20)
                .capture("on_" + pitch, 1).until("on " + pitch, 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten());
        }
        s.check("sky filmed", mc -> null).run(mc -> {
            io.github.profetgit.letitsnow.sky.NightSky.force = -1;
            io.github.profetgit.letitsnow.sky.Aurora.force = -1;
            mc.options.renderDistance().set(chunks[0]);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        });
    }

    /** Named only: snow particles born just inside a stone wall, where the cell has no light; none may show black. */
    private static void dark(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "weather clear");
            cmd(srv, "kill @e[type=!player]");
            cmd(srv, "fill -4 " + (Y - 1) + " -4 4 " + (Y - 1) + " 4 minecraft:stone");
            cmd(srv, "tp @p 0.5 " + (Y - 0.4) + " -0.2 0 40");
        }).run(mc -> {
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            }).waitTicks(40)
            .each(8, mc -> {
                var snowball = new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, net.minecraft.world.item.Items.SNOWBALL);
                var block = new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState());
                mc.level.addParticle(snowball, -0.2, Y - 0.03, 1.3, 0, 0, 0);
                mc.level.addParticle(block, 0.5, Y - 0.03, 1.3, 0, 0, 0);
                mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, 1.2, Y - 0.03, 1.3, 0, 0, 0);
            })
            .capture("dark", 1).until("dark frame", 200, mc -> !SelfTest.capturing())
            .check("particles filmed", mc -> null)
            .run(mc -> {
                if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
    }

    /** A snowball flying south from x, h above the floor, z. */
    private static void ball(MinecraftServer srv, double x, double h, double z) {
        cmd(srv, "summon snowball " + x + " " + (Y + h) + " " + z + " {Motion:[0.0d,0.03d,0.7d]}");
    }

    private static void snowPlayer(Script s) {
        s.server(srv -> {
            cmd(srv, "gamemode survival @p");
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:snow_block");
            cmd(srv, "fill -8 " + Y + " -8 8 " + (Y + 6) + " 8 minecraft:air");
            cmd(srv, "tp @p 0.5 " + Y + " 0.5 0 5");
            Config.get().tune.put(Tune.BACKS_FILL, 100.0);
            cmd(srv, "weather rain");
        }).run(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT))
            .until("snow on player", 1200, mc -> SnowBacks.most() > 0.35f)
            .capture("player_young", 1).until("young", 200, mc -> !SelfTest.capturing())
            .until("thick snow", 1200, mc -> SnowBacks.most() > 0.8f)
            .capture("player_full", 1).until("full", 200, mc -> !SelfTest.capturing())
            .server(srv -> cmd(srv, "weather clear"));
    }

    private static void summon(MinecraftServer srv, String type, double x, double z, int yaw, String extra) {
        cmd(srv, "summon " + type + " " + x + " " + Y + " " + z + " {NoAI:1b,Silent:1b,Rotation:[" + yaw + "f,0f]" + extra + "}");
    }
}
