package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.player.CleanerOath;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Turns a blight sample and an astral crystal into cleansing serum. */
public class AnalyzerBlock extends Block {
    private static final int COOLDOWN = 100;

    public AnalyzerBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        ItemStack held = player.getStackInHand(hand);
        // A finished serum put back into the analyzer becomes the Cleaner's vaccine.
        if (held.isOf(ModItems.CLEANSING_SERUM)) {
            if (player instanceof ServerPlayerEntity cleaner) {
                CleanerOath.swear(cleaner, held);
            }
            return ActionResult.success(world.isClient);
        }
        boolean sample = held.isOf(ModItems.BLIGHT_SAMPLE);
        if (!sample && !held.isEmpty()) {
            return ActionResult.PASS;
        }
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        if (!sample) {
            player.sendMessage(Text.translatable("message.astralblight.analyzer_hint"), true);
        } else if (!player.getItemCooldownManager().isCoolingDown(ModItems.BLIGHT_SAMPLE)) {
            boolean creative = player.getAbilities().creativeMode;
            if (!creative && Inventories.remove(player.getInventory(),
                    stack -> stack.isOf(ModItems.ASTRAL_CRYSTAL), 1, false) == 0) {
                player.sendMessage(Text.translatable("message.astralblight.need_crystal"), true);
                return ActionResult.CONSUME;
            }
            if (!creative) {
                held.decrement(1);
            }
            player.getInventory().offerOrDrop(new ItemStack(ModItems.CLEANSING_SERUM));
            // The first analysis also yields the drawing needed for weapons.
            if (player.getInventory().count(ModItems.BLUEPRINT) == 0) {
                player.getInventory().offerOrDrop(new ItemStack(ModItems.BLUEPRINT));
                player.sendMessage(Text.translatable("message.astralblight.blueprint"), false);
            }
            player.getItemCooldownManager().set(ModItems.BLIGHT_SAMPLE, COOLDOWN);
            world.playSound(null, pos, SoundEvents.BLOCK_BREWING_STAND_BREW, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        return ActionResult.CONSUME;
    }
}
