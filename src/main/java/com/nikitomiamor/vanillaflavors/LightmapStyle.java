package com.nikitomiamor.vanillaflavors;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Lightmap style as in Better Than Adventure: Grayscale (Beta, the pack's lightmap.fsh)
 * or Colorized (the game's modern lightmap.fsh). The colorized pipeline is compiled the first time
 * it is used, so switching needs no resource reload (betaLighting config or the F7 key).
 */
public final class LightmapStyle {
    /** Shader of the colorized pipeline: an empty file in the mod that ShaderManagerMixin swaps for the game's. */
    public static final Identifier COLORIZED_SHADER = Identifier.fromNamespaceAndPath("vanilla_flavors", "core/lightmap_colorized");
    public static final Identifier COLORIZED_SHADER_FILE = Identifier.fromNamespaceAndPath("vanilla_flavors", "shaders/core/lightmap_colorized.fsh");
    public static final Identifier VANILLA_SHADER_FILE = Identifier.withDefaultNamespace("shaders/core/lightmap.fsh");

    /** A copy of the game's LIGHTMAP pipeline with the modern shader (same snippet, so it gets the Globals bind group too). */
    public static final RenderPipeline COLORIZED_PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        .withLocation(Identifier.fromNamespaceAndPath("vanilla_flavors", "pipeline/lightmap_colorized"))
        .withVertexShader("core/screentriangle")
        .withFragmentShader(COLORIZED_SHADER)
        .withBindGroupLayout(BindGroupLayouts.LIGHTMAP_INFO)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .build();

    private LightmapStyle() {}

    public static void cycle(Minecraft minecraft) {
        VanillaFlavorsConfig config = VanillaFlavorsConfig.get();
        config.betaLighting = !config.betaLighting;
        VanillaFlavorsConfig.save();
        if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(Component.translatable("vanilla_flavors.lightmap.changed",
                Component.translatable(config.betaLighting ? "vanilla_flavors.lightmap.gray" : "vanilla_flavors.lightmap.colorized")));
        }
    }
}
