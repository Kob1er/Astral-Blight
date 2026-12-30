package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.registry.ModBlockTags;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;

/** Fills a glass bottle with a sample of a blighted block. */
public class SamplerItem extends Item {
    public SamplerItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        PlayerEntity player = context.getPlayer();
        World world = context.getWorld();
        if (player == null || !world.getBlockState(context.getBlockPos()).isIn(ModBlockTags.SAMPLEABLE)) {
            return ActionResult.PASS;
        }
        if (!world.isClient) {
            if (!player.getAbilities().creativeMode && Inventories.remove(player.getInventory(),
                    stack -> stack.isOf(Items.GLASS_BOTTLE), 1, false) == 0) {
                player.sendMessage(Text.translatable("message.astralblight.need_bottle"), true);
                return ActionResult.FAIL;
            }
            player.getInventory().offerOrDrop(new ItemStack(ModItems.BLIGHT_SAMPLE));
            context.getStack().damage(1, player, user -> user.sendToolBreakStatus(context.getHand()));
            player.getItemCooldownManager().set(this, 20);
            world.playSound(null, context.getBlockPos(), SoundEvents.ITEM_BOTTLE_FILL,
                    SoundCategory.PLAYERS, 1.0F, 1.0F);
        }
        return ActionResult.success(world.isClient);
    }
}
