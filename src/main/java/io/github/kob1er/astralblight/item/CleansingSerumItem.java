package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

/** Lowers infection by 30% and stops the infection effect. */
public class CleansingSerumItem extends Item {
    private static final int CLEANSE = 30;

    public CleansingSerumItem(Settings settings) {
        super(settings);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.DRINK;
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return 32;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    /** Treat another player. */
    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (!(entity instanceof PlayerEntity)) {
            return ActionResult.PASS;
        }
        if (entity instanceof ServerPlayerEntity patient) {
            if (PlayerInfection.isCarrier(patient)) {
                user.sendMessage(Text.translatable("message.astralblight.serum_useless"), true);
                return ActionResult.CONSUME;
            }
            patient.removeStatusEffect(ModEffects.INFECTION);
            PlayerInfection.add(patient, -CLEANSE);
            if (!user.getAbilities().creativeMode) {
                user.getStackInHand(hand).decrement(1);
                user.getInventory().offerOrDrop(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        return ActionResult.success(user.getWorld().isClient);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!(user instanceof ServerPlayerEntity player)) {
            return stack;
        }
        if (PlayerInfection.isCarrier(player)) {
            player.sendMessage(Text.translatable("message.astralblight.serum_useless"), true);
            return stack;
        }
        player.removeStatusEffect(ModEffects.INFECTION);
        PlayerInfection.add(player, -CLEANSE);
        if (player.getAbilities().creativeMode) {
            return stack;
        }
        stack.decrement(1);
        if (stack.isEmpty()) {
            return new ItemStack(Items.GLASS_BOTTLE);
        }
        player.getInventory().offerOrDrop(new ItemStack(Items.GLASS_BOTTLE));
        return stack;
    }
}
