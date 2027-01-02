package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A villager overrun by Astral Blight: hunts healthy villagers, golems and non-Carriers,
 * and remembers its profession & trades so the Orbital Beacon (or Pure Serum) can heal it back!
 */
public class InfectedVillagerEntity extends HostileEntity implements InfectedAnimal, GeoEntity {
    private static final TrackedData<Boolean> BABY = DataTracker.registerData(
            InfectedVillagerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final String[] SAVED_KEYS = {"VillagerData", "Offers", "Xp", "Gossips", "Age"};

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private NbtCompound savedVillager = new NbtCompound();

    public InfectedVillagerEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 8;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.5)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(BABY, false);
    }

    @Override
    public boolean isBaby() {
        return dataTracker.get(BABY);
    }

    public void setInfectedBaby(boolean baby) {
        dataTracker.set(BABY, baby);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.75));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 16.0F));
        targetSelector.add(1, new RevengeGoal(this, BlightCreature.class));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                InfectedAnimals::isVictim));
        targetSelector.add(3, new ActiveTargetGoal<>(this, VillagerEntity.class, true));
        targetSelector.add(4, new ActiveTargetGoal<>(this, IronGolemEntity.class, true));
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return !(target instanceof BlightCreature) && SwarmLoyalty.isPrey(target) && super.canTarget(target);
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) {
            InfectedAnimals.infect(this, target);
            triggerAnim("attack", "attack");
        }
        return hit;
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return InfectedAnimals.isAffectedBy(effect) && super.canHaveStatusEffect(effect);
    }

    @Override
    public boolean cannotDespawn() {
        return !savedVillager.isEmpty() || super.cannotDespawn();
    }

    /** Converts a healthy villager into an InfectedVillagerEntity, saving its profession and trades. */
    public static InfectedVillagerEntity convertFrom(ServerWorld world, VillagerEntity villager) {
        if (!villager.isAlive() || villager.isRemoved()) {
            return null;
        }
        NbtCompound full = new NbtCompound();
        villager.writeCustomDataToNbt(full);
        NbtCompound snapshot = new NbtCompound();
        for (String key : SAVED_KEYS) {
            if (full.contains(key)) {
                snapshot.put(key, full.get(key).copy());
            }
        }
        boolean baby = villager.isBaby();
        InfectedVillagerEntity infected = villager.convertTo(ModEntities.INFECTED_VILLAGER, true);
        if (infected != null) {
            infected.savedVillager = snapshot;
            infected.setInfectedBaby(baby);
            infected.setPersistent();
            world.spawnParticles(ParticleTypes.WITCH,
                    infected.getX(), infected.getBodyY(0.5), infected.getZ(), 22, 0.4, 0.7, 0.4, 0.05);
            world.playSound(null, infected.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED,
                    SoundCategory.HOSTILE, 1.0F, 0.75F);
        }
        return infected;
    }

    /** Heals this infected villager back into a healthy VillagerEntity, restoring its trades and profession. */
    public VillagerEntity cure(ServerWorld world) {
        if (!isAlive() || isRemoved()) {
            return null;
        }
        NbtCompound snapshot = savedVillager.copy();
        boolean baby = isBaby();
        VillagerEntity cured = convertTo(EntityType.VILLAGER, true);
        if (cured != null) {
            if (!snapshot.isEmpty()) {
                NbtCompound merged = new NbtCompound();
                cured.writeCustomDataToNbt(merged);
                for (String key : SAVED_KEYS) {
                    if (snapshot.contains(key)) {
                        merged.put(key, snapshot.get(key).copy());
                    }
                }
                cured.readCustomDataFromNbt(merged);
            } else if (baby) {
                cured.setBaby(true);
            }
            cured.setHealth(cured.getMaxHealth());
            cured.clearStatusEffects();
            world.spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                    cured.getX(), cured.getBodyY(0.6), cured.getZ(), 20, 0.5, 0.7, 0.5, 0.05);
            world.spawnParticles(ParticleTypes.END_ROD,
                    cured.getX(), cured.getBodyY(0.5), cured.getZ(), 14, 0.4, 0.6, 0.4, 0.04);
            world.playSound(null, cured.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE,
                    SoundCategory.NEUTRAL, 0.7F, 1.15F);
        }
        return cured;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("InfectedBaby", isBaby());
        if (!savedVillager.isEmpty()) {
            nbt.put("SavedVillager", savedVillager.copy());
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        setInfectedBaby(nbt.getBoolean("InfectedBaby"));
        savedVillager = nbt.contains("SavedVillager") ? nbt.getCompound("SavedVillager").copy() : new NbtCompound();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_ZOMBIE_VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_ZOMBIE_VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_ZOMBIE_VILLAGER_DEATH;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
