package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import org.joml.Vector3f;

public class AcidBlobEntity extends ThrownItemEntity {
    private static final DustParticleEffect ACID_GREEN = new DustParticleEffect(new Vector3f(0.45F, 0.95F, 0.16F), 1.35F);
    private static final DustParticleEffect ACID_VIOLET = new DustParticleEffect(new Vector3f(0.65F, 0.12F, 0.78F), 1.0F);

    public AcidBlobEntity(EntityType<? extends AcidBlobEntity> type, World world) {
        super(type, world);
    }

    public AcidBlobEntity(World world, LivingEntity owner) {
        super(ModEntities.ACID_BLOB, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.ACID_BLOB;
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            getWorld().addParticle(ACID_GREEN, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            if (age % 2 == 0) {
                getWorld().addParticle(ACID_VIOLET,
                        getX() + (random.nextDouble() - 0.5) * 0.25,
                        getY() + (random.nextDouble() - 0.5) * 0.25,
                        getZ() + (random.nextDouble() - 0.5) * 0.25,
                        0.0, -0.02, 0.0);
            }
        }
    }

    @Override
    protected boolean canHit(Entity entity) {
        if (getOwner() instanceof BlightCreature) {
            if (entity instanceof BlightCreature
                    || entity instanceof LivingEntity living && !SwarmLoyalty.isPrey(living)) {
                return false;
            }
        } else {
            // Player-fired acid hits mod mobs too, sparing only summoned scouts, tamed pets and allied Carriers.
            if (entity instanceof SporeScoutEntity scout && scout.isAllied()) {
                return false;
            }
            if (entity instanceof net.minecraft.entity.passive.TameableEntity pet && pet.isTamed()) {
                return false;
            }
            if (entity instanceof net.minecraft.server.network.ServerPlayerEntity p
                    && io.github.kob1er.astralblight.player.PlayerInfection.isCarrier(p)) {
                return false;
            }
        }
        return super.canHit(entity);
    }

    @Override
    protected void onEntityHit(EntityHitResult result) {
        super.onEntityHit(result);
        result.getEntity().damage(getDamageSources().thrown(this, getOwner()), 5.0F);
    }

    @Override
    protected void onCollision(HitResult result) {
        super.onCollision(result);
        if (!(getWorld() instanceof ServerWorld serverWorld)) {
            return;
        }
        serverWorld.spawnParticles(ACID_GREEN, getX(), getY() + 0.1, getZ(), 22, 0.7, 0.3, 0.7, 0.05);
        serverWorld.spawnParticles(ACID_VIOLET, getX(), getY() + 0.15, getZ(), 10, 0.5, 0.3, 0.5, 0.04);
        AreaEffectCloudEntity puddle = new AreaEffectCloudEntity(serverWorld, getX(), getY(), getZ());
        puddle.setRadius(2.1F);
        puddle.setDuration(110);
        puddle.setWaitTime(0);
        puddle.setParticleType(ACID_GREEN);
        puddle.addEffect(new StatusEffectInstance(StatusEffects.POISON, 70, 0));
        puddle.addEffect(new StatusEffectInstance(ModEffects.INFECTION, 80, 0));
        serverWorld.spawnEntity(puddle);
        discard();
    }
}
