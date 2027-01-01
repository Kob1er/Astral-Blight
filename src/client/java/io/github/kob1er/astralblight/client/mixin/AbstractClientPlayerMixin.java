package io.github.kob1er.astralblight.client.mixin;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.client.ClientCarriers;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Carrier's own body changes: it replaces the skin, arms in first person included. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerMixin {
    private static final Identifier ASTRALBLIGHT$BODY =
            AstralBlight.id("textures/entity/carrier_body.png");

    @Inject(method = "getSkinTexture", at = @At("HEAD"), cancellable = true)
    private void astralblight$carrierSkin(CallbackInfoReturnable<Identifier> cir) {
        if (ClientCarriers.showsCarrierForm(((Entity) (Object) this).getUuid())) {
            cir.setReturnValue(ASTRALBLIGHT$BODY);
        }
    }
}
