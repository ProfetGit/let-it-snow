package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Consumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

public final class SubmitNodeCollector {
    public interface CustomGeometryRenderer {
        void render(PoseStack.Pose pose, VertexConsumer buffer);
    }

    private final MultiBufferSource buffers;
    private final Consumer<RenderType> used;

    public SubmitNodeCollector(MultiBufferSource buffers, Consumer<RenderType> used) {
        this.buffers = buffers;
        this.used = used;
    }

    public void submitCustomGeometry(PoseStack ps, RenderType type, CustomGeometryRenderer draw) {
        emit(draw, ps.last(), buffers.getBuffer(type));
        used.accept(type);
    }

    // before 1.21 renames.json wraps the buffer here
    public static void emit(CustomGeometryRenderer draw, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer out) {
        draw.render(pose, out);
    }
}
*///?}
