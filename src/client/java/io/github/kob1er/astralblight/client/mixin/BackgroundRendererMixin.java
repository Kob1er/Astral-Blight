package io.github.kob1er.astralblight.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.kob1er.astralblight.client.ClientAtmosphere;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {
    @Shadow
    private static float red;
    @Shadow
    private static float green;
    @Shadow
    private static float blue;

    @Inject(method = "render", at = @At("TAIL"))
    private static void astralblight$tintFog(Camera camera, float tickDelta, ClientWorld world, int viewDistance,
                                             float skyDarkness, CallbackInfo ci) {
        if (ClientAtmosphere.intensity() <= 0.01F || camera.getSubmersionType() != CameraSubmersionType.NONE) {
            return;
        }
        Vec3d color = ClientAtmosphere.tintFog(new Vec3d(red, green, blue));
        red = (float) color.x;
        green = (float) color.y;
        blue = (float) color.z;
        RenderSystem.clearColor(red, green, blue, 0.0F);
    }

    /** Pulls a thick fog in close around the player. */
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void astralblight$thickenFog(Camera camera, BackgroundRenderer.FogType fogType,
                                                float viewDistance, boolean thickFog, float tickDelta,
                                                CallbackInfo ci) {
        float intensity = ClientAtmosphere.intensity();
        if (intensity <= 0.01F || camera.getSubmersionType() != CameraSubmersionType.NONE) {
            return;
        }
        // Darkness and blindness have their own, even shorter fog.
        if (camera.getFocusedEntity() instanceof LivingEntity living
                && (living.hasStatusEffect(StatusEffects.DARKNESS)
                || living.hasStatusEffect(StatusEffects.BLINDNESS))) {
            return;
        }
        boolean sky = fogType == BackgroundRenderer.FogType.FOG_SKY;
        RenderSystem.setShaderFogStart(MathHelper.lerp(intensity, sky ? 0.0F : viewDistance * 0.9F, sky ? 0.0F : 3.0F));
        RenderSystem.setShaderFogEnd(MathHelper.lerp(intensity, viewDistance, Math.min(viewDistance, sky ? 90.0F : 52.0F)));
    }
}
