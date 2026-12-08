package io.github.profetgit.letitsnow.snow;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.letitsnow.Config;
import io.github.profetgit.letitsnow.LetItSnow;
import io.github.profetgit.letitsnow.RenderPass;
import io.github.profetgit.letitsnow.Tune;
import io.github.profetgit.letitsnow.pop.ShaderPack;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * On the outer side of glass in snowy places, snow frames the window and lies on the sill. A window of many blocks acts as
 * one: its frame is where the glass ends. Heat from lamps and fire keeps glass clear. Nothing pops: levels fade.
 */
public final class WindowGlass {
    private static final int REACH = 2, REACH_Y = 1;

    private static final class Face {
        int x, y, z, light, mask;
        Direction dir;
        float a0, a1, plane, heat;
        boolean open, twin, snowy;
        /** The game's own snow layer stands against the glass: no painted snow on top of it. */
        boolean buried;
        int tint = 0xFFFFFF;
        /** A pane standing on a block: snow gathers on that block's top, outside the pane. */
        boolean ledge;
        /** Layers of the game's snow lying in the open in front of the pane, -1 none: the sill matches it. */
        int lying = -1;
        float level;

        int u() {
            return dir.getAxis() == Direction.Axis.Z ? x : z;
        }
    }

    private static final Long2ObjectOpenHashMap<List<Face>> SECTIONS = new Long2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<RenderType> TEXTURES = new Int2ObjectOpenHashMap<>();
    private static int[] snow;
    private static boolean failed;
    private static int scan;

    /** Test scenes only: the old double-drawn snow, to measure against. */
    public static boolean twoSided;
    /** Test scenes only: no snow painted on the glass, so what lies on the sill behind it can be seen. */
    public static boolean unpainted;

    /** For the test scenes. */
    public static int snowed;

    private WindowGlass() {}

    /** Test scenes: every face kept for the glass in a box, as text. */
    public static String describe(int x0, int y0, int z0, int x1, int y1, int z1) {
        StringBuilder b = new StringBuilder();
        for (List<Face> list : SECTIONS.values())
            for (Face f : list)
                if (f.x >= x0 && f.x <= x1 && f.y >= y0 && f.y <= y1 && f.z >= z0 && f.z <= z1)
                    b.append(String.format(" [%d,%d,%d %s mask=%d open=%b snowy=%b light=%x heat=%.2f twin=%b ledge=%b snow=%.2f tint=%06x]",
                        f.x, f.y, f.z, f.dir, f.mask, f.open, f.snowy, f.light, f.heat, f.twin, f.ledge, f.level, f.tint));
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            if (!glass(level.getBlockState(p.set(x, y, z)))) continue;
            b.append(String.format("%n  glass %d,%d,%d:", x, y, z));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(d);
                BlockState front = level.getBlockState(n);
                b.append(' ').append(d).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(front.getBlock()).getPath())
                    .append(front.isAir() || front.is(Blocks.SNOW) ? outside(level, n, d) ? "/OUT" : "/in" : "");
            }
        }
        return b.toString();
    }

    public static void clear() {
        SECTIONS.clear();
        SillSnow.clear();
    }

    private static boolean pane(BlockState s) {
        return s.is(Blocks.GLASS_PANE) || s.getBlock() instanceof StainedGlassPaneBlock;
    }

    private static boolean glass(BlockState s) {
        return pane(s) || s.is(BlockTags.IMPERMEABLE) && !s.is(Blocks.BARRIER);
    }

    private static boolean any() {
        Config c = Config.get();
        return c.enabled && c.glassFrost;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        if (!any() || level.dimension() != Level.OVERWORLD) {
            clear();
            return;
        }
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        int cx = SectionPos.blockToSectionCoord(cam.x), cy = SectionPos.blockToSectionCoord(cam.y), cz = SectionPos.blockToSectionCoord(cam.z);
        int w = 2 * REACH + 1, total = w * w * (2 * REACH_Y + 1);
        for (int k = 0; k < 3; k++) {
            int i = scan++ % total;
            if (scan >= total) scan = 0;
            scan(level, cx + i % w - REACH, cy + i / (w * w) - REACH_Y, cz + i / w % w - REACH);
        }
        SECTIONS.long2ObjectEntrySet().removeIf(e -> Math.abs(SectionPos.x(e.getLongKey()) - cx) > REACH
            || Math.abs(SectionPos.y(e.getLongKey()) - cy) > REACH_Y || Math.abs(SectionPos.z(e.getLongKey()) - cz) > REACH);

        sillSnow(mc, level);
        snowed = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (List<Face> list : SECTIONS.values()) {
            list.removeIf(f -> !glass(level.getBlockState(p.set(f.x, f.y, f.z))));
            for (Face f : list) {
                float target = target(f), now = f.level;
                f.level = target > now ? Math.min(target, now + 1 / 300f) : Math.max(target, now - 1 / 160f);
                if (f.level > 0.15f) snowed++;
            }
        }
    }

    /** Tells the chunk mesh which panes have snow on their sills, a section is rebuilt only on a change. */
    private static void sillSnow(Minecraft mc, ClientLevel level) {
        Long2IntOpenHashMap now = new Long2IntOpenHashMap();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (List<Face> list : SECTIONS.values())
            for (Face f : list) {
                if (!f.ledge) continue;
                // the game's own snow lies in front of the pane already: never both (the director prefers the game's)
                if (level.getBlockState(p.set(f.x + f.dir.getStepX(), f.y, f.z + f.dir.getStepZ())).is(Blocks.SNOW)) continue;
                int side = f.dir.get2DDataValue() * 2;
                long key = BlockPos.asLong(f.x, f.y, f.z);
                // the game's snow lying out in front puts it there too, whatever the window itself says
                int step = f.level > 0.5f || Config.get().glassFrost && (f.mask & 8) != 0 && f.lying >= 1 ? 1 : 0;
                now.put(key, now.get(key) | step << side);
            }
        // panes in the sections being watched that no longer qualify lose theirs; ones out of view keep it
        for (long key : SillSnow.positions()) {
            p.set(key);
            if (!now.containsKey(key) && SECTIONS.containsKey(SectionPos.asLong(p))) now.put(key, 0);
        }
        for (Long2IntMap.Entry e : now.long2IntEntrySet()) {
            if (!SillSnow.put(e.getLongKey(), e.getIntValue())) continue;
            p.set(e.getLongKey());
            mc.levelExtractor.setSectionDirty(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4);
        }
    }

    private static float target(Face f) {
        return Config.get().glassFrost && f.snowy && f.heat < 0.5f ? 1 : 0;
    }

    /** In front of the glass: air or snow, or something small that leaves most of the pane in view (a flower pot, a torch, a sign). */
    private static boolean clear(ClientLevel level, BlockPos n, BlockState front, Direction d) {
        if (front.isAir() || front.is(Blocks.SNOW)) return true;
        if (glass(front) || front.isSolidRender() || !front.getFluidState().isEmpty()) return false;
        return !Block.isFaceFull(front.getShape(level, n), d.getOpposite());
    }

    /** The outer side: open sky above it, or just past an overhang in front of it. */
    private static boolean outside(ClientLevel level, BlockPos n, Direction d) {
        BlockPos.MutableBlockPos p = n.mutable();
        for (int i = 0; i < 3; i++) {
            BlockState at = level.getBlockState(p);
            if (at.isSolidRender() || glass(at)) return false;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY()) return i == 0 || brighter(level, n, d);
            p.move(d);
        }
        // a window set deep in a porch or dormer: still the outer side when the sky lights it and the room behind is darker
        return level.getBrightness(LightLayer.SKY, n) >= 11 && brighter(level, n, d);
    }

    /** Under an overhang only: the pane's far side is darker, else this is the inside of a room whose other windows look out. */
    private static boolean brighter(ClientLevel level, BlockPos n, Direction d) {
        return level.getBrightness(LightLayer.SKY, n) > level.getBrightness(LightLayer.SKY, n.relative(d, -2));
    }

    private static void scan(ClientLevel level, int sx, int sy, int sz) {
        long key = SectionPos.asLong(sx, sy, sz);
        List<Face> old = SECTIONS.remove(key);
        if (sy < level.getMinSectionY() || sy > level.getMaxSectionY()) return;
        LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
        if (chunk == null) return;
        List<Face> out = new ArrayList<>();
        SECTIONS.put(key, out);
        LevelChunkSection sec = chunk.getSection(level.getSectionIndexFromSectionY(sy));
        if (sec.hasOnlyAir() || !sec.maybeHas(WindowGlass::glass)) return;
        Map<Long, Face> before = new HashMap<>();
        if (old != null) for (Face f : old) before.put(BlockPos.asLong(f.x, f.y, f.z) * 8 + f.dir.ordinal(), f);
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16 && out.size() < 300; x++) {
                    BlockState s = sec.getBlockState(x, y, z);
                    if (!glass(s)) continue;
                    int bx = SectionPos.sectionToBlockCoord(sx) + x, by = SectionPos.sectionToBlockCoord(sy) + y, bz = SectionPos.sectionToBlockCoord(sz) + z;
                    boolean pane = pane(s);
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        n.set(bx + d.getStepX(), by, bz + d.getStepZ());
                        BlockState front = level.getBlockState(n);
                        if (!clear(level, n, front, d) || !outside(level, n, d)) continue;
                        boolean positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                        float a0 = 0, a1 = 1, plane = positive ? 1 : 0;
                        if (pane) {
                            boolean lo = s.getValue(d.getAxis() == Direction.Axis.Z ? IronBarsBlock.WEST : IronBarsBlock.NORTH);
                            boolean hi = s.getValue(d.getAxis() == Direction.Axis.Z ? IronBarsBlock.EAST : IronBarsBlock.SOUTH);
                            if (!lo && !hi) continue;
                            a0 = lo ? 0 : 7 / 16f;
                            a1 = hi ? 1 : 9 / 16f;
                            plane = positive ? 9 / 16f : 7 / 16f;
                        }
                        Face f = new Face();
                        f.x = bx;
                        f.y = by;
                        f.z = bz;
                        f.dir = d;
                        f.buried = front.is(Blocks.SNOW);
                        f.tint = s.getBlock() instanceof net.minecraft.world.level.block.BeaconBeamBlock tinted ? tinted.getColor().getTextureDiffuseColor() & 0xFFFFFF : 0xFFFFFF;
                        f.a0 = a0;
                        f.a1 = a1;
                        f.plane = plane;
                        f.light = LightCoordsUtil.getLightCoords(level, n);
                        f.heat = Math.clamp((level.getBrightness(LightLayer.BLOCK, n) - 8) / 5f, 0, 1);
                        f.open = level.getBrightness(LightLayer.SKY, n) > 9;
                        q.set(bx, by - 1, bz);
                        f.ledge = pane && level.getBlockState(q).isFaceSturdy(level, q, Direction.UP);
                        f.snowy = f.open && level.getPrecipitationAt(n) == Biome.Precipitation.SNOW;
                        if (f.snowy) {
                            int around = SnowCaps.around(level, n.immutable());
                            if (f.ledge) f.lying = around;
                            // a cold biome alone is not enough: it is snowing, or snow lies there
                            f.snowy = level.isRaining() || around >= 1 || io.github.profetgit.letitsnow.winter.Winter.everywhere(level);
                        }
                        // the frame: every side and corner where the glass does not go on
                        int ux = d.getAxis() == Direction.Axis.Z ? 1 : 0, uz = 1 - ux, bit = 0, mask = 0;
                        for (int[] o : AROUND) {
                            if (!glass(level.getBlockState(q.set(bx + ux * o[0], by + o[1], bz + uz * o[0])))) mask |= 1 << bit;
                            bit++;
                        }
                        f.mask = mask;
                        Face was = before.get(BlockPos.asLong(bx, by, bz) * 8 + d.ordinal());
                        if (was != null) f.level = was.level;
                        else if (old == null) f.level = target(f);
                        // the same pane seen from its other side: only the near one of the two is drawn
                        if (!out.isEmpty()) {
                            Face last = out.get(out.size() - 1);
                            for (int i = out.size() - 1; i >= 0 && (last = out.get(i)).x == bx && last.y == by && last.z == bz; i--)
                                if (last.dir == d.getOpposite()) last.twin = f.twin = true;
                        }
                        out.add(f);
                    }
                }
            }
        }
    }

    /** Left, right, up, down, then the corners (along the window, up): the bits of a face's frame. */
    private static final int[][] AROUND = {{-1, 0}, {1, 0}, {0, 1}, {0, -1}, {-1, 1}, {1, 1}, {-1, -1}, {1, -1}};

    /** The block atlas's snow when the art was read: a resource reload brings a new one. */
    private static Object art;

    private static boolean loadArt() {
        Object now = SnowCaps.snow();
        if (now != art) {
            art = now;
            snow = null;
            failed = false;
            TEXTURES.clear();
        }
        if (snow != null) return true;
        if (failed) return false;
        try {
            snow = pixels("window_snow", 64, 28);
            return true;
        } catch (Exception e) {
            failed = true;
            LetItSnow.LOG.warn("Window texture missing", e);
            return false;
        }
    }

    private static int[] pixels(String name, int w, int h) throws java.io.IOException {
        try (InputStream in = Minecraft.getInstance().getResourceManager()
                 .open(Identifier.fromNamespaceAndPath(LetItSnow.ID, "textures/particle/" + name + ".png"));
             NativeImage img = NativeImage.read(in)) {
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) px[y * w + x] = img.getPixel(x * img.getWidth() / w, y * img.getHeight() / h);
            return px;
        }
    }

    /** Is there snow on this texel of a block's glass? Past the block's own edge the nearest texel speaks. */
    private static boolean covered(int mask, int variant, int tx, int ty) {
        tx = Math.clamp(tx, 0, 15);
        ty = Math.clamp(ty, 0, 15);
        boolean left = (mask & 1) != 0, right = (mask & 2) != 0, top = (mask & 4) != 0, sill = (mask & 8) != 0;
        // a window one block wide or high takes the small shapes, so it stays see-through
        boolean small = left && right || top && sill;
        int size = small ? 8 : 16, up = 15 - ty, alongX = (variant & 1) * 16 + tx, alongY = (variant >> 1) * 16 + ty;
        int thin = small ? 1 : 0;
        if (sill && up < 4 - thin * 2 && shape(alongX, 16 + up + thin * 2)) return true;
        if (top && ty < 3 - thin && shape(alongX, 20 + ty + thin)) return true;
        if (left && tx < 3 - thin && shape(alongY, 24 + tx + thin)) return true;
        if (right && 15 - tx < 3 - thin && shape((alongY + 13) % 32, 24 + 15 - tx + thin)) return true;
        for (int c = 0; c < 4; c++) {
            boolean atRight = (c & 1) != 0, atSill = (c & 2) != 0;
            if (!(atRight ? right : left) || !(atSill ? sill : top)) continue;
            int x = atRight ? 15 - tx : tx, y = atSill ? size - 1 - up : ty;
            if (x < size && y >= 0 && y < size && shape((small ? atSill ? 32 : 40 : atSill ? 0 : 16) + x, y)) return true;
        }
        return false;
    }

    private static boolean shape(int x, int y) {
        return snow[y * 64 + x] >>> 24 != 0;
    }

    /**
     * The joined snow, shaded as one drift: a white crest where its surface faces up, a cool rim where it faces
     * sideways or down, a faint dusting just past it. Same rules as {@code dev/art/window_snow_preview.py}.
     */
    private static int snowTexel(int mask, int variant, int tx, int ty) {
        boolean above = covered(mask, variant, tx, ty - 1), below = covered(mask, variant, tx, ty + 1);
        boolean west = covered(mask, variant, tx - 1, ty), east = covered(mask, variant, tx + 1, ty);
        if (!covered(mask, variant, tx, ty)) return above || below || west || east ? 0x46EAF6FC : 0;
        if (!above) return 0xFFFFFFFF;
        if (!below || !west || !east) return 0xFFC6DDEF;
        // a line of shade where the glass's snow meets the sill's
        if ((mask & 8) != 0 && ty == 15) return 0xFFDCEDF6;
        if (!covered(mask, variant, tx, ty + 2) || !covered(mask, variant, tx - 2, ty) || !covered(mask, variant, tx + 2, ty)) return 0xFFE0F0F8;
        return snow[(((variant >> 1) * 5 + ty & 15)) * 64 + 48 + ((variant & 1) * 7 + tx & 15)];
    }

    /** One picture for a place in the 2 x 2 grain and a frame, made the first time it is needed. */
    private static RenderType texture(int variant, int mask) {
        int key = variant << 8 | mask;
        RenderType type = TEXTURES.get(key);
        if (type != null) return type;
        NativeImage img = new NativeImage(16, 16, true);
        for (int i = 0; i < 256; i++) img.setPixel(i % 16, i / 16, snowTexel(mask, variant, i % 16, i / 16));
        Identifier id = Identifier.fromNamespaceAndPath(LetItSnow.ID, "glass/" + key);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
        // never the emissive type: a shader pack makes it glow, far whiter than the snow beside the window
        type = RenderTypes.entityTranslucent(id);
        TEXTURES.put(key, type);
        return type;
    }

    private static double distanceTo(Face f, Vec3 cam) {
        double dx = f.x + 0.5 - cam.x, dy = f.y + 0.5 - cam.y, dz = f.z + 0.5 - cam.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static void submit(RenderPass pass) {
        if (pass.camera == null || !any()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (unpainted || SECTIONS.isEmpty() || !loadArt()) return;
        Vec3 cam = pass.cam;
        // a pack shades a pane like the wall round it: there ice and snow take the full white of snow
        boolean pack = ShaderPack.active();
        Map<RenderType, List<float[]>> batches = new LinkedHashMap<>();
        Map<RenderType, List<Face>> faces = new LinkedHashMap<>();
        for (List<Face> list : SECTIONS.values()) {
            for (Face f : list) {
                double dist = distanceTo(f, cam);
                if (dist > 40) continue;
                if (f.twin && (cam.x - f.x - 0.5) * f.dir.getStepX() + (cam.z - f.z - 0.5) * f.dir.getStepZ() < 0) continue;
                boolean roomSide = (cam.x - f.x - 0.5) * f.dir.getStepX() + (cam.z - f.z - 0.5) * f.dir.getStepZ() < 0;
                if (f.level <= 0.01f || f.buried) continue;
                float fade = (float) Math.clamp((40 - dist) / 8, 0, 1);
                RenderType type = texture((f.u() & 1) | (f.y & 1) << 1, f.mask & 15);
                faces.computeIfAbsent(type, t -> new ArrayList<>()).add(f);
                batches.computeIfAbsent(type, t -> new ArrayList<>())
                    .add(new float[] {0, fade * f.level, (roomSide ? 0.0017f : 0.0031f) + (float) (dist * dist * 2.5e-6),
                        roomSide ? 1 : 0, pack ? 255 : 210});
            }
        }
        double cx = cam.x, cy = cam.y, cz = cam.z;
        batches.forEach((type, list) -> {
            List<Face> at = faces.get(type);
            boolean anyRoom = false, anyOut = false;
            for (float[] w : list) {
                if (w[3] > 0) anyRoom = true;
                else anyOut = true;
            }
            // from the room the frost lies outside the glass: drawn before the glass, so the pane is seen over it
            if (anyRoom) pass.collector.submitCustomGeometry(pass.ps, type, (pose, buffer) -> {
                for (int i = 0; i < list.size(); i++) if (list.get(i)[3] > 0) quad(pose, buffer, at.get(i), list.get(i), cx, cy, cz);
            });
            if (anyOut) io.github.profetgit.letitsnow.fx.Texels.afterWater(pass, type, (pose, buffer) -> {
                for (int i = 0; i < list.size(); i++) if (list.get(i)[3] <= 0) quad(pose, buffer, at.get(i), list.get(i), cx, cy, cz);
            });
        });
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Face f, float[] what, double cx, double cy, double cz) {
        float u0 = f.a0, u1 = f.a1;
        // from the room too the frost lies on the outer side of the pane; it is drawn before the glass (see submit)
        float sign = f.dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1;
        float plane = f.plane + sign * what[2];
        boolean z = f.dir.getAxis() == Direction.Axis.Z;
        // ice only scatters the light that falls on it: a little under white, so it never reads as glowing beside snow
        // settled snow is as white as the snow lying beside it
        int grey = (int) what[4];
        int r = grey, g = grey, b = grey;
        float alpha = what[1];
        int argb = (int) (alpha * 255) << 24 | r << 16 | g << 8 | b;
        // one quad: the pipeline draws both sides. A second copy with the other winding lay at the same depth and, split
        // along the other diagonal, won the depth test on some pixels and not others as the camera moved: frost flickered
        // the game lights a quad's back darker than its front: wind it so its front faces the camera (on south and west
        // windows the fixed order showed the back, and the frost turned grey)
        double side = z ? cz - (f.z + plane) : cx - (f.x + plane);
        boolean front = z ? side < 0 : side > 0;
        for (int pass = 0; pass < (twoSided ? 8 : 4); pass++) {
            int v = pass < 4 ? (front ? pass : 3 - pass) : 7 - pass;
            boolean far = v >= 2, top = v == 1 || v == 2;
            float a = far ? f.a1 : f.a0;
            buffer.addVertex(pose, (float) (f.x + (z ? a : plane) - cx), (float) (f.y + (top ? 1 : 0) - cy), (float) (f.z + (z ? plane : a) - cz))
                .setColor(argb).setUv(far ? u1 : u0, top ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(f.light).setNormal(pose, 0, 1, 0);
        }
    }
}
