package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.infection.MeteorShower;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.player.CoreHint;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.player.Titles;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Raises infection on purpose. Drunk at the Mother Core with 100% infection,
 * it makes the player a Carrier. This is the only way onto that path.
 */
public class IchorConcentrateItem extends Item {
    private static final int BOOST = 20;
    private static final int CORE_REACH = 8;

    public IchorConcentrateItem(Settings settings) {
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

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!(user instanceof ServerPlayerEntity player) || !(world instanceof ServerWorld serverWorld)) {
            return stack;
        }
        if (PlayerInfection.isCarrier(player)) {
            player.sendMessage(Text.translatable("message.astralblight.already_carrier"), true);
            return stack;
        }
        if (PlayerInfection.isCleaner(player)) {
            player.sendMessage(Text.translatable("message.astralblight.vaccinated"), false);
            return stack;
        }
        boolean atCore = nearMotherCore(serverWorld, player.getBlockPos());
        if (atCore && PlayerInfection.get(player) >= PlayerInfection.MAX) {
            ascend(serverWorld, player);
        } else {
            PlayerInfection.add(player, BOOST);
            if (!atCore && PlayerInfection.get(player) >= PlayerInfection.MAX) {
                CoreHint.send(player);
            }
            if (atCore) {
                player.sendMessage(Text.translatable("message.astralblight.core_waits"), true);
            }
        }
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

    private static boolean nearMotherCore(ServerWorld world, BlockPos center) {
        for (BlockPos pos : BlockPos.iterate(center.add(-CORE_REACH, -CORE_REACH, -CORE_REACH),
                center.add(CORE_REACH, CORE_REACH, CORE_REACH))) {
            if (world.getBlockState(pos).isOf(ModBlocks.MOTHER_CORE)) {
                return true;
            }
        }
        return false;
    }

    private static void ascend(ServerWorld world, ServerPlayerEntity player) {
        PlayerInfection.makeCarrier(player);
        Titles.show(player,
                Text.translatable("title.astralblight.carrier").formatted(Formatting.DARK_PURPLE),
                Text.translatable("title.astralblight.carrier.sub").formatted(Formatting.GRAY));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 160, 0, false, false, false));
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getBodyY(0.5), player.getZ(),
                200, 0.6, 1.0, 0.6, 0.2);
        world.playSound(null, player.getBlockPos(), ModSounds.HIVE_AWAKEN, SoundCategory.PLAYERS, 3.0F, 0.6F);
        world.getServer().getPlayerManager().broadcast(
                Text.translatable("message.astralblight.ascended", player.getDisplayName()), false);
        // The sky only falls for the first Carrier of the world.
        if (!InfectionState.get(world.getServer().getOverworld()).showerDone()) {
            MeteorShower.start(world.getServer().getOverworld());
        }
    }
}
