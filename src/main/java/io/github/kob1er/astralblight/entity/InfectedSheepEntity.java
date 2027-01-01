package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

public class InfectedSheepEntity extends SheepEntity implements InfectedAnimal {
    public InfectedSheepEntity(EntityType<? extends SheepEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initGoals() {
        super.initGoals();
        goalSelector.add(0, new MeleeAttackGoal(this, 1.3, true));
        targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                InfectedAnimals::isVictim));
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return SwarmLoyalty.isPrey(target) && super.canTarget(target);
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit) {
            InfectedAnimals.infect(this, target);
        }
        return hit;
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return InfectedAnimals.isAffectedBy(effect) && super.canHaveStatusEffect(effect);
    }

    @Override
    public SheepEntity createChild(ServerWorld world, PassiveEntity mate) {
        return ModEntities.INFECTED_SHEEP.create(world);
    }

    /** Vanilla sheep choose a loot table by wool color; this one has its own. */
    @Override
    public Identifier getLootTableId() {
        return getType().getLootTableId();
    }
}
