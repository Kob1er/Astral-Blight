package io.github.kob1er.astralblight.fluid;

import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModFluids;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Item;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.joml.Vector3f;

import java.util.Optional;

/** Thick, toxic alien ichor that replaces water in blighted terrain. */
public abstract class IchorFluid extends FlowableFluid {
    private static final DustParticleEffect VAPOR = new DustParticleEffect(new Vector3f(0.62F, 0.08F, 0.72F), 1.3F);

    @Override
    public Fluid getFlowing() {
        return ModFluids.FLOWING_ICHOR;
    }

    @Override
    public Fluid getStill() {
        return ModFluids.STILL_ICHOR;
    }

    @Override
    public boolean matchesType(Fluid fluid) {
        return fluid == getStill() || fluid == getFlowing();
    }

    @Override
    protected boolean isInfinite(World world) {
        return false;
    }

    @Override
    protected void beforeBreakingBlock(WorldAccess world, BlockPos pos, BlockState state) {
        BlockEntity entity = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
        Block.dropStacks(state, world, pos, entity);
    }

    @Override
    protected int getFlowSpeed(WorldView world) {
        return 2;
    }

    @Override
    protected int getLevelDecreasePerBlock(WorldView world) {
        return 2;
    }

    @Override
    public Item getBucketItem() {
        return ModItems.ICHOR_BUCKET;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockView world, BlockPos pos, Fluid fluid, Direction direction) {
        return false;
    }

    @Override
    public int getTickRate(WorldView world) {
        return 15;
    }

    @Override
    protected float getBlastResistance() {
        return 100.0F;
    }

    @Override
    protected BlockState toBlockState(FluidState state) {
        return ModBlocks.ICHOR.getDefaultState().with(Properties.LEVEL_15, getBlockStateLevel(state));
    }

    @Override
    public Optional<SoundEvent> getBucketFillSound() {
        return Optional.of(SoundEvents.ITEM_BUCKET_FILL_LAVA);
    }

    @Override
    protected void randomDisplayTick(World world, BlockPos pos, FluidState state, Random random) {
        if (random.nextInt(18) != 0 || !world.getBlockState(pos.up()).isAir()) {
            return;
        }
        double x = pos.getX() + random.nextDouble();
        double y = pos.getY() + state.getHeight(world, pos) + 0.05;
        double z = pos.getZ() + random.nextDouble();
        if (random.nextInt(4) == 0) {
            world.addParticle(ParticleTypes.WITCH, x, y, z, 0.0, 0.04, 0.0);
        } else {
            world.addParticle(VAPOR, x, y, z, 0.0, 0.03, 0.0);
        }
    }

    public static final class Flowing extends IchorFluid {
        @Override
        protected void appendProperties(StateManager.Builder<Fluid, FluidState> builder) {
            super.appendProperties(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getLevel(FluidState state) {
            return state.get(LEVEL);
        }

        @Override
        public boolean isStill(FluidState state) {
            return false;
        }
    }

    public static final class Still extends IchorFluid {
        @Override
        public int getLevel(FluidState state) {
            return 8;
        }

        @Override
        public boolean isStill(FluidState state) {
            return true;
        }
    }
}
