package io.github.profetgit.letitsnow;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
//? if >=26.1 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} else {
/*import io.github.profetgit.letitsnow.legacy.CameraRenderState;
import io.github.profetgit.letitsnow.legacy.SubmitNodeCollector;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
*///?}

/** What the world draw hook hands to the effects: the pose stack, the camera and where blocks and items are submitted. */
public final class RenderPass {
    public final PoseStack ps;
    public final Vec3 cam;
    public final Matrix4fc projection, viewRotation;
    /** Submit order for the copies (render-state path): below 0 draws before vanilla's features. */
    public int order;
    /** 1.21.11: the camera state carries no matrices; LevelRendererMixin copies them here at the start of renderLevel. */
    public static final org.joml.Matrix4f FRAME_PROJECTION = new org.joml.Matrix4f(), FRAME_VIEW = new org.joml.Matrix4f();
//? if >=26.1 {
    public final SubmitNodeCollector collector;
    public final CameraRenderState camera;

    public RenderPass(PoseStack ps, SubmitNodeCollector collector, LevelRenderState state) {
        this.ps = ps;
        this.collector = collector;
        this.camera = state.cameraRenderState;
        this.cam = state.cameraRenderState.pos;
//? if >=26.2 {
        this.projection = state.cameraRenderState.projectionMatrix;
        this.viewRotation = state.cameraRenderState.viewRotationMatrix;
//?} else {
/*        this.projection = FRAME_PROJECTION;
        this.viewRotation = FRAME_VIEW;
*///?}
    }

    /** A pass with its own pose and camera position (Iris's shadow map): blocks only, no camera state. */
    public RenderPass(PoseStack ps, SubmitNodeCollector collector, Vec3 cam) {
        this.ps = ps;
        this.collector = collector;
        this.camera = null;
        this.cam = cam;
        this.projection = new org.joml.Matrix4f();
        this.viewRotation = new org.joml.Matrix4f();
    }

    public void flush() {
    }
//?} else {
/*    public final SubmitNodeCollector collector;
    public final CameraRenderState camera;
    private final MultiBufferSource.BufferSource buffers;
    private final Set<RenderType> used = new LinkedHashSet<>();
    // see-through things of this frame, held until the water is drawn
    private static final List<Runnable> LATER = new ArrayList<>();

    public RenderPass(PoseStack ps, MultiBufferSource.BufferSource buffers, Camera eye) {
        this.ps = ps;
        this.buffers = buffers;
        this.collector = new SubmitNodeCollector(buffers, used::add);
        this.cam = eye.getPosition();
        this.camera = new CameraRenderState(cam, new org.joml.Quaternionf(eye.rotation()));
        this.projection = new org.joml.Matrix4f();
        this.viewRotation = new org.joml.Matrix4f();
        LATER.clear();
    }

    public void after(RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
        PoseStack.Pose pose = ps.last().copy();
        LATER.add(() -> {
            SubmitNodeCollector.emit(draw, pose, buffers.getBuffer(type));
            buffers.endBatch(type);
        });
    }

    public void flush() {
        used.forEach(buffers::endBatch);
        used.clear();
    }

    public static void drawLater() {
        LATER.forEach(Runnable::run);
        LATER.clear();
    }
*///?}
}
