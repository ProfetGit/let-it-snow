package io.github.profetgit.letitsnow.fx;

//? if >=26.1 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import io.github.profetgit.letitsnow.LetItSnow;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The "improved transparency" variants of one of our own pipelines. A render type without them is not drawn right
 * while that video setting is on.
 */
public final class Oit {
    private Oit() {}

    /**
     * @param base the pipeline's settings WITHOUT a colour target: snippets merge "first one set wins", so a blend in
     *     the base clashes with the variants' own targets
     * @param plain the pipeline used while the setting is off
     * @param additive glow that adds light (lightning blend)
     */
    public static Function<OitStage, RenderPipeline> of(String name, RenderPipeline.Snippet base, RenderPipeline plain, boolean additive) {
        Map<OitStage, RenderPipeline> variants = new EnumMap<>(OitStage.class);
        for (OitStage stage : OitStage.values()) {
            RenderPipeline.Builder builder = RenderPipeline.builder(base);
            if (additive) builder.withShaderDefine("OIT_ADDITIVE");
            builder.withSnippet(switch (stage) {
                case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
            });
            variants.put(stage, builder.withLocation(Identifier.fromNamespaceAndPath(LetItSnow.ID,
                "pipeline/oit_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + name)).build());
        }
        return stage -> stage == null ? plain : variants.get(stage);
    }
}
//?}
