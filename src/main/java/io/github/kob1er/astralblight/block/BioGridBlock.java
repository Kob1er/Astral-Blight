package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.infection.InfectionManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.PaneBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Protective bio-containment grating that resists siege mobs and halts nearby blight spread. */
public class BioGridBlock extends PaneBlock {
    public BioGridBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        super.onBlockAdded(state, world, pos, oldState, notify);
        if (!oldState.isOf(this) && world instanceof ServerWorld serverWorld
                && serverWorld.getRegistryKey() == World.OVERWORLD) {
            InfectionManager.addBioGrid(serverWorld, pos);
        }
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld
                && serverWorld.getRegistryKey() == World.OVERWORLD) {
            InfectionManager.removeBioGrid(serverWorld, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
