package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.infection.HiveManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The top of a hive spire. Breaking it stops that spire from sending waves. */
public class SpireCoreBlock extends Block {
    public SpireCoreBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld) {
            HiveManager.removeSpire(serverWorld, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
