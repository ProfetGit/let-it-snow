package io.github.profetgit.letitsnow.snow;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
//? if >=26.1 {
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.Blocks;
*///?}

/** Reading and rebuilding a model's quads: the one place their shape differs between Minecraft versions. */
public final class Quads {
    private Quads() {}

//? if >=26.1 {
    /** The quads of one cull face, or the unculled ones for null. */
    static List<BakedQuad> of(BlockStateModel model, BlockState state, BlockPos pos, Direction side) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(state.getSeed(pos)), parts);
        List<BakedQuad> out = new ArrayList<>();
        for (BlockStateModelPart part : parts) out.addAll(part.getQuads(side));
        return out;
    }

    static BlockStateModel like(BlockStateModel model, List<BakedQuad> quads, boolean ao) {
        return new SnowCaps.Model(List.copyOf(quads), model.particleMaterial(), model.materialFlags(), ao);
    }

    static BakedQuad moved(BakedQuad q, float dy) {
        return new BakedQuad(up(q.position0(), dy), up(q.position1(), dy), up(q.position2(), dy), up(q.position3(), dy),
            q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), q.materialInfo());
    }

    private static Vector3f up(Vector3fc v, float dy) {
        return new Vector3f(v.x(), v.y() + dy, v.z());
    }

    static float minY(BakedQuad q) {
        return Math.min(Math.min(q.position0().y(), q.position1().y()), Math.min(q.position2().y(), q.position3().y()));
    }

    static Direction facing(BakedQuad q) {
        return q.direction();
    }
//?} else {
/*    static List<BakedQuad> of(BlockStateModel model, BlockState state, BlockPos pos, Direction side) {
        return model.getQuads(state, side, RandomSource.create(state.getSeed(pos)));
    }

    static BlockStateModel like(BlockStateModel model, List<BakedQuad> quads, boolean ao) {
        return new SnowCaps.Model(List.copyOf(quads),
            new io.github.profetgit.letitsnow.legacy.Material.Baked(model.getParticleIcon(), false), 0, ao);
    }

    // eight ints a vertex, x y z first, in blocks
    static BakedQuad moved(BakedQuad q, float dy) {
        int[] v = q.getVertices().clone();
        for (int i = 1; i < v.length; i += 8) v[i] = Float.floatToRawIntBits(Float.intBitsToFloat(v[i]) + dy);
        return new BakedQuad(v, q.getTintIndex(), q.getDirection(), q.getSprite(), q.isShade());
    }

    static float minY(BakedQuad q) {
        float y = Float.MAX_VALUE;
        for (int i = 1; i < q.getVertices().length; i += 8) y = Math.min(y, Float.intBitsToFloat(q.getVertices()[i]));
        return y;
    }

    static Direction facing(BakedQuad q) {
        return q.getDirection();
    }

    // for the smoke scene: a mesher hook that stops applying says nothing by itself
    public static volatile boolean meshed;

    // Sodium takes a model's render layer from the block state handed to it: ours say which they need
    public static Operation<Void> layered(Operation<Void> original) {
        return args -> {
            meshed = true;
            if (args[1] instanceof SnowCaps.Model m)
                args[2] = (m.flags() != 0 ? Blocks.ICE : Blocks.GLASS).defaultBlockState();
            return original.call(args);
        };
    }
*///?}
}
