package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Phase 3: the Mother Core wakes, spires grow and send waves of mutants. */
public final class HiveManager {
    private static final int DAY = 24000;
    private static final int AWAKEN_AFTER = 2 * DAY;
    private static final int MAX_SPIRES = 64;
    private static final List<Build> BUILDS = new ArrayList<>();

    private static final class Build {
        final BlockPos base;
        final int height;
        int layer;

        Build(BlockPos base, int height) {
            this.base = base;
            this.height = height;
        }
    }

    private HiveManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(HiveManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> BUILDS.clear());
    }

    /** Wakes the hive. The command uses this to skip the two-day wait. */
    public static void awaken(ServerWorld world, BlockPos fallback) {
        InfectionState state = InfectionState.get(world);
        if (state.hive) {
            return;
        }
        BlockPos origin = state.crater != Long.MIN_VALUE ? BlockPos.fromLong(state.crater) : fallback;
        if (state.crater == Long.MIN_VALUE && !state.foci.isEmpty()) {
            origin = new BlockPos(state.foci.get(0).x, world.getSeaLevel(), state.foci.get(0).z);
        }
        state.hive = true;
        state.purified = false;
        state.mode = InfectionState.Mode.SPREADING;
        state.origin = origin.asLong();
        state.front = 128.0;
        state.done.clear();
        state.motherBuilt = false;
        state.lastWaveDay = world.getTimeOfDay() / DAY - 1;
        state.markDirty();
        GlobalSpread.reset();

        for (ServerPlayerEntity player : world.getPlayers()) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 200, 0, false, false, false));
            player.playSound(ModSounds.HIVE_AWAKEN, SoundCategory.AMBIENT, 1.0F, 1.0F);
        }
        world.getServer().getPlayerManager().broadcast(Text.translatable("message.astralblight.hive"), false);
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % 10 != 0 || world.getPlayers().isEmpty()) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        if (state.mode != InfectionState.Mode.SPREADING) {
            return;
        }
        if (!state.hive) {
            if (!state.meteorFallen) {
                return;
            }
            // Worlds from older versions start counting now.
            if (state.impactTime < 0) {
                state.impactTime = world.getTimeOfDay();
                state.markDirty();
            }
            if (world.getTimeOfDay() - state.impactTime >= AWAKEN_AFTER) {
                awaken(world, world.getSpawnPos());
            }
            return;
        }
        buildMotherHeart(world, state);
        grow(world);
        if (world.getTime() % 200 == 0) {
            plantSpire(world, state);
        }
        wave(world, state);
    }

    private static void buildMotherHeart(ServerWorld world, InfectionState state) {
        BlockPos core = BlockPos.fromLong(state.origin);
        if (state.motherBuilt || !world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)) {
            return;
        }
        if (state.crater == Long.MIN_VALUE) {
            // No remembered crater: put the heart on the surface instead.
            core = new BlockPos(core.getX(),
                    world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, core.getX(), core.getZ()) - 1,
                    core.getZ());
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -4; dy <= 2; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double distance = Math.sqrt(dx * dx + dy * dy * 1.8 + dz * dz);
                    BlockPos pos = core.add(dx, dy, dz);
                    BlockState current = world.getBlockState(pos);
                    if (distance > 5.0 || current.hasBlockEntity() || current.isOf(ModBlocks.BLIGHT_CORE)) {
                        continue;
                    }
                    boolean eye = distance > 3.8 && world.getRandom().nextInt(9) == 0;
                    InfectionManager.replace(world, state, pos, current,
                            (eye ? ModBlocks.BLIGHT_EYE : ModBlocks.BLIGHT_FLESH).getDefaultState());
                }
            }
        }
        world.setBlockState(core.up(3), ModBlocks.MOTHER_CORE.getDefaultState());
        state.motherBuilt = true;
        state.markDirty();
    }

    /** Starts a new spire near a player who has fewer than three around. */
    private static void plantSpire(ServerWorld world, InfectionState state) {
        if (state.spires.size() >= MAX_SPIRES || BUILDS.size() >= 2) {
            return;
        }
        Random random = world.getRandom();
        for (ServerPlayerEntity player : world.getPlayers()) {
            int near = 0;
            for (long spire : state.spires) {
                if (BlockPos.fromLong(spire).isWithinDistance(player.getBlockPos(), 140.0)) {
                    near++;
                }
            }
            if (near >= 3 || InfectionManager.intensity(state, player.getX(), player.getZ()) < 1.0F) {
                continue;
            }
            double angle = random.nextDouble() * Math.PI * 2.0;
            int distance = random.nextBetween(40, 80);
            int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockState ground = world.getBlockState(new BlockPos(x, y - 1, z));
            if (InfectionManager.isBlight(ground) && ground.getFluidState().isEmpty()) {
                BUILDS.add(new Build(new BlockPos(x, y - 1, z), random.nextBetween(16, 26)));
                world.playSound(null, x, y, z, ModSounds.HIVE_HORN, SoundCategory.AMBIENT, 5.0F, 0.6F);
                return;
            }
        }
    }

    /** Raises each unfinished spire by one layer, so it visibly grows out of the ground. */
    private static void grow(ServerWorld world) {
        InfectionState state = InfectionState.get(world);
        var iterator = BUILDS.iterator();
        while (iterator.hasNext()) {
            Build build = iterator.next();
            if (!world.isChunkLoaded(build.base.getX() >> 4, build.base.getZ() >> 4)) {
                continue;
            }
            int y = build.layer;
            int leanX = (int) Math.round(Math.sin(y * 0.28) * 1.6);
            int leanZ = (int) Math.round(Math.cos(y * 0.21) * 1.6) - 2;
            BlockPos center = build.base.add(leanX, y, leanZ);
            if (y >= build.height) {
                place(world, state, center, ModBlocks.SPIRE_CORE.getDefaultState());
                if (world.getBlockState(center).isOf(ModBlocks.SPIRE_CORE)) {
                    state.spires.add(center.asLong());
                    state.markDirty();
                }
                for (int i = 1; i <= 4; i++) {
                    int reach = i < 3 ? 2 : 1;
                    BlockState flesh = ModBlocks.BLIGHT_FLESH.getDefaultState();
                    place(world, state, center.add(reach, i - 1, 0), flesh);
                    place(world, state, center.add(-reach, i - 1, 0), flesh);
                    place(world, state, center.add(0, i - 1, reach), flesh);
                    place(world, state, center.add(0, i - 1, -reach), flesh);
                }
                iterator.remove();
                continue;
            }
            int radius = y < 3 ? 3 : y < build.height * 0.6 ? 2 : 1;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz <= radius * radius + 1) {
                        boolean eye = world.getRandom().nextInt(22) == 0;
                        place(world, state, center.add(dx, 0, dz),
                                (eye ? ModBlocks.BLIGHT_EYE : ModBlocks.BLIGHT_FLESH).getDefaultState());
                    }
                }
            }
            build.layer++;
        }
    }

    /** Spires only grow into empty space, so they never eat through a base. */
    private static void place(ServerWorld world, InfectionState state, BlockPos pos, BlockState block) {
        BlockState current = world.getBlockState(pos);
        if (current.isAir() || current.isReplaceable() && current.getFluidState().isEmpty()) {
            InfectionManager.replace(world, state, pos, current, block);
        }
    }

    public static void removeSpire(ServerWorld world, BlockPos pos) {
        InfectionState state = InfectionState.get(world);
        if (state.spires.rem(pos.asLong())) {
            state.markDirty();
        }
    }

    /** Every second night each player near a spire is attacked. */
    private static void wave(ServerWorld world, InfectionState state) {
        long day = world.getTimeOfDay() / DAY;
        long hour = world.getTimeOfDay() % DAY;
        if (hour < 13500 || hour > 18000 || day - state.lastWaveDay < 2) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            BlockPos nearest = null;
            for (long spire : state.spires) {
                BlockPos pos = BlockPos.fromLong(spire);
                if (pos.isWithinDistance(player.getBlockPos(), 220.0) && (nearest == null
                        || pos.getSquaredDistance(player.getBlockPos())
                        < nearest.getSquaredDistance(player.getBlockPos()))) {
                    nearest = pos;
                }
            }
            if (nearest == null || player.isSpectator()) {
                continue;
            }
            double angle = Math.atan2(nearest.getZ() - player.getZ(), nearest.getX() - player.getX());
            BlockPos from = player.getBlockPos().add(
                    (int) (Math.cos(angle) * 26.0), 0, (int) (Math.sin(angle) * 26.0));
            BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, from, 0, 8, 4, player);
            BlightSpawner.spawnNear(world, ModEntities.STRIDER, from, 0, 8, 2, player);
            BlightSpawner.spawnNear(world, ModEntities.SPITTER, from, 0, 8, 2, player);
            BlightSpawner.spawnNear(world, ModEntities.REAPER, from, 0, 8, 1, player);
            player.sendMessage(Text.translatable("message.astralblight.wave"), true);
            player.playSound(ModSounds.HIVE_HORN, SoundCategory.HOSTILE, 1.0F, 1.0F);
            state.lastWaveDay = day;
            state.markDirty();
        }
    }
}
