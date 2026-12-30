package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModBlockTags;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

/** Siege beast that tears through wood, glass and fences to reach its prey. */
public class ReaperEntity extends BlightMobEntity {
    private int breakCooldown;

    public ReaperEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 20;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 50.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.6)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0);
    }

    @Override
    protected boolean needsSight() {
        return false;
    }

    @Override
    protected void initGoals() {
        super.initGoals();
        goalSelector.add(2, new MeleeAttackGoal(this, 1.1, true));
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (breakCooldown > 0) {
            breakCooldown--;
            return;
        }
        breakCooldown = 15;
        LivingEntity target = getTarget();
        if (target == null || !(getWorld() instanceof ServerWorld world)
                || !world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            return;
        }
        double toX = target.getX() - getX();
        double toZ = target.getZ() - getZ();
        double length = Math.hypot(toX, toZ);
        if (length < 0.5) {
            return;
        }
        if (getNavigation().isIdle()) {
            getMoveControl().moveTo(target.getX(), target.getY(), target.getZ(), 1.0);
        }
        if (breakAhead(world, toX / length, toZ / length)) {
            playAttackAnimation();
            playSound(ModSounds.REAPER_STEP, 1.5F, 0.6F);
        }
    }

    /** Breaks one weak block in front. It drops as an item, so the player can rebuild. */
    private boolean breakAhead(ServerWorld world, double forwardX, double forwardZ) {
        for (double reach = 0.9; reach <= 1.7; reach += 0.7) {
            for (int height = 0; height <= 2; height++) {
                for (int side = -1; side <= 1; side++) {
                    BlockPos pos = BlockPos.ofFloored(
                            getX() + forwardX * reach - forwardZ * side * 0.6,
                            getY() + height + 0.1,
                            getZ() + forwardZ * reach + forwardX * side * 0.6);
                    if (world.getBlockState(pos).isIn(ModBlockTags.REAPER_BREAKS)) {
                        world.breakBlock(pos, true, this);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.REAPER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.REAPER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.REAPER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.REAPER_STEP, 0.4F, 0.8F);
    }
}
