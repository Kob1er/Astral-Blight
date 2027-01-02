package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;

import java.util.UUID;

/** What the infected animals share, and what becomes of ordinary cats and dogs. */
public final class InfectedAnimals {
    private InfectedAnimals() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if ((entity instanceof WolfEntity || entity instanceof CatEntity)
                    && !(entity instanceof InfectedAnimal)
                    && entity instanceof TameableEntity pet) {
                ItemStack held = player.getStackInHand(hand);
                // Ordinary cats and dogs (even tamed before ascension) can be infected with Ichor Concentrate or a Blight Sample.
                if (held.isOf(ModItems.ICHOR_CONCENTRATE) || held.isOf(ModItems.BLIGHT_SAMPLE)) {
                    if (world instanceof ServerWorld serverWorld && player instanceof ServerPlayerEntity serverPlayer) {
                        if (infectPet(serverWorld, pet, serverPlayer)) {
                            if (!serverPlayer.getAbilities().creativeMode) {
                                held.decrement(1);
                                serverPlayer.getInventory().offerOrDrop(new ItemStack(Items.GLASS_BOTTLE));
                            }
                            serverPlayer.sendMessage(Text.translatable("message.astralblight.pet_infected"), true);
                        }
                    }
                    return ActionResult.SUCCESS;
                }
                // Ordinary untamed cats and dogs will not take anything from a Carrier.
                if (player instanceof ServerPlayerEntity carrier && PlayerInfection.isCarrier(carrier)
                        && !pet.isTamed()) {
                    carrier.sendMessage(Text.translatable("message.astralblight.senses_evil"), true);
                    return ActionResult.FAIL;
                }
            }
            return ActionResult.PASS;
        });
        // Untamed infected animals also hunt nearby villagers, not just players.
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getTime() % 20 != 0) {
                return;
            }
            for (Entity e : world.iterateEntities()) {
                if (!(e instanceof InfectedAnimal) || !(e instanceof MobEntity mob) || !mob.isAlive()) {
                    continue;
                }
                if (mob instanceof TameableEntity pet && pet.isTamed()) {
                    continue;
                }
                if (mob.getTarget() != null && mob.getTarget().isAlive()) {
                    continue;
                }
                var villagers = world.getEntitiesByClass(VillagerEntity.class,
                        mob.getBoundingBox().expand(12.0), LivingEntity::isAlive);
                if (!villagers.isEmpty()) {
                    mob.setTarget(villagers.get(0));
                }
            }
        });
        // A villager killed by a Carrier leaves the bone that tames infected pets.
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, attacker, killed) -> {
            if (killed instanceof VillagerEntity && attacker instanceof ServerPlayerEntity carrier
                    && PlayerInfection.isCarrier(carrier)) {
                killed.dropStack(new ItemStack(ModItems.VILLAGER_BONE, 1 + world.getRandom().nextInt(3)));
            }
        });
    }

    /** Converts an ordinary cat or wolf into its infected form, preserving its owner if tamed. */
    public static boolean infectPet(ServerWorld world, TameableEntity pet, ServerPlayerEntity actor) {
        EntityType<? extends MobEntity> infectedType = formOf(pet.getType());
        if (infectedType == null) {
            return false;
        }
        boolean wasTamed = pet.isTamed();
        UUID ownerId = pet.getOwnerUuid();
        boolean sitting = pet.isSitting();
        boolean sittingPose = pet.isInSittingPose();

        MobEntity converted = pet.convertTo(infectedType, true);
        if (converted == null) {
            return false;
        }
        if (converted instanceof TameableEntity infectedPet && wasTamed && ownerId != null) {
            infectedPet.setTamed(true);
            infectedPet.setOwnerUuid(ownerId);
            infectedPet.setSitting(sitting);
            infectedPet.setInSittingPose(sittingPose);
            infectedPet.setTarget(null);
        }
        world.spawnParticles(ParticleTypes.WITCH,
                converted.getX(), converted.getBodyY(0.5), converted.getZ(), 24, 0.4, 0.4, 0.4, 0.05);
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL,
                converted.getX(), converted.getBodyY(0.5), converted.getZ(), 18, 0.3, 0.3, 0.3, 0.04);
        world.playSound(null, converted.getBlockPos(), ModSounds.SCOUT_SPIT, SoundCategory.NEUTRAL, 1.2F, 0.7F);
        return true;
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

    /** Cures an infected animal (or infected villager) back into its healthy vanilla form. */
    public static boolean cureEntity(ServerWorld world, MobEntity mob) {
        if (!mob.isAlive() || mob.isRemoved()) {
            return false;
        }
        if (mob instanceof InfectedVillagerEntity villager) {
            return villager.cure(world) != null;
        }
        if (!(mob instanceof InfectedAnimal)) {
            return false;
        }
        if (mob instanceof TameableEntity pet && pet.isTamed()) {
            return false;
        }
        EntityType<? extends MobEntity> vanilla = vanillaOf(mob.getType());
        if (vanilla == null) {
            return false;
        }
        boolean baby = mob.isBaby();
        MobEntity cured = mob.convertTo(vanilla, true);
        if (cured == null) {
            return false;
        }
        if (baby && cured instanceof PassiveEntity passive) {
            passive.setBaby(true);
        }
        cured.setHealth(cured.getMaxHealth());
        cured.clearStatusEffects();
        world.spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                cured.getX(), cured.getBodyY(0.6), cured.getZ(), 16, 0.45, 0.5, 0.45, 0.04);
        world.spawnParticles(ParticleTypes.END_ROD,
                cured.getX(), cured.getBodyY(0.5), cured.getZ(), 10, 0.35, 0.4, 0.35, 0.03);
        world.playSound(null, cured.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE,
                SoundCategory.NEUTRAL, 0.45F, 1.35F);
        return true;
    }

    /** The infected form of a vanilla animal, or null if it has none. */
    public static EntityType<? extends MobEntity> formOf(EntityType<?> type) {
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

    /** The ordinary vanilla animal corresponding to an infected form, or null. */
    public static EntityType<? extends MobEntity> vanillaOf(EntityType<?> type) {
        if (type == ModEntities.INFECTED_COW) {
            return EntityType.COW;
        }
        if (type == ModEntities.INFECTED_PIG) {
            return EntityType.PIG;
        }
        if (type == ModEntities.INFECTED_SHEEP) {
            return EntityType.SHEEP;
        }
        if (type == ModEntities.INFECTED_CHICKEN) {
            return EntityType.CHICKEN;
        }
        if (type == ModEntities.INFECTED_WOLF) {
            return EntityType.WOLF;
        }
        return type == ModEntities.INFECTED_CAT ? EntityType.CAT : null;
    }
}
