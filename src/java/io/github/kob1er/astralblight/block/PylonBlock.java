package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Keeps the blight out while it has coal or astral crystals. */
public class PylonBlock extends Block {
    public static final BooleanProperty LIT = Properties.LIT;

    public PylonBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(LIT, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        if (!(world instanceof ServerWorld serverWorld) || serverWorld.getRegistryKey() != World.OVERWORLD) {
            player.sendMessage(Text.translatable("command.astralblight.overworld_only"), true);
            return ActionResult.CONSUME;
        }
        ItemStack held = player.getStackInHand(hand);
        boolean crystal = held.isOf(ModItems.ASTRAL_CRYSTAL);
        if (crystal || held.isIn(ItemTags.COALS)) {
            if (InfectionManager.fuelPylon(serverWorld, pos, crystal)) {
                if (!player.getAbilities().creativeMode) {
                    held.decrement(1);
                }
                world.setBlockState(pos, state.with(LIT, true));
            }
        }
        int radius = InfectionManager.pylonRadius(serverWorld, pos);
        player.sendMessage(radius == 0
                ? Text.translatable("message.astralblight.pylon_empty")
                : Text.translatable("message.astralblight.pylon_status", radius,
                        InfectionManager.pylonMinutes(serverWorld, pos)), true);
        return ActionResult.CONSUME;
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld
                && serverWorld.getRegistryKey() == World.OVERWORLD) {
            InfectionManager.removePylon(serverWorld, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
