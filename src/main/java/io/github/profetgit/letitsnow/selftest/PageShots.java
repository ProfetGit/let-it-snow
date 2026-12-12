package io.github.profetgit.letitsnow.selftest;

import io.github.profetgit.letitsnow.sky.Aurora;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.Vec3;

/**
 * Page footage in a natural snowy village, driven by a text file ({@code --var shots=<name>}, read from ~/.cache/lis_shots), one step a line:
 * {@code cmd <command>} (~ is the village), {@code cam dx dy dz yaw pitch}, {@code wait <ticks>},
 * {@code shot <name> <frames>}, {@code aurora <force> <style>}.
 */
final class PageShots {
    private static BlockPos origin = BlockPos.ZERO;

    private PageShots() {}

    private static void run(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withPosition(Vec3.atLowerCornerOf(origin)), c);
    }

    static Script build(Script s, String file) {
        s.run(mc -> {
            if (mc.level == null) TestCompat.createNaturalWorld(mc, "lis_page-" + System.currentTimeMillis());
        })
            .until("world", 4800, mc -> mc.player != null && mc.level != null && mc.gui.screen() == null)
            .waitTicks(40)
            .server(srv -> {
                ServerLevel l = srv.overworld();
                var village = l.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.VILLAGE_SNOWY);
                var found = l.getChunkSource().getGenerator().findNearestMapStructure(l, HolderSet.direct(village), BlockPos.ZERO, 200, false);
                if (found == null) throw new IllegalStateException("no snowy village");
                origin = found.getFirst();
                run(srv, "gamerule send_command_feedback false");
                run(srv, "gamerule advance_time false");
                run(srv, "gamerule advance_weather false");
                run(srv, "gamerule spawn_mobs false");
                run(srv, "gamemode spectator @a");
                run(srv, "tp @a ~ 140 ~");
            })
            .waitTicks(200)
            .server(srv -> {
                ServerLevel l = srv.overworld();
                origin = new BlockPos(origin.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ()), origin.getZ());
                SelfTest.record("village", true, origin.toShortString());
            })
            .run(mc -> {
                mc.options.renderDistance().set(12);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
        try {
            for (String line : Files.readAllLines(Path.of(System.getProperty("user.home"), ".cache/lis_shots", file + ".txt"))) {
                String[] w = line.trim().split(" +", 2);
                if (w[0].isEmpty() || w[0].startsWith("#")) continue;
                String[] a = w.length > 1 ? w[1].split(" +") : new String[0];
                switch (w[0]) {
                    case "cmd" -> s.server(srv -> run(srv, w[1]));
                    case "cam" -> s.server(srv -> run(srv, "execute positioned ~ ~ ~ run tp @a ~" + a[0] + " ~" + a[1] + " ~" + a[2] + " " + a[3] + " " + a[4]));
                    case "wait" -> s.waitTicks(Integer.parseInt(a[0]));
                    case "aurora" -> s.run(mc -> {
                        Aurora.force = Float.parseFloat(a[0]);
                        Aurora.forceStyle = Integer.parseInt(a[1]);
                    });
                    case "tune" -> s.run(mc -> io.github.profetgit.letitsnow.Config.get().tune.put(a[0], Double.parseDouble(a[1])));
                    case "clouds" -> s.run(mc -> mc.options.cloudStatus().set(a[0].equals("on")
                        ? net.minecraft.client.CloudStatus.FANCY : net.minecraft.client.CloudStatus.OFF));
                    case "mod" -> s.run(mc -> io.github.profetgit.letitsnow.Config.get().enabled = a[0].equals("on"));
                    case "glass" -> s.run(mc -> SelfTest.record("glass", true, io.github.profetgit.letitsnow.snow.WindowGlass.describe(
                        origin.getX() - 1, origin.getY() + 35, origin.getZ() - 2, origin.getX() + 2, origin.getY() + 39, origin.getZ() + 2)));
                    case "piles" -> s.run(mc -> {
                        var lo = origin.offset(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
                        var hi = origin.offset(Integer.parseInt(a[3]), Integer.parseInt(a[4]), Integer.parseInt(a[5]));
                        StringBuilder b = new StringBuilder("raining=" + mc.level.isRaining() + " ");
                        for (var q : net.minecraft.core.BlockPos.betweenClosed(lo, hi))
                            if (mc.level.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.ButtonBlock)
                                b.append("[button ").append(q.toShortString()).append(" phase=").append(io.github.profetgit.letitsnow.snow.SnowCaps.phase(q)).append("] ");
                        SelfTest.record("piles", true, b.toString());
                    });
                    case "shot" -> s.run(mc -> mc.gui.hud.getChat().clearMessages(true))
                        .capture(a[0], Integer.parseInt(a[1]))
                        .until(a[0], 6000, mc -> !SelfTest.capturing() && SelfTest.framesWritten());
                    default -> throw new IllegalStateException("unknown step " + w[0]);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return s;
    }
}
