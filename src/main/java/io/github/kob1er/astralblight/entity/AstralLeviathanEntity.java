package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.player.Titles;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Final Boss — Astral Leviathan.
 * Phase 1 (100%..66%): Grounded — heavy tail shockwaves & Reaper summons.
 * Phase 2 (66%..33%): Aerial — hovers over the arena raining astral meteors & acid.
 * Phase 3 (<33%): Enraged — sheds shell, hyper-fast lunges, corrupts arena floor.
 * Unlike normal swarm mobs, the Leviathan challenges Carriers too so they can claim Alpha status!
 */
public class AstralLeviathanEntity extends HostileEntity implements GeoEntity, BlightCreature {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final DustParticleEffect RAGE_DUST = new DustParticleEffect(new Vector3f(0.95F, 0.12F, 0.35F), 2.2F);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossBar bossBar = new ServerBossBar(
            Text.translatable("entity.astralblight.leviathan"),
            BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10);

    private int phase = 1;
    private int specialCooldown = 80;
    private int summonCooldown = 220;
    private double orbitAngle;

    public AstralLeviathanEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 150;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 360.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 14.0)
                .add(EntityAttributes.GENERIC_ARMOR, 10.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.9)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.7));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 48.0F));
        targetSelector.add(1, new RevengeGoal(this, BlightCreature.class));
        // Targets ALL survival players — including Carriers who dare claim its crown!
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, false));
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return !(target instanceof BlightCreature) && super.canTarget(target);
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        float pct = getHealth() / getMaxHealth();
        bossBar.setPercent(pct);

        if (!(getWorld() instanceof ServerWorld world)) {
            return;
        }
        // Phase transitions
        int wantedPhase = pct <= 0.33F ? 3 : pct <= 0.66F ? 2 : 1;
        if (wantedPhase > phase) {
            enterPhase(world, wantedPhase);
        }

        LivingEntity target = getTarget();
        if (specialCooldown > 0) {
            specialCooldown--;
        }
        if (summonCooldown > 0) {
            summonCooldown--;
        }

        if (phase == 2) {
            setNoGravity(true);
            if (target != null) {
                orbitAngle += 0.045;
                double desiredX = target.getX() + Math.cos(orbitAngle) * 11.0;
                double desiredY = target.getY() + 7.5 + Math.sin(age * 0.08) * 1.5;
                double desiredZ = target.getZ() + Math.sin(orbitAngle) * 11.0;
                Vec3d move = new Vec3d(desiredX - getX(), desiredY - getY(), desiredZ - getZ()).multiply(0.12);
                setVelocity(move);
                velocityModified = true;
                getLookControl().lookAt(target, 30.0F, 30.0F);
                if (specialCooldown <= 0) {
                    meteorBarrage(world, target);
                    specialCooldown = 70;
                }
            }
        } else {
            setNoGravity(false);
            if (phase == 1 && target != null) {
                if (specialCooldown <= 0) {
                    tailSlam(world);
                    specialCooldown = 110;
                }
                if (summonCooldown <= 0) {
                    BlightSpawner.spawnNear(world, ModEntities.REAPER, getBlockPos(), 3, 7, 1, target);
                    BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, getBlockPos(), 3, 7, 2, target);
                    world.playSound(null, getBlockPos(), ModSounds.SUMMON, SoundCategory.HOSTILE, 2.5F, 0.5F);
                    summonCooldown = 340;
                }
            } else if (phase == 3) {
                if (age % 6 == 0) {
                    world.spawnParticles(RAGE_DUST, getX(), getBodyY(0.5), getZ(), 10, 1.4, 1.2, 1.4, 0.04);
                }
                if (age % 40 == 0 && world.getRegistryKey() == World.OVERWORLD) {
                    InfectionManager.start(world, getBlockPos(), 16);
                }
                if (target != null && specialCooldown <= 0) {
                    if (squaredDistanceTo(target) > 64.0) {
                        // Enraged lunge
                        Vec3d lunge = target.getPos().subtract(getPos()).normalize().multiply(1.45);
                        setVelocity(lunge.x, 0.45, lunge.z);
                        velocityModified = true;
                        playSound(ModSounds.DASH, 2.5F, 0.55F);
                        triggerAnim("attack", "attack");
                    } else {
                        tailSlam(world);
                    }
                    specialCooldown = 65;
                }
            }
        }
    }

    private void enterPhase(ServerWorld world, int next) {
        phase = next;
        triggerAnim("attack", "attack");
        world.playSound(null, getBlockPos(), ModSounds.HIVE_AWAKEN, SoundCategory.HOSTILE, 4.0F,
                next == 2 ? 1.1F : 0.5F);
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getBodyY(0.5), getZ(), 3, 1.5, 1.5, 1.5, 0.0);
        if (next == 2) {
            bossBar.setColor(BossBar.Color.PINK);
            bossBar.setName(Text.translatable("boss.astralblight.leviathan.phase2"));
            setVelocity(0.0, 0.9, 0.0);
            velocityModified = true;
        } else if (next == 3) {
            bossBar.setColor(BossBar.Color.RED);
            bossBar.setName(Text.translatable("boss.astralblight.leviathan.phase3"));
            setNoGravity(false);
            var speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(0.42);
            }
            var armor = getAttributeInstance(EntityAttributes.GENERIC_ARMOR);
            if (armor != null) {
                armor.setBaseValue(2.0); // Shed carapace
            }
            tailSlam(world);
        }
    }

    private void tailSlam(ServerWorld world) {
        triggerAnim("attack", "attack");
        world.playSound(null, getBlockPos(), ModSounds.SHOCKWAVE, SoundCategory.HOSTILE, 3.0F, 0.6F);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(this) < 2500.0) {
                AbilityVfx.send(p, AbilityVfx.SHOCKWAVE, 26, getId(), getPos(), Vec3d.ZERO, 11.0F);
                break;
            }
        }
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                getBoundingBox().expand(10.0), e -> e != this && e.isAlive() && !(e instanceof BlightCreature))) {
            victim.damage(world.getDamageSources().mobAttack(this), phase == 3 ? 16.0F : 12.0F);
            victim.takeKnockback(2.6, getX() - victim.getX(), getZ() - victim.getZ());
            victim.addVelocity(0.0, 0.45, 0.0);
            victim.velocityModified = true;
        }
    }

    private void meteorBarrage(ServerWorld world, LivingEntity target) {
        triggerAnim("attack", "attack");
        world.playSound(null, getBlockPos(), ModSounds.METEOR_BOOM, SoundCategory.HOSTILE, 2.2F, 1.1F);
        for (int i = 0; i < 4; i++) {
            double mx = target.getX() + (random.nextDouble() - 0.5) * 10.0;
            double mz = target.getZ() + (random.nextDouble() - 0.5) * 10.0;
            double my = target.getY();
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mx, my + 0.5, mz, 1, 0.0, 0.0, 0.0, 0.0);
            world.spawnParticles(RAGE_DUST, mx, my + 1.0, mz, 24, 1.2, 2.0, 1.2, 0.06);
            world.createExplosion(this, mx, my + 0.4, mz, 2.2F, World.ExplosionSourceType.NONE);
            // Also fire acid blob
            AcidBlobEntity blob = new AcidBlobEntity(world, this);
            blob.setPosition(getX(), getY() - 0.5, getZ());
            blob.setVelocity(mx - getX(), my - getY(), mz - getZ(), 1.2F, 6.0F);
            world.spawnEntity(blob);
        }
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit && target instanceof LivingEntity living) {
            living.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 120, 1), this);
            triggerAnim("attack", "attack");
        }
        return hit;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        bossBar.clearPlayers();
        if (!(getWorld() instanceof ServerWorld world)) {
            return;
        }
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getBodyY(0.5), getZ(), 6, 2.5, 2.5, 2.5, 0.0);
        world.playSound(null, getBlockPos(), ModSounds.HIVE_AWAKEN, SoundCategory.HOSTILE, 5.0F, 0.45F);
        dropStack(new ItemStack(ModItems.ASTRAL_CRYSTAL, 12));
        dropStack(new ItemStack(ModItems.STAR_SHARD, 8));

        // Find victorious Carrier (attacker first, otherwise closest Carrier within 64 blocks)
        ServerPlayerEntity carrierWinner = null;
        if (source.getAttacker() instanceof ServerPlayerEntity p && PlayerInfection.isCarrier(p)) {
            carrierWinner = p;
        } else {
            for (ServerPlayerEntity p : world.getPlayers()) {
                if (PlayerInfection.isCarrier(p) && p.squaredDistanceTo(this) <= 4096.0) {
                    carrierWinner = p;
                    break;
                }
            }
        }
        if (carrierWinner != null) {
            PlayerInfection.makeAlpha(carrierWinner);
            carrierWinner.getInventory().offerOrDrop(new ItemStack(ModItems.SWARM_COMMAND));
            Titles.show(carrierWinner,
                    Text.translatable("title.astralblight.alpha").formatted(Formatting.DARK_PURPLE),
                    Text.translatable("title.astralblight.alpha.sub").formatted(Formatting.GRAY));
            InfectionState state = InfectionState.get(world.getServer().getOverworld());
            boolean first = state.recordFinale("carrier", carrierWinner.getName().getString());
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable(first ? "message.astralblight.finale_alpha" : "message.astralblight.new_alpha",
                            carrierWinner.getDisplayName()).formatted(Formatting.DARK_PURPLE), false);
        }
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return effect.getEffectType() != ModEffects.INFECTION
                && effect.getEffectType() != StatusEffects.POISON
                && super.canHaveStatusEffect(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.HIVE_HORN;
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
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> {
            if (hasNoGravity() || !isOnGround()) {
                return state.setAndContinue(FLY);
            }
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
