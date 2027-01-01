package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Toxic, viscous biomass fluid that slows, poisons and infects non-swarm creatures. */
public class IchorFluidBlock extends FluidBlock {
    public IchorFluidBlock(FlowableFluid fluid, Settings settings) {
        super(fluid, settings);
    }

    @Override
    public void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        super.onEntityCollision(state, world, pos, entity);
        if (!(entity instanceof LivingEntity living) || entity.isSpectator()) {
            return;
        }
        if (living instanceof BlightCreature || living instanceof InfectedAnimal) {
            return;
        }
        if (entity instanceof PlayerEntity player && player.getAbilities().creativeMode) {
            return;
        }
        if (!(entity instanceof PlayerEntity)) {
            entity.slowMovement(state, new Vec3d(0.55, 0.7, 0.55));
        }
        if (world.isClient) {
            return;
        }
        if (living instanceof ServerPlayerEntity player && PlayerInfection.isCarrier(player)) {
            if (world.getTime() % 30 == 0) {
                player.heal(1.0F);
            }
            return;
        }
        living.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2, true, false, true));
        living.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 100, 1, true, true, true));
        if (!living.hasStatusEffect(StatusEffects.POISON)) {
            living.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0, true, false, true));
        }
        if (world.getTime() % 20 == 0) {
            living.damage(world.getDamageSources().magic(), 1.0F);
        }
    }
}
