package io.github.profetgit.letitsnow.fx;

//? if >=26.4 {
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
//?} else if >=26.1 {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.profetgit.letitsnow.LetItSnow;
import net.minecraft.client.renderer.oit.OitPipelineSet;

// The "improved transparency" variants of one of our own pipelines. A render type without them makes the game throw
// ("does not have OIT pipelines set up") on the first frame it draws while that video setting is on.
public final class Oit {
    private Oit() {}

    // @param base the pipeline's settings WITHOUT a colour target: snippets merge "first one set wins", so a blend in
// the base clashes with the variants' own targets ("Blend functions must currently be the same")
// @param additive glow that adds light (lightning blend)
// @return null when the game refuses them; the render type then works with the setting off, as before
    public static OitPipelineSet of(String name, RenderPipeline.Snippet base, boolean additive) {
        try {
            RenderPipeline.Builder builder = RenderPipeline.builder(base);
            if (additive) builder.withShaderDefine("OIT_ADDITIVE");
            return OitPipelineSet.builder("let_it_snow_" + name, builder).build();
        } catch (RuntimeException e) {
            LetItSnow.LOG.warn("Let it snow: no improved-transparency pipelines for {} ({})", name, e.toString());
            return null;
        }
    }
}
*///?}
