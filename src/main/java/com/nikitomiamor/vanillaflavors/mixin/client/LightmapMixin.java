package com.nikitomiamor.vanillaflavors.mixin.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.nikitomiamor.vanillaflavors.VanillaFlavorsConfig;
import com.nikitomiamor.vanillaflavors.LightmapStyle;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Picks the lightmap on every update (every tick): the pack's grayscale or the game's colorized. */
@Mixin(Lightmap.class)
public abstract class LightmapMixin {
    @Redirect(method = "render", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Lnet/minecraft/client/renderer/pipeline/RenderPipelines;LIGHTMAP:Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private RenderPipeline vanillaFlavors$pickLightmap() {
        return VanillaFlavorsConfig.get().betaLighting ? RenderPipelines.LIGHTMAP : LightmapStyle.COLORIZED_PIPELINE;
    }
}
