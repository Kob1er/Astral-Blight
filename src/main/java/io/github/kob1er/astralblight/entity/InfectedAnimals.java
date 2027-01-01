package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;

/** What the infected animals share, and what becomes of ordinary cats and dogs. */
public final class InfectedAnimals {
    private InfectedAnimals() {
    }

    public static void register() {
        // Ordinary cats and dogs will not take anything from a Carrier.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity carrier && PlayerInfection.isCarrier(carrier)
                    && (entity instanceof WolfEntity || entity instanceof CatEntity)
                    && !(entity instanceof InfectedAnimal)
                    && entity instanceof TameableEntity pet && !pet.isTamed()) {
                carrier.sendMessage(Text.translatable("message.astralblight.senses_evil"), true);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        // A villager killed by a Carrier leaves the bone that tames infected pets.
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, attacker, killed) -> {
            if (killed instanceof VillagerEntity && attacker instanceof ServerPlayerEntity carrier
                    && PlayerInfection.isCarrier(carrier)) {
                killed.dropStack(new ItemStack(ModItems.VILLAGER_BONE, 1 + world.getRandom().nextInt(3)));
            }
        });
    }

    static boolean isVictim(LivingEntity target) {
        return target instanceof ServerPlayerEntity player && !PlayerInfection.isCarrier(player);
    }

    static void infect(MobEntity source, Entity target) {
        if (target instanceof LivingEntity living) {
            living.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 80, 0), source);
        }
    }

    static boolean isAffectedBy(StatusEffectInstance effect) {
        return effect.getEffectType() != ModEffects.INFECTION && effect.getEffectType() != StatusEffects.POISON;
    }

    static ActionResult tame(TameableEntity pet, PlayerEntity player, ItemStack bone) {
        if (!(player instanceof ServerPlayerEntity carrier)) {
            return ActionResult.SUCCESS;
        }
        if (!PlayerInfection.isCarrier(carrier)) {
            carrier.sendMessage(Text.translatable("message.astralblight.only_carrier_tames"), true);
            return ActionResult.FAIL;
        }
        if (!carrier.getAbilities().creativeMode) {
            bone.decrement(1);
        }
        boolean tamed = pet.getRandom().nextInt(3) == 0;
        if (tamed) {
            pet.setOwner(carrier);
            pet.setTarget(null);
            pet.getNavigation().stop();
        }
        // Hearts or smoke, as with any pet.
        pet.getWorld().sendEntityStatus(pet, (byte) (tamed ? 7 : 6));
        return ActionResult.SUCCESS;
    }

    /** The infected form of a vanilla animal, or null if it has none. */
    static EntityType<? extends MobEntity> formOf(EntityType<?> type) {
        if (type == EntityType.COW) {
            return ModEntities.INFECTED_COW;
        }
        if (type == EntityType.PIG) {
            return ModEntities.INFECTED_PIG;
        }
        if (type == EntityType.SHEEP) {
            return ModEntities.INFECTED_SHEEP;
        }
        if (type == EntityType.CHICKEN) {
            return ModEntities.INFECTED_CHICKEN;
        }
        if (type == EntityType.WOLF) {
            return ModEntities.INFECTED_WOLF;
        }
        return type == EntityType.CAT ? ModEntities.INFECTED_CAT : null;
    }
}
