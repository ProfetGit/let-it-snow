package io.github.profetgit.letitsnow.selftest;

import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.snow.Icicles;
import io.github.profetgit.letitsnow.snow.SnowBacks;
import io.github.profetgit.letitsnow.snow.SnowCaps;
import io.github.profetgit.letitsnow.sound.Hush;
import net.fabricmc.loader.api.FabricLoader;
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
        s.run(mc -> {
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
        if (only.equals("all") || only.contains("hush")) hush(s);
        if (only.equals("all") || only.contains("winter")) winter(s);
        // needs a 1920x1080 window: only when named
        if (only.contains("ui")) UiScenes.ui(s);
        return s;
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

    private static void winter(Script s) {
        BlockPos leaf = new BlockPos(0, Y + 2, 3);
        s.server(srv -> {
            cmd(srv, "fillbiome -16 " + (Y - 4) + " -16 16 " + (Y + 8) + " 16 minecraft:plains");
            cmd(srv, "fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:grass_block");
            cmd(srv, "fill -8 " + Y + " -8 8 " + (Y + 6) + " 8 minecraft:air");
            cmd(srv, "fill -2 " + (Y + 2) + " 2 2 " + (Y + 2) + " 5 minecraft:oak_leaves[persistent=true]");
            cmd(srv, "fill -4 " + Y + " 0 -2 " + Y + " 3 minecraft:short_grass");
            cmd(srv, "fill 2 " + Y + " 0 4 " + Y + " 3 minecraft:fern");
            cmd(srv, "fill -1 " + Y + " -1 1 " + Y + " 1 minecraft:pink_petals[flower_amount=4]");
            cmd(srv, "gamemode spectator @p");
            cmd(srv, "tp @p 0.5 " + (Y + 4) + " -1.5 0 35");
            cmd(srv, "weather rain");
            Config.get().tune.put(Tune.WINTER_SECONDS, 3.0);
            Config.get().winter = true;
        }).waitTicks(200)
            .check("rain is snow", mc -> mc.level.getPrecipitationAt(new BlockPos(0, Y + 4, 0))
                == net.minecraft.world.level.biome.Biome.Precipitation.SNOW ? null : "still rain")
            .check("oak leaves snowed", mc -> SnowCaps.phase(leaf) >= 2 ? null : "phase " + SnowCaps.phase(leaf))
            .capture("winter", 1).until("winter frame", 200, mc -> !SelfTest.capturing() && SelfTest.framesWritten())
            .server(srv -> {
                Config.get().winter = false;
                Config.get().tune.remove(Tune.WINTER_SECONDS);
                cmd(srv, "weather clear");
            });
    }

    private static void smoke(Script s) {
        s.check("mod loaded", mc -> FabricLoader.getInstance().isModLoaded("let_it_snow") ? null : "let_it_snow not loaded")
            .check("player alive", mc -> mc.player.isAlive() ? null : "player not alive")
            .capture("smoke", 1)
            .until("smoke frame written", 200, mc -> !SelfTest.capturing())
            .waitTicks(10);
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

    private static void summon(MinecraftServer srv, String type, double x, double z, int yaw, String extra) {
        cmd(srv, "summon " + type + " " + x + " " + Y + " " + z + " {NoAI:1b,Silent:1b,Rotation:[" + yaw + "f,0f]" + extra + "}");
    }
}
