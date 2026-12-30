package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.ProjectileAttackGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.World;

/** Keeps its distance and lobs acid that leaves puddles. */
public class SpitterEntity extends BlightMobEntity implements RangedAttackMob {
    public SpitterEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.22)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void initGoals() {
        super.initGoals();
        goalSelector.add(2, new FleeEntityGoal<>(this, PlayerEntity.class, 5.0F, 1.0, 1.2));
        goalSelector.add(3, new ProjectileAttackGoal(this, 1.0, 50, 16.0F));
    }

    @Override
    public void attack(LivingEntity target, float pullProgress) {
        AcidBlobEntity blob = new AcidBlobEntity(getWorld(), this);
        double x = target.getX() - getX();
        double y = target.getBodyY(0.33) - blob.getY();
        double z = target.getZ() - getZ();
        blob.setVelocity(x, y + Math.hypot(x, z) * 0.2, z, 1.1F, 4.0F);
        getWorld().spawnEntity(blob);
        playAttackAnimation();
        playSound(ModSounds.SCOUT_SPIT, 1.5F, 0.5F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SPITTER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPITTER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPITTER_DEATH;
    }
}
