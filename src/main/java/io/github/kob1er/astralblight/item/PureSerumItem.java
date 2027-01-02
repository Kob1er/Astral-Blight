package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.entity.InfectedAnimals;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

/** Cures completely, even a Carrier. Drink it, or use it on another player. */
public class PureSerumItem extends Item {
    public PureSerumItem(Settings settings) {
        super(settings);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.DRINK;
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return 40;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!(user instanceof ServerPlayerEntity player)) {
            return stack;
        }
        cure(player);
        if (player.getAbilities().creativeMode) {
            return stack;
        }
        stack.decrement(1);
        return stack.isEmpty() ? new ItemStack(Items.GLASS_BOTTLE) : stack;
    }

    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (entity instanceof PlayerEntity) {
            if (entity instanceof ServerPlayerEntity patient) {
                cure(patient);
                if (!user.getAbilities().creativeMode) {
                    user.getStackInHand(hand).decrement(1);
                }
            }
            return ActionResult.success(user.getWorld().isClient);
        }
        if (entity instanceof InfectedAnimal && entity instanceof MobEntity mob) {
            if (user.getWorld() instanceof ServerWorld serverWorld && InfectedAnimals.cureEntity(serverWorld, mob)) {
                if (!user.getAbilities().creativeMode) {
                    user.getStackInHand(hand).decrement(1);
                    user.getInventory().offerOrDrop(new ItemStack(Items.GLASS_BOTTLE));
                }
            }
            return ActionResult.success(user.getWorld().isClient);
        }
        return ActionResult.PASS;
    }

    private static void cure(ServerPlayerEntity player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack worn = player.getEquippedStack(slot);
            if (worn.isOf(ModItems.CHITIN_HELMET) || worn.isOf(ModItems.CHITIN_CHESTPLATE)
                    || worn.isOf(ModItems.CHITIN_LEGGINGS) || worn.isOf(ModItems.CHITIN_BOOTS)) {
                player.equipStack(slot, ItemStack.EMPTY);
            }
        }
        player.removeStatusEffect(ModEffects.INFECTION);
        PlayerInfection.set(player, 0);
        player.getServerWorld().spawnParticles(ParticleTypes.END_ROD,
                player.getX(), player.getBodyY(0.5), player.getZ(), 60, 0.4, 0.8, 0.4, 0.05);
        player.sendMessage(Text.translatable("message.astralblight.cured"), false);
    }
}
