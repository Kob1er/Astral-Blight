package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.infection.BarrierPylonManager;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Sends the swarm after players who are inside the blight, and purges them once the world is cleansed. */
public final class BlightSpawner {
    public static final String MANUAL_TAG = "astralblight_manual";

    private BlightSpawner() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(BlightSpawner::tick);
    }

    /**
     * Dissolves loaded swarm monsters (and restores untamed infected animals back to vanilla)
     * when the world is purified or restoring. Tamed pets are spared.
     */
    public static int purgeMonsters(ServerWorld world, boolean includeManual) {
        List<Entity> toProcess = new ArrayList<>();
        for (Entity entity : world.iterateEntities()) {
            if (entity instanceof BlightCreature
                    || (entity instanceof InfectedAnimal && entity instanceof MobEntity)
                    || entity instanceof GrazerEntity) {
                toProcess.add(entity);
            }
        }
        int purged = 0;
        for (Entity entity : toProcess) {
            if (!entity.isAlive() || entity.isRemoved()) {
                continue;
            }
            if (!includeManual && entity.getCommandTags().contains(MANUAL_TAG)) {
                continue;
            }
            if (entity instanceof InfectedVillagerEntity villager) {
                if (villager.cure(world) != null) {
                    purged++;
                }
            } else if (entity instanceof InfectedAnimal && entity instanceof MobEntity mob) {
                if (InfectedAnimals.cureEntity(world, mob)) {
                    purged++;
                }
            } else if (entity instanceof BlightCreature) {
                world.spawnParticles(ParticleTypes.END_ROD,
                        entity.getX(), entity.getBodyY(0.5), entity.getZ(), 18, 0.45, 0.6, 0.45, 0.06);
                world.spawnParticles(ParticleTypes.SOUL,
                        entity.getX(), entity.getBodyY(0.5), entity.getZ(), 6, 0.3, 0.4, 0.3, 0.03);
                entity.discard();
                purged++;
            } else if (entity instanceof GrazerEntity) {
                world.spawnParticles(ParticleTypes.END_ROD,
                        entity.getX(), entity.getBodyY(0.5), entity.getZ(), 10, 0.35, 0.4, 0.35, 0.04);
                entity.discard();
                purged++;
            }
        }
        return purged;
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        if (state.mode() == InfectionState.Mode.RESTORING || state.purified()) {
            if (world.getTime() % 20 == 0) {
                purgeMonsters(world, false);
            }
            return;
        }
        if (world.getTime() % 60 != 0) {
            return;
        }
        if (!world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()
                    || InfectionManager.intensity(state, player.getX(), player.getZ()) < 0.5F
                    && !InfectionManager.blightNearby(world, player.getBlockPos())) {
                continue;
            }
            Random random = world.getRandom();
            if (world.getEntitiesByClass(GrazerEntity.class, player.getBoundingBox().expand(64.0),
                    grazer -> true).size() < 4 && random.nextInt(3) == 0) {
                spawnNear(world, ModEntities.GRAZER, player.getBlockPos(), 16, 40, 1);
            }
            infectAnimals(world, state, player);
            InfectionManager.sprout(world, player.getBlockX() + random.nextBetween(-24, 24),
                    player.getBlockZ() + random.nextBetween(-24, 24));
            int limit = world.isNight() ? 8 : 4;
            Box area = player.getBoundingBox().expand(48.0);
            int nearby = world.getEntitiesByClass(HostileEntity.class, area,
                    mob -> mob instanceof BlightCreature).size();
            if (nearby < limit && (nearby == 0 || world.getRandom().nextInt(2) == 0)) {
                spawnNear(world, pick(world, area), player.getBlockPos(), 14, 28, 1);
            }
        }
    }

    private static void infectAnimals(ServerWorld world, InfectionState state, ServerPlayerEntity player) {
        Random random = world.getRandom();
        for (MobEntity animal : world.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(48.0),
                mob -> InfectedAnimals.formOf(mob.getType()) != null && !mob.hasCustomName()
                        && !(mob instanceof TameableEntity pet && pet.isTamed()))) {
            if (InfectionManager.intensity(state, animal.getX(), animal.getZ()) >= 1.0F && random.nextInt(3) == 0) {
                animal.convertTo(InfectedAnimals.formOf(animal.getType()), true);
                break;
            }
        }
        for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class,
                player.getBoundingBox().expand(48.0), v -> v.isAlive() && !v.hasCustomName()
                        && !BarrierPylonManager.isProtected(world, v.getX(), v.getY(), v.getZ()))) {
            if (InfectionManager.intensity(state, villager.getX(), villager.getZ()) >= 0.85F
                    && random.nextInt(3) == 0) {
                InfectedVillagerEntity.convertFrom(world, villager);
                break;
            }
        }
        int infected = world.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(64.0),
                mob -> mob instanceof InfectedAnimal).size();
        if (infected < 5 && random.nextInt(4) == 0) {
            List<EntityType<?>> kinds = List.of(ModEntities.INFECTED_COW, ModEntities.INFECTED_PIG,
                    ModEntities.INFECTED_SHEEP, ModEntities.INFECTED_CHICKEN,
                    ModEntities.INFECTED_WOLF, ModEntities.INFECTED_CAT);
            spawnNear(world, kinds.get(random.nextInt(kinds.size())), player.getBlockPos(), 20, 40, 1);
        }
    }

    private static EntityType<?> pick(ServerWorld world, Box area) {
        int roll = world.getRandom().nextInt(100);
        if (roll < 50) {
            return ModEntities.SPORE_SCOUT;
        }
        if (roll < 72) {
            return ModEntities.STRIDER;
        }
        if (roll < 90) {
            return ModEntities.SPITTER;
        }
        boolean reaperNearby = !world.getEntitiesByClass(ReaperEntity.class, area, mob -> true).isEmpty();
        return world.isNight() && !reaperNearby ? ModEntities.REAPER : ModEntities.SPORE_SCOUT;
    }

    public static int spawnNear(ServerWorld world, EntityType<?> type, BlockPos center,
                                int min, int max, int count) {
        return spawnNear(world, type, center, min, max, count, null);
    }

    public static int spawnNear(ServerWorld world, EntityType<?> type, BlockPos center,
                                int min, int max, int count, LivingEntity target) {
        if (world.getDifficulty() == Difficulty.PEACEFUL && type.getSpawnGroup() == SpawnGroup.MONSTER) {
            return 0;
        }
        Random random = world.getRandom();
        int spawned = 0;
        for (int attempt = 0; attempt < count * 25 && spawned < count; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int distance = random.nextBetween(min, max);
            int x = center.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - center.getY()) > 14 || !world.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()
                    || !world.isSpaceEmpty(type.createSimpleBoundingBox(x + 0.5, y, z + 0.5))
                    || BarrierPylonManager.isProtected(world, x + 0.5, y + 0.5, z + 0.5)) {
                continue;
            }
            Entity entity = type.spawn(world, new BlockPos(x, y, z), SpawnReason.EVENT);
            if (entity != null) {
                if (target != null && entity instanceof MobEntity mob) {
                    mob.setTarget(target);
                }
                spawned++;
            }
        }
        return spawned;
    }
}
