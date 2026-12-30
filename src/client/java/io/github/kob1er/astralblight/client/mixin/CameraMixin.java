package io.github.kob1er.astralblight.client.mixin;

import io.github.kob1er.astralblight.client.ImpactEffects;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"))
    private void astralblight$shake(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                    boolean inverseView, float tickDelta, CallbackInfo ci) {
        float yawShake = ImpactEffects.shake(tickDelta, 0.0F);
        float pitchShake = ImpactEffects.shake(tickDelta, 1.9F);
        if (yawShake != 0.0F || pitchShake != 0.0F) {
            setRotation(getYaw() + yawShake, getPitch() + pitchShake);
        }
    }
}
