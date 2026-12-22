package io.github.profetgit.letitsnow.sky;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=26.1 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayDeque;
import java.util.function.BiConsumer;
import org.joml.Vector4f;
//?}

/**
 * Draws the sky's glows in the game's own sky pass, before any land: land then covers them at every distance, also
 * land another mod (Voxy) draws beyond the view distance. Drawn with the world on a sphere round the player, they
 * were painted over everything farther than that sphere.
 */
public final class SkyPass {
    static final float RADIUS = 100;

    private SkyPass() {}

    /** Whether the glows go into the sky pass. Shader packs replace that pass and drop them, so there they stay with the world. */
    static boolean used() {
//? if >=26.1 {
        return !io.github.profetgit.letitsnow.pop.ShaderPack.active();
//?} else {
/*        return false;
*///?}
    }

    /** With the world the sphere is nearer than far land, so nothing is drawn below the horizon, where that land lies. */
    static float aboveLand(float y) {
        if (used()) return 1;
        float x = Math.max(0, Math.min(1, y / 0.08f));
        return x * x * (3 - 2 * x);
    }

//? if >=26.1 {
    private static final int KEPT = 4;
    private static final ArrayDeque<GpuBuffer> BUFFERS = new ArrayDeque<>();
    private static ByteBufferBuilder bytes;

    static void draw(RenderPass pass, RenderPipeline pipeline, BiConsumer<PoseStack.Pose, VertexConsumer> shape) {
        if (bytes == null) bytes = new ByteBufferBuilder(1 << 20);
        BufferBuilder out = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
        shape.accept(new PoseStack().last(), out);
        try (var mesh = out.build()) {
            if (mesh == null) return;
            GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Let it snow! sky", 40, mesh.vertexBuffer());
            BUFFERS.add(buffer);
            // the graphics card may still be reading the last frames' buffers
            while (BUFFERS.size() > KEPT) BUFFERS.poll().close();
            int count = mesh.drawState().indexCount();
            var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            var index = indices.getBuffer(count);
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(1, 1, 1, 1)));
            pass.setVertexBuffer(0, buffer.slice());
            pass.setIndexBuffer(index, indices.type());
            pass.drawIndexed(count, 1, 0, 0, 0);
        }
    }
//?}
}
