package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

/** Food from the blight: safe for carriers (50% and up), infects everyone else. */
public class BlightFoodItem extends Item {
    private final int infectionTicks;

    public BlightFoodItem(int infectionTicks, Settings settings) {
        super(settings);
        this.infectionTicks = infectionTicks;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        ItemStack result = super.finishUsing(stack, world, user);
        if (user instanceof ServerPlayerEntity player && PlayerInfection.get(player) < 50) {
            player.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, infectionTicks, 0));
        }
        return result;
    }
}
