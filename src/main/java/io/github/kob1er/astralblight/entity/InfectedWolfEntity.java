package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class InfectedWolfEntity extends WolfEntity implements InfectedAnimal, GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public InfectedWolfEntity(EntityType<? extends WolfEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initGoals() {
        super.initGoals();
        goalSelector.add(0, new MeleeAttackGoal(this, 1.3, true));
        targetSelector.add(1, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                target -> !isTamed() && InfectedAnimals.isVictim(target)));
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
            triggerAnim("attack", "attack");
        }
        return hit;
    }

    @Override
    public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        return InfectedAnimals.isAffectedBy(effect) && super.canHaveStatusEffect(effect);
    }

    @Override
    public WolfEntity createChild(ServerWorld world, PassiveEntity mate) {
        return ModEntities.INFECTED_WOLF.create(world);
    }

    /** Only a villager's bone, offered by a Carrier, wins its trust. */
    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (isTamed()) {
            return super.interactMob(player, hand);
        }
        ItemStack held = player.getStackInHand(hand);
        return held.isOf(ModItems.VILLAGER_BONE) ? InfectedAnimals.tame(this, player, held) : ActionResult.PASS;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> {
            if (isInSittingPose()) {
                return state.setAndContinue(SIT);
            }
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
