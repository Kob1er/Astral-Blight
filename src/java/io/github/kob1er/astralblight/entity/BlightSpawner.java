package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Sends the swarm after players who are inside the blight. */
public final class BlightSpawner {
    private BlightSpawner() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(BlightSpawner::tick);
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % 60 != 0
                || !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        for (ServerPlayerEntity player : world.getPlayers()) {
            // Game mode and the Carrier path do not matter; only the blight around does.
            if (player.isSpectator()
                    || InfectionManager.intensity(state, player.getX(), player.getZ()) < 0.5F
                    && !InfectionManager.blightNearby(world, player.getBlockPos())) {
                continue;
            }
            Random random = world.getRandom();
            // Harmless life of the infected world: grazers and fruit.
            if (world.getEntitiesByClass(GrazerEntity.class, player.getBoundingBox().expand(64.0),
                    grazer -> true).size() < 4 && random.nextInt(3) == 0) {
                spawnNear(world, ModEntities.GRAZER, player.getBlockPos(), 16, 40, 1);
            }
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
        // One siege beast at a time, and only in the dark.
        boolean reaperNearby = !world.getEntitiesByClass(ReaperEntity.class, area, mob -> true).isEmpty();
        return world.isNight() && !reaperNearby ? ModEntities.REAPER : ModEntities.SPORE_SCOUT;
    }

    public static int spawnNear(ServerWorld world, EntityType<?> type, BlockPos center,
                                int min, int max, int count) {
        return spawnNear(world, type, center, min, max, count, null);
    }

    /** Monsters are told to hunt the target, if there is one. */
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
                    || !world.isSpaceEmpty(type.createSimpleBoundingBox(x + 0.5, y, z + 0.5))) {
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
