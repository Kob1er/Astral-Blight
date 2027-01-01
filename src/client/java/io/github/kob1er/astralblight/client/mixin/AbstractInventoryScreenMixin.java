package io.github.kob1er.astralblight.client.mixin;

import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;

/** Effects given without an icon stay out of the inventory list too. */
@Mixin(AbstractInventoryScreen.class)
public abstract class AbstractInventoryScreenMixin {
    @Redirect(method = "drawStatusEffects", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getStatusEffects()Ljava/util/Collection;"))
    private Collection<StatusEffectInstance> astralblight$hideQuietEffects(ClientPlayerEntity player) {
        return player.getStatusEffects().stream().filter(StatusEffectInstance::shouldShowIcon).toList();
    }
}
