package com.nikitomiamor.vanillaflavors.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.nikitomiamor.vanillaflavors.ClassicSky;
import com.nikitomiamor.vanillaflavors.VanillaFlavorsConfig;
import com.nikitomiamor.vanillaflavors.client.BetaSky;
import com.nikitomiamor.vanillaflavors.client.LowerSky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sky history options. The lower half uses the formula from 1.2.5 (RenderGlobal.renderSky): deep blue
 * (r * 0.2 + 0.04, g * 0.2 + 0.04, b * 0.6 + 0.1) at horizon height, drawn after the sun, moon and stars so it hides them.
 * 26.4 hides the sun, moon and stars below the horizon by itself, with the fog color (renderSkyOccluder),
 * so that option only decides whether the game is allowed to do it.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void vanillaFlavors$classicSky(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        VanillaFlavorsConfig config = VanillaFlavorsConfig.get();
        if (config.skyColorStyle == ClassicSky.ColorStyle.BETA && state.skybox == DimensionType.Skybox.OVERWORLD) {
            state.skyColor = BetaSky.apply(level, camera.blockPosition(), state.skyColor);
        } else {
            state.skyColor = config.skyColorStyle.apply(state.skyColor);
        }
        if (!config.sunriseGlow) state.sunriseAndSunsetColor = new Vector4f(0.0F);

        // the same horizon the game used until 26.3: y 63, or the bottom of the world in superflat
        double horizon = ((ClientLevelDataAccessor) level.getLevelData()).vanillaFlavors$isFlat() ? level.getMinY() : 63.0;
        double aboveHorizon = camera.position().y - horizon;
        ClassicSky.drawLowerSky = aboveHorizon >= 0.0 && config.deepBlueLowerSky;
        // only the normal horizon occluder: the game also uses it, with other angles, underwater and below the world
        boolean horizonOccluder = state.occluderStartAngle == -1.0F;
        ClassicSky.hideOccluder = aboveHorizon >= 0.0 && horizonOccluder && (config.deepBlueLowerSky || !config.lowerSkyHidesCelestials);
        if (!ClassicSky.drawLowerSky) return;
        ClassicSky.lowerSkyOffset = (float) -aboveHorizon;
        Vector3fc sky = state.skyColor;
        ClassicSky.LOWER_SKY_COLOR.set(sky.x() * 0.2F + 0.04F, sky.y() * 0.2F + 0.04F, sky.z() * 0.6F + 0.1F, 1.0F);
        LowerSky.prepare();
    }

    /** There was no sun or moon before Indev 20100211-2327. */
    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void vanillaFlavors$noSun(RenderPass renderPass, float rainBrightness, PoseStack poseStack, CallbackInfo ci) {
        if (vanillaFlavors$hideCelestials()) ci.cancel();
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void vanillaFlavors$noMoon(RenderPass renderPass, MoonPhase moonPhase, float rainBrightness, PoseStack poseStack, CallbackInfo ci) {
        if (vanillaFlavors$hideCelestials()) ci.cancel();
    }

    @Unique
    private static boolean vanillaFlavors$hideCelestials() {
        return !VanillaFlavorsConfig.get().sunAndMoon;
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void vanillaFlavors$lowerSky(RenderPass renderPass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
                                         MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci) {
        if (ClassicSky.drawLowerSky) LowerSky.render(renderPass, ClassicSky.lowerSkyOffset, ClassicSky.LOWER_SKY_COLOR);
    }

    @Inject(method = "renderSkyOccluder", at = @At("HEAD"), cancellable = true)
    private void vanillaFlavors$noOccluder(RenderPass renderPass, Vector4f fogColor, CallbackInfo ci) {
        if (ClassicSky.hideOccluder) ci.cancel();
    }
}
