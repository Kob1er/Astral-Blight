package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** Bursts into a choking spore cloud when broken without silk touch or fire. */
public class SporeGrowthBlock extends BlightPlantBlock {
    private static final int CLOUD_TICKS = 160;
    private static final DustParticleEffect CLOUD = new DustParticleEffect(new Vector3f(0.42F, 0.06F, 0.52F), 3.0F);

    public SporeGrowthBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(3) == 0) {
            world.addParticle(CLOUD,
                    pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 0.6 + random.nextDouble() * 0.6,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    0.0, 0.03, 0.0);
        }
    }

    @Override
    public void onStacksDropped(BlockState state, ServerWorld world, BlockPos pos, ItemStack tool,
                                boolean dropExperience) {
        super.onStacksDropped(state, world, pos, tool, dropExperience);
        if (EnchantmentHelper.getLevel(Enchantments.SILK_TOUCH, tool) > 0
                || EnchantmentHelper.getLevel(Enchantments.FIRE_ASPECT, tool) > 0) {
            return;
        }
        AreaEffectCloudEntity cloud = new AreaEffectCloudEntity(world,
                pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5);
        cloud.setRadius(3.5F);
        cloud.setDuration(CLOUD_TICKS);
        cloud.setWaitTime(5);
        cloud.setRadiusGrowth(-cloud.getRadius() / (CLOUD_TICKS * 2));
        cloud.setParticleType(CLOUD);
        cloud.addEffect(new StatusEffectInstance(ModEffects.INFECTION, 200, 0));
        cloud.addEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 100, 0, false, false, false));
        cloud.addEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 140, 0));
        world.spawnEntity(cloud);
        world.spawnParticles(CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                160, 1.8, 1.2, 1.8, 0.05);
        world.playSound(null, pos, ModSounds.SCOUT_SPIT, SoundCategory.BLOCKS, 1.5F, 0.5F);
    }
}
