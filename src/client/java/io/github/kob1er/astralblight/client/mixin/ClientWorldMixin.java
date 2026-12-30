package io.github.kob1er.astralblight.client.mixin;

import io.github.kob1er.astralblight.client.ClientAtmosphere;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void astralblight$tintSky(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        if (ClientAtmosphere.intensity() > 0.01F) {
            cir.setReturnValue(ClientAtmosphere.tintSky(cir.getReturnValue()));
        }
    }

    @Inject(method = "getCloudsColor", at = @At("RETURN"), cancellable = true)
    private void astralblight$tintClouds(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        if (ClientAtmosphere.intensity() > 0.01F) {
            cir.setReturnValue(ClientAtmosphere.tintSky(cir.getReturnValue()));
        }
    }

    /** Dims daylight inside the blight. */
    @Inject(method = "getSkyBrightness", at = @At("RETURN"), cancellable = true)
    private void astralblight$dim(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (ClientAtmosphere.intensity() > 0.01F) {
            cir.setReturnValue(cir.getReturnValueF() * (1.0F - 0.6F * ClientAtmosphere.intensity()));
        }
    }
}
