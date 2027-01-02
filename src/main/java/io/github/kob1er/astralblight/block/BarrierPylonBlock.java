package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.infection.BarrierPylonManager;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Emits a golden repelling field that keeps infected monsters, untamed infected animals and acid blobs out. */
public class BarrierPylonBlock extends Block {
    public static final BooleanProperty LIT = Properties.LIT;

    public BarrierPylonBlock(Settings settings) {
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
        if (!(world instanceof ServerWorld serverWorld)) {
            return ActionResult.CONSUME;
        }
        ItemStack held = player.getStackInHand(hand);
        boolean crystal = held.isOf(ModItems.ASTRAL_CRYSTAL);
        boolean fueledNow = false;
        if (crystal || held.isIn(ItemTags.COALS)) {
            if (BarrierPylonManager.fuel(serverWorld, pos, crystal)) {
                if (!player.getAbilities().creativeMode) {
                    held.decrement(1);
                }
                world.setBlockState(pos, state.with(LIT, true));
                fueledNow = true;
                serverWorld.playSound(null, pos, ModSounds.OATH, SoundCategory.BLOCKS, 1.0F, 1.45F);
            }
        }
        int radius = BarrierPylonManager.radius(serverWorld, pos);
        if (radius > 0) {
            AbilityVfx.broadcast(serverWorld, AbilityVfx.BARRIER_DOME, fueledNow ? 50 : 35,
                    Vec3d.ofCenter(pos), Vec3d.ZERO, (float) radius);
            player.sendMessage(Text.translatable("message.astralblight.barrier_status", radius,
                    BarrierPylonManager.minutes(serverWorld, pos)), true);
        } else {
            player.sendMessage(Text.translatable("message.astralblight.barrier_empty"), true);
        }
        return ActionResult.CONSUME;
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld) {
            BarrierPylonManager.remove(serverWorld, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
