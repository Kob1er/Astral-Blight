package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.PounceAtTargetGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/** A fast spider-like scout that bites and spits spores. */
public class SporeScoutEntity extends HostileEntity implements GeoEntity, BlightCreature {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("bite");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int spitCooldown = 60;
    /** Set for scouts summoned by a Carrier. */
    private UUID owner;
    private UUID commanded;
    private int lifetime;

    public SporeScoutEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 5;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.33)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new PounceAtTargetGoal(this, 0.45F));
        goalSelector.add(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 24.0F));
        targetSelector.add(1, new RevengeGoal(this, BlightCreature.class));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PassiveEntity.class, true));
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        if (owner != null && (commanded == null || !target.getUuid().equals(commanded))) {
            return false;
        }
        return !(target instanceof BlightCreature) && SwarmLoyalty.isPrey(target) && super.canTarget(target);
    }

    /** Makes this scout fight for a Carrier for a while. */
    public void serve(ServerPlayerEntity player, int ticks) {
        owner = player.getUuid();
        lifetime = ticks;
    }

    public boolean isAllied() {
        return owner != null;
    }

    /** Fights whoever the owner fights, otherwise stays close. False once the scout is gone. */
    private boolean follow(ServerWorld world) {
        ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(owner);
        if (--lifetime <= 0 || player == null || player.getWorld() != world) {
            discard();
            return false;
        }
        if (age % 10 != 0) {
            return true;
        }
        LivingEntity enemy = valid(player.getAttacking()) ? player.getAttacking()
                : valid(player.getAttacker()) ? player.getAttacker() : null;
        if (enemy == null) {
            enemy = world.getEntitiesByClass(HostileEntity.class, getBoundingBox().expand(12.0),
                    this::valid).stream().findFirst().orElse(null);
        }
        commanded = enemy == null ? null : enemy.getUuid();
        setTarget(enemy);
        if (enemy == null && squaredDistanceTo(player) > 25.0) {
            getNavigation().startMovingTo(player, 1.2);
        }
        return true;
    }

    private boolean valid(LivingEntity enemy) {
        return enemy != null && enemy.isAlive() && !(enemy instanceof BlightCreature)
                && !enemy.getUuid().equals(owner) && SwarmLoyalty.isPrey(enemy);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (owner != null) {
            nbt.putUuid("owner", owner);
            nbt.putInt("lifetime", lifetime);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("owner")) {
            owner = nbt.getUuid("owner");
            lifetime = nbt.getInt("lifetime");
        }
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit && target instanceof LivingEntity living) {
            living.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 60, 0), this);
            triggerAnim("attack", "bite");
        }
        return hit;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (owner != null && getWorld() instanceof ServerWorld server && !follow(server)) {
            return;
        }
        if (spitCooldown > 0) {
            spitCooldown--;
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !canSee(target)) {
            return;
        }
        double distance = squaredDistanceTo(target);
        if (distance < 9.0 || distance > 100.0 || !(getWorld() instanceof ServerWorld world)) {
            return;
        }
        spitCooldown = 80;
        triggerAnim("attack", "bite");
        for (int i = 1; i <= 16; i++) {
            double t = i / 16.0;
            world.spawnParticles(ParticleTypes.WITCH,
                    getX() + (target.getX() - getX()) * t,
                    getEyeY() + (target.getEyeY() - getEyeY()) * t,
                    getZ() + (target.getZ() - getZ()) * t,
                    3, 0.1, 0.1, 0.1, 0.0);
        }
        target.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 80, 0), this);
        playSound(ModSounds.SCOUT_SPIT, 1.0F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return effect.getEffectType() != ModEffects.INFECTION
                && effect.getEffectType() != StatusEffects.POISON
                && super.canHaveStatusEffect(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SCOUT_AMBIENT;
    }

    @Override
    public int getMinAmbientSoundDelay() {
        return 60;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SCOUT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SCOUT_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.SCOUT_STEP, 0.3F, 0.9F + random.nextFloat() * 0.3F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 3,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
                .triggerableAnim("bite", BITE));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
