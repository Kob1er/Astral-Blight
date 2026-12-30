package io.github.kob1er.astralblight.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** Blighted ground that breathes out spores and, rarely, something like souls. */
public class BlightSurfaceBlock extends Block {
    private static final DustParticleEffect SPORE = new DustParticleEffect(new Vector3f(0.5F, 0.08F, 0.6F), 1.6F);

    private final int rarity;

    public BlightSurfaceBlock(int rarity, Settings settings) {
        super(settings);
        this.rarity = rarity;
    }

    /** Client-side visuals only; this is not a random tick. */
    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(rarity) != 0 || !world.getBlockState(pos.up()).isAir()) {
            return;
        }
        double x = pos.getX() + random.nextDouble();
        double z = pos.getZ() + random.nextDouble();
        if (random.nextInt(8) == 0) {
            world.addParticle(ParticleTypes.SOUL, x, pos.getY() + 1.1, z, 0.0, 0.04, 0.0);
        } else {
            world.addParticle(SPORE, x, pos.getY() + 1.1 + random.nextDouble(), z, 0.0, 0.05, 0.0);
        }
    }
}
