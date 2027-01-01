package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.infection.OrbitalSiegeManager;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Cleaner Finale multi-block centerpiece.
 * Surround with 4 Cleansing Pylons 3 blocks away in N/S/E/W directions, then right-click with an Astral Crystal
 * to start the 3-minute siege and call down the orbital strike on the Mother Core!
 */
public class OrbitalBeaconBlock extends Block {
    public static final BooleanProperty LIT = Properties.LIT;

    public OrbitalBeaconBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(LIT, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    public static boolean hasStructure(World world, BlockPos pos) {
        return world.getBlockState(pos.north(3)).isOf(ModBlocks.PYLON)
                && world.getBlockState(pos.south(3)).isOf(ModBlocks.PYLON)
                && world.getBlockState(pos.east(3)).isOf(ModBlocks.PYLON)
                && world.getBlockState(pos.west(3)).isOf(ModBlocks.PYLON);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.SUCCESS;
        }
        if (serverWorld.getRegistryKey() != World.OVERWORLD) {
            serverPlayer.sendMessage(Text.translatable("command.astralblight.overworld_only"), true);
            return ActionResult.CONSUME;
        }
        if (OrbitalSiegeManager.isActive()) {
            serverPlayer.sendMessage(Text.translatable("message.astralblight.beacon_active").formatted(Formatting.AQUA), true);
            return ActionResult.CONSUME;
        }
        if (!hasStructure(serverWorld, pos)) {
            serverPlayer.sendMessage(Text.translatable("message.astralblight.beacon_structure")
                    .formatted(Formatting.YELLOW), false);
            return ActionResult.CONSUME;
        }
        ItemStack held = player.getStackInHand(hand);
        if (!held.isOf(ModItems.ASTRAL_CRYSTAL)) {
            serverPlayer.sendMessage(Text.translatable("message.astralblight.beacon_need_crystal")
                    .formatted(Formatting.AQUA), true);
            return ActionResult.CONSUME;
        }
        if (!serverPlayer.getAbilities().creativeMode) {
            held.decrement(1);
        }
        serverWorld.setBlockState(pos, state.with(LIT, true));
        OrbitalSiegeManager.start(serverWorld, pos, serverPlayer);
        return ActionResult.CONSUME;
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld) {
            OrbitalSiegeManager.onBeaconBroken(serverWorld, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
