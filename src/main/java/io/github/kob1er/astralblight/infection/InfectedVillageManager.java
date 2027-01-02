package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.entity.InfectedAnimals;
import io.github.kob1er.astralblight.entity.InfectedVillagerEntity;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

/**
 * Turns discovered or overrun villages into Infected Villages (corrupted houses, streets, wells,
 * infected villagers and livestock). Every changed block is logged in Journal so the Orbital Beacon
 * finale (or /blight restore) heals the entire village and its inhabitants back to normal.
 */
public final class InfectedVillageManager {
    private static final int VILLAGE_RADIUS = 38;
    private static final int COLUMNS_PER_TICK = 220;

    private static final Queue<long[]> PENDING_COLUMNS = new ArrayDeque<>();
    private static final Map<UUID, BlockPos> LAST_SCAN = new HashMap<>();

    private InfectedVillageManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(InfectedVillageManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearQueues());
    }

    public static void clearQueues() {
        PENDING_COLUMNS.clear();
        LAST_SCAN.clear();
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        if (state.purified() || state.mode() == InfectionState.Mode.RESTORING) {
            if (!PENDING_COLUMNS.isEmpty()) {
                PENDING_COLUMNS.clear();
            }
            return;
        }

        // Process queued village infection columns smoothly (no lag spikes)
        int budget = COLUMNS_PER_TICK;
        while (budget > 0 && !PENDING_COLUMNS.isEmpty()) {
            long[] col = PENDING_COLUMNS.poll();
            int x = (int) col[0];
            int z = (int) col[1];
            if (world.isChunkLoaded(x >> 4, z >> 4)) {
                InfectionManager.infectColumn(world, state, x, z);
            }
            budget--;
        }

        long time = world.getTime();
        if (!state.meteorFallen() && state.mode() != InfectionState.Mode.SPREADING) {
            return;
        }

        // Periodically infect any newly loaded villagers/animals inside already-infected villages
        if (time % 60 == 0 && !state.infectedVillages.isEmpty()) {
            var it = state.infectedVillages.iterator();
            while (it.hasNext()) {
                BlockPos center = BlockPos.fromLong(it.nextLong());
                if (world.isChunkLoaded(center.getX() >> 4, center.getZ() >> 4)) {
                    infectInhabitants(world, center, false);
                }
            }
        }

        // Discover nearby vanilla villages as players explore
        if (time % 100 != 0) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }
            BlockPos prev = LAST_SCAN.get(player.getUuid());
            BlockPos here = player.getBlockPos();
            if (prev != null && prev.getSquaredDistance(here) < 36.0 * 36.0) {
                continue;
            }
            LAST_SCAN.put(player.getUuid(), here);

            BlockPos village = world.locateStructure(StructureTags.VILLAGE, here, 8, false);
            if (village == null || village.getSquaredDistance(here) > 128.0 * 128.0) {
                continue;
            }
            if (!world.isChunkLoaded(village.getX() >> 4, village.getZ() >> 4)) {
                continue;
            }
            long regionKey = villageKey(village);
            if (state.infectedVillages.contains(village.asLong()) || hasNearbyInfected(state, village)) {
                continue;
            }
            boolean insideBlight = InfectionManager.intensity(state, village.getX(), village.getZ()) >= 0.35F;
            boolean alreadyChecked = state.checkedVillages.contains(regionKey);
            if (alreadyChecked && !insideBlight) {
                continue;
            }
            state.checkedVillages.add(regionKey);
            state.markDirty();

            // Guarantee the first discovered village (or any village touched by blight) is infected,
            // and ~55% of other explored villages become naturally infected villages!
            boolean shouldInfect = insideBlight
                    || state.infectedVillages.isEmpty()
                    || world.getRandom().nextFloat() < 0.55F;
            if (shouldInfect) {
                infectVillage(world, state, village, player);
            }
        }
    }

    /** Locates the nearest village (up to 64 chunks) and infects it immediately (for /blight village). */
    public static BlockPos infectNearest(ServerWorld world, BlockPos from) {
        BlockPos village = world.locateStructure(StructureTags.VILLAGE, from, 64, false);
        if (village == null) {
            return null;
        }
        InfectionState state = InfectionState.get(world);
        state.purified = false;
        state.markDirty();
        infectVillage(world, state, village, null);
        return village;
    }

    public static void infectVillage(ServerWorld world, InfectionState state, BlockPos rawCenter,
                                     ServerPlayerEntity discoverer) {
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, rawCenter.getX(), rawCenter.getZ());
        BlockPos center = new BlockPos(rawCenter.getX(), y, rawCenter.getZ());
        state.checkedVillages.add(villageKey(center));
        state.infectedVillages.add(center.asLong());
        state.markDirty();

        // Queue circular village block corruption (every block saved in Journal for full restoration!)
        int r2 = VILLAGE_RADIUS * VILLAGE_RADIUS;
        for (int dx = -VILLAGE_RADIUS; dx <= VILLAGE_RADIUS; dx++) {
            for (int dz = -VILLAGE_RADIUS; dz <= VILLAGE_RADIUS; dz++) {
                if (dx * dx + dz * dz <= r2) {
                    PENDING_COLUMNS.add(new long[]{center.getX() + dx, center.getZ() + dz});
                }
            }
        }

        // Place a few eerie flesh & eye accents around the village square (also logged in Journal!)
        for (int i = 0; i < 6; i++) {
            double angle = i * (Math.PI * 2.0 / 6.0);
            int ax = center.getX() + (int) Math.round(Math.cos(angle) * 6.0);
            int az = center.getZ() + (int) Math.round(Math.sin(angle) * 6.0);
            if (!world.isChunkLoaded(ax >> 4, az >> 4)) {
                continue;
            }
            int ay = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ax, az) - 1;
            BlockPos ground = new BlockPos(ax, ay, az);
            BlockState orig = world.getBlockState(ground);
            if (!orig.isAir() && orig.isSolidBlock(world, ground) && !InfectionManager.isBlight(orig)) {
                BlockState accent = (i % 2 == 0 ? ModBlocks.BLIGHT_EYE : ModBlocks.BLIGHT_FLESH).getDefaultState();
                InfectionManager.replace(world, state, ground, orig, accent);
            }
        }

        infectInhabitants(world, center, true);

        // Spawn a small swarm patrol on the infected village streets
        BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, center, 6, 22, 2);
        BlightSpawner.spawnNear(world, ModEntities.SPITTER, center, 10, 26, 1);

        if (discoverer != null) {
            discoverer.sendMessage(Text.translatable("message.astralblight.village_infected")
                    .formatted(Formatting.DARK_PURPLE), true);
            world.playSound(null, center, ModSounds.HIVE_HORN, SoundCategory.AMBIENT, 2.4F, 0.75F);
        }
    }

    /** Converts healthy villagers and farm animals inside the village radius into infected forms. */
    private static void infectInhabitants(ServerWorld world, BlockPos center, boolean ensurePop) {
        Box area = new Box(center).expand(52.0, 24.0, 52.0);
        int convertedVillagers = 0;

        for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, area,
                v -> v.isAlive() && !v.hasCustomName()
                        && !BarrierPylonManager.isProtected(world, v.getX(), v.getY(), v.getZ()))) {
            if (InfectedVillagerEntity.convertFrom(world, villager) != null) {
                convertedVillagers++;
            }
        }

        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, area,
                m -> m.isAlive() && !m.hasCustomName()
                        && !(m instanceof InfectedAnimal)
                        && !(m instanceof TameableEntity pet && pet.isTamed())
                        && InfectedAnimals.formOf(m.getType()) != null
                        && !BarrierPylonManager.isProtected(world, m.getX(), m.getY(), m.getZ()))) {
            EntityType<? extends MobEntity> form = InfectedAnimals.formOf(mob.getType());
            if (form != null) {
                mob.convertTo(form, true);
            }
        }

        if (ensurePop) {
            int existingInfected = world.getEntitiesByClass(InfectedVillagerEntity.class, area,
                    InfectedVillagerEntity::isAlive).size();
            int needed = Math.max(0, 4 - (existingInfected + convertedVillagers));
            if (needed > 0) {
                BlightSpawner.spawnNear(world, ModEntities.INFECTED_VILLAGER, center, 4, 20, needed);
            }
        }
    }

    private static long villageKey(BlockPos pos) {
        return ChunkPos.toLong(pos.getX() >> 6, pos.getZ() >> 6);
    }

    private static boolean hasNearbyInfected(InfectionState state, BlockPos pos) {
        var it = state.infectedVillages.iterator();
        while (it.hasNext()) {
            BlockPos other = BlockPos.fromLong(it.nextLong());
            if (other.getSquaredDistance(pos) < 80.0 * 80.0) {
                return true;
            }
        }
        return false;
    }
}
