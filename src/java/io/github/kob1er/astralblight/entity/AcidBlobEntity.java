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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

public class AcidBlobEntity extends ThrownItemEntity {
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
    protected boolean canHit(Entity entity) {
        if (entity instanceof BlightCreature
                || entity instanceof LivingEntity living && !SwarmLoyalty.isPrey(living)) {
            return false;
        }
        return super.canHit(entity);
    }

    @Override
    protected void onEntityHit(EntityHitResult result) {
        super.onEntityHit(result);
        result.getEntity().damage(getDamageSources().thrown(this, getOwner()), 4.0F);
    }

    @Override
    protected void onCollision(HitResult result) {
        super.onCollision(result);
        if (getWorld().isClient) {
            return;
        }
        AreaEffectCloudEntity puddle = new AreaEffectCloudEntity(getWorld(), getX(), getY(), getZ());
        puddle.setRadius(1.8F);
        puddle.setDuration(100);
        puddle.setWaitTime(0);
        puddle.setParticleType(ParticleTypes.ITEM_SLIME);
        puddle.addEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0));
        puddle.addEffect(new StatusEffectInstance(ModEffects.INFECTION, 60, 0));
        getWorld().spawnEntity(puddle);
        discard();
    }
}
