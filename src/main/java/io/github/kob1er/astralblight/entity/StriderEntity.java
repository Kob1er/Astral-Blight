package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.infection.BarrierPylonManager;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.PounceAtTargetGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Fast hunter that leaps and blinks through the blight. */
public class StriderEntity extends BlightMobEntity {
    private int blinkCooldown = 80;

    public StriderEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void initGoals() {
        super.initGoals();
        goalSelector.add(2, new PounceAtTargetGoal(this, 0.5F));
        goalSelector.add(3, new MeleeAttackGoal(this, 1.2, true));
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (blinkCooldown > 0) {
            blinkCooldown--;
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !(getWorld() instanceof ServerWorld world)
                || world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        double distance = squaredDistanceTo(target);
        if (distance < 36.0 || distance > 576.0 || InfectionManager.intensity(
                InfectionState.get(world), target.getX(), target.getZ()) < 0.7F) {
            return;
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            double x = target.getX() + random.nextBetween(-3, 3);
            double y = target.getY();
            double z = target.getZ() + random.nextBetween(-3, 3);
            if (world.getBlockState(BlockPos.ofFloored(x, y - 0.5, z)).isAir()
                    || !world.isSpaceEmpty(this, getBoundingBox().offset(x - getX(), y - getY(), z - getZ()))
                    || BarrierPylonManager.isProtected(world, x, y + 0.5, z)) {
                continue;
            }
            world.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getBodyY(0.5), getZ(),
                    40, 0.3, 0.7, 0.3, 0.05);
            requestTeleport(x, y, z);
            world.spawnParticles(ParticleTypes.REVERSE_PORTAL, x, y + 0.8, z, 40, 0.3, 0.7, 0.3, 0.05);
            playSound(ModSounds.STRIDER_TELEPORT, 1.5F, 1.0F);
            blinkCooldown = 140;
            return;
        }
        blinkCooldown = 40;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.STRIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.STRIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.STRIDER_DEATH;
    }
}
