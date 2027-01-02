package io.github.kob1er.astralblight.effect;

import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.entity.InfectedAnimals;
import io.github.kob1er.astralblight.entity.InfectedVillagerEntity;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.Difficulty;

/**
 * Raises a player's infection by 1% per level every second.
 * Infected animals and villagers burst into scouts when the effect runs out.
 */
public class InfectionStatusEffect extends StatusEffect {
    public InfectionStatusEffect() {
        super(StatusEffectCategory.HARMFUL, 0x9B3FB5);
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public void applyUpdateEffect(LivingEntity entity, int amplifier) {
        if (entity instanceof ServerPlayerEntity player) {
            // The Cleaner's vaccine halves what gets through.
            if (!PlayerInfection.isCleaner(player) || player.getWorld().getTime() / 20 % 2 == 0) {
                PlayerInfection.add(player, amplifier + 1);
            }
        } else if (entity instanceof PassiveEntity animal && entity.getWorld() instanceof ServerWorld world) {
            burst(world, animal);
        }
    }

    private void burst(ServerWorld world, PassiveEntity animal) {
        StatusEffectInstance instance = animal.getStatusEffect(this);
        if (instance == null || instance.getDuration() > 20) {
            return;
        }
        if (animal instanceof TameableEntity pet && pet.isTamed()) {
            if ((pet instanceof WolfEntity || pet instanceof CatEntity) && !(pet instanceof InfectedAnimal)) {
                InfectedAnimals.infectPet(world, pet, null);
            }
            return;
        }
        if (animal.hasCustomName() || world.getDifficulty() == Difficulty.PEACEFUL || animal instanceof InfectedAnimal) {
            return;
        }
        if (animal instanceof VillagerEntity villager) {
            InfectedVillagerEntity.convertFrom(world, villager);
            return;
        }
        EntityType<? extends MobEntity> infectedForm = InfectedAnimals.formOf(animal.getType());
        if (infectedForm != null) {
            world.spawnParticles(ParticleTypes.WITCH,
                    animal.getX(), animal.getBodyY(0.5), animal.getZ(), 24, 0.4, 0.4, 0.4, 0.05);
            animal.convertTo(infectedForm, true);
            return;
        }
        world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR,
                animal.getX(), animal.getBodyY(0.5), animal.getZ(), 30, 0.5, 0.5, 0.5, 0.2);
        world.spawnParticles(ParticleTypes.WITCH,
                animal.getX(), animal.getBodyY(0.5), animal.getZ(), 60, 0.7, 0.7, 0.7, 0.1);
        world.playSound(null, animal.getBlockPos(), ModSounds.SCOUT_DEATH, SoundCategory.HOSTILE, 2.0F, 0.6F);
        for (int i = 0; i < 2; i++) {
            ModEntities.SPORE_SCOUT.spawn(world, animal.getBlockPos(), SpawnReason.CONVERSION);
        }
        animal.discard();
    }
}
