package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.block.PylonBlock;
import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.registry.BlightVariants;
import io.github.kob1er.astralblight.registry.ModBlockTags;
import io.github.kob1er.astralblight.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.state.property.Properties;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class InfectionManager {
    public static final int RADIUS_LIMIT = 128;
    private static final int INTERVAL_TICKS = 10;
    private static final int LAYERS = 3;
    private static final int SCAN_DEPTH = 40;
    private static final int MAX_PER_COLUMN = 96;
    private static final int EDGE_BLOCKS = 24;
    private static final int COAL_TICKS = 6000;
    private static final int CRYSTAL_TICKS = 18000;
    private static final int MAX_FUEL_TICKS = 72000;
    private static final int COAL_RADIUS = 16;
    private static final int CRYSTAL_RADIUS = 32;
    private static final int BIO_GRID_RADIUS = 3;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    /** Column offsets from a focus, sorted by distance, so the cursor grows the radius. */
    private static final int[][] OFFSETS = buildOffsets();

    private static boolean wasSleeping;
    private static long lastTime = -1;

    private InfectionManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(InfectionManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            GlobalSpread.reset();
            wasSleeping = false;
            lastTime = -1;
        });
    }

    public static void start(ServerWorld world, BlockPos center, int radius) {
        InfectionState state = InfectionState.get(world);
        state.foci.add(new InfectionState.Focus(center.getX(), center.getZ(), 0, radius));
        state.purified = false;
        state.mode = InfectionState.Mode.SPREADING;
        state.markDirty();
    }

    public static void setMode(ServerWorld world, InfectionState.Mode mode) {
        InfectionState state = InfectionState.get(world);
        state.mode = mode;
        if (mode == InfectionState.Mode.SPREADING) {
            state.purified = false;
        }
        if (mode == InfectionState.Mode.RESTORING) {
            BlightSpawner.purgeMonsters(world, true);
            BlockPos core = motherCore(world);
            if (core != null) {
                if (world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)) {
                    OrbitalSiegeManager.vaporizeCore(world, core);
                    state.pendingCoreRemoval = false;
                } else {
                    state.pendingCoreRemoval = true;
                }
            }
            state.foci.clear();
            state.waiting.clear();
            state.pylons.values().forEach(pylon -> pylon.skipped.clear());
            state.hive = false;
            state.shower = 0;
            state.surge = 0;
            state.done.clear();
            state.spires.clear();
            state.infectedVillages.clear();
            state.checkedVillages.clear();
            InfectedVillageManager.clearQueues();
            // Otherwise a later /blight start would wake the hive at once.
            state.impactTime = -1;
            GlobalSpread.reset();
        }
        state.markDirty();
    }

    public static void setSpeed(ServerWorld world, int speed) {
        InfectionState state = InfectionState.get(world);
        state.speed = speed;
        state.markDirty();
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        migrateJournal(world, state);
        detectSleep(world, state);
        if (world.getTime() % 20 == 0) {
            tickPylons(world, state);
            if (state.pendingCoreRemoval) {
                BlockPos core = motherCore(world);
                if (core == null) {
                    state.pendingCoreRemoval = false;
                    state.markDirty();
                } else if (world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)) {
                    OrbitalSiegeManager.vaporizeCore(world, core);
                    state.pendingCoreRemoval = false;
                    state.markDirty();
                }
            }
        }
        boolean step = world.getTime() % INTERVAL_TICKS == 0;
        if (state.mode == InfectionState.Mode.SPREADING) {
            if (state.surge > 0) {
                state.surge--;
            }
            if (step) {
                spread(world, state);
            }
            if (state.hive) {
                GlobalSpread.tick(world, state);
            }
        } else if ((state.mode == InfectionState.Mode.RESTORING || (state.purified && !state.journalRegions.isEmpty())) && world.getTime() % 2 == 0) {
            Journal.restore(world, state, Math.max(800, state.speed * 100));
            if (state.journalRegions.isEmpty()) {
                state.mode = InfectionState.Mode.PAUSED;
                state.markDirty();
            }
        }
    }

    /** Saves from before 0.9.0 kept every original block in one place. */
    private static void migrateJournal(ServerWorld world, InfectionState state) {
        if (state.journal.isEmpty()) {
            return;
        }
        for (var chunk : state.journal.values()) {
            for (var entry : chunk.long2ObjectEntrySet()) {
                Journal.record(world, state, BlockPos.fromLong(entry.getLongKey()), entry.getValue());
            }
        }
        state.journal.clear();
        state.markDirty();
    }

    /** The clock jumping right after somebody slept means the night was skipped. */
    private static void detectSleep(ServerWorld world, InfectionState state) {
        long time = world.getTimeOfDay();
        if (wasSleeping && lastTime >= 0 && time - lastTime > 200) {
            surge(world);
        }
        wasSleeping = world.getPlayers().stream().anyMatch(ServerPlayerEntity::isSleeping);
        lastTime = time;
    }

    /** A big jump forward, as happens overnight. */
    public static void surge(ServerWorld world) {
        InfectionState state = InfectionState.get(world);
        if (state.mode != InfectionState.Mode.SPREADING || !state.hive && state.foci.isEmpty()) {
            return;
        }
        state.surge = Math.max(state.surge, 1200);
        if (state.hive) {
            state.front += 300.0;
        }
        state.markDirty();
        for (ServerPlayerEntity player : world.getPlayers()) {
            player.sendMessage(Text.translatable("message.astralblight.surge"), false);
            player.playSound(ModSounds.HIVE_AWAKEN, SoundCategory.AMBIENT, 0.8F, 1.3F);
        }
    }

    private static void spread(ServerWorld world, InfectionState state) {
        int budget = state.speed * (state.surge > 0 ? 8 : 1);

        // Catch up on columns whose chunks have been loaded since they were skipped.
        var iterator = state.waiting.long2ObjectEntrySet().iterator();
        while (budget > 0 && iterator.hasNext()) {
            var entry = iterator.next();
            if (!isLoaded(world, entry.getLongKey())) {
                continue;
            }
            LongArrayList columns = entry.getValue();
            while (budget > 0 && !columns.isEmpty()) {
                long column = columns.removeLong(columns.size() - 1);
                infectColumn(world, state, ChunkPos.getPackedX(column), ChunkPos.getPackedZ(column));
                budget--;
            }
            if (columns.isEmpty()) {
                iterator.remove();
            }
            state.markDirty();
        }

        while (budget > 0) {
            InfectionState.Focus focus = nextFocus(state);
            if (focus == null) {
                return;
            }
            int[] offset = OFFSETS[focus.cursor++];
            int x = focus.x + offset[0];
            int z = focus.z + offset[1];
            long chunk = ChunkPos.toLong(x >> 4, z >> 4);
            if (isLoaded(world, chunk)) {
                infectColumn(world, state, x, z);
            } else {
                state.waiting.computeIfAbsent(chunk, key -> new LongArrayList()).add(ChunkPos.toLong(x, z));
            }
            budget--;
            state.markDirty();
        }
    }

    /** The unfinished focus with the smallest radius, or null if all are done. */
    private static InfectionState.Focus nextFocus(InfectionState state) {
        InfectionState.Focus best = null;
        for (InfectionState.Focus focus : state.foci) {
            if (focus.cursor >= OFFSETS.length) {
                continue;
            }
            int[] offset = OFFSETS[focus.cursor];
            if (offset[0] * offset[0] + offset[1] * offset[1] > focus.radius * focus.radius) {
                continue;
            }
            if (best == null || focus.cursor < best.cursor) {
                best = focus;
            }
        }
        return best;
    }

    static void infectColumn(ServerWorld world, InfectionState state, int x, int z) {
        InfectionState.Pylon shield = coveringPylon(state, x, z);
        if (shield != null) {
            shield.skipped.add(ChunkPos.toLong(x, z));
            return;
        }
        if (coveredByBioGrid(state, x, z)) {
            return;
        }
        int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
        int bottom = Math.max(world.getBottomY(), top - SCAN_DEPTH);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        // Natural ground is converted a few layers deep, and further wherever a neighbouring
        // column is lower, so that the sides of slopes and cliffs are covered too.
        int exposed = top;
        for (Direction side : Direction.Type.HORIZONTAL) {
            int nx = x + side.getOffsetX();
            int nz = z + side.getOffsetZ();
            if (world.isChunkLoaded(nx >> 4, nz >> 4)) {
                exposed = Math.min(exposed, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, nx, nz) - 1);
            }
        }
        int ground = 0;
        int total = 0;
        for (int y = top; y >= bottom && (ground < LAYERS || y > exposed) && total < MAX_PER_COLUMN; y--) {
            pos.set(x, y, z);
            BlockState current = world.getBlockState(pos);
            if (current.isAir()) {
                continue;
            }
            if (isBlightedGround(current)) {
                // Already taken, but there may still be something clean underneath.
                cleanPlants(world, state, pos);
                ground++;
                continue;
            }
            if (isBlight(current)) {
                continue;
            }
            if (current.isOf(Blocks.WATER) || isUnderwaterPlant(current)) {
                BlockState ichor = current.isOf(Blocks.WATER)
                        ? ModBlocks.ICHOR.getDefaultState().with(Properties.LEVEL_15, current.get(Properties.LEVEL_15))
                        : ModBlocks.ICHOR.getDefaultState();
                replace(world, state, pos, current, ichor);
                total++;
                continue;
            }
            // Vines die and lights go out. Plants on the ground are handled with the ground.
            if (current.isOf(Blocks.VINE) || current.isOf(Blocks.TORCH) || current.isOf(Blocks.WALL_TORCH)
                    || current.isOf(Blocks.LANTERN)) {
                replace(world, state, pos, current, Blocks.AIR.getDefaultState());
                continue;
            }
            BlockState tree = treeTargetFor(current);
            if (tree != null) {
                replace(world, state, pos, current, tree);
                continue;
            }
            BlockState natural = targetFor(current);
            if (natural != null) {
                replace(world, state, pos, current, natural);
                ground++;
                total++;
                cleanPlants(world, state, pos);
                int roll = world.getRandom().nextInt(200);
                if (roll == 0) {
                    grow(world, state, pos, ModBlocks.ASTRAL_CRYSTAL_CLUSTER);
                } else if (roll <= 5) {
                    grow(world, state, pos, ModBlocks.SPORE_GROWTH);
                } else if (roll <= 8) {
                    grow(world, state, pos, ModBlocks.FRUIT_SAC);
                }
                continue;
            }
            BlockState variant = BlightVariants.of(world, pos, current);
            if (variant != null) {
                replace(world, state, pos, current, variant);
                total++;
            }
        }
    }

    /**
     * Sets a block, carrying the contents of a chest or furnace over to the new one
     * instead of letting them spill out.
     */
    static void put(ServerWorld world, BlockPos pos, BlockState replacement) {
        if (!world.getBlockState(pos).hasBlockEntity()
                || !(world.getBlockEntity(pos) instanceof Inventory old)) {
            world.setBlockState(pos, replacement, FLAGS);
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < old.size(); slot++) {
            items.add(old.getStack(slot).copy());
        }
        old.clear();
        world.setBlockState(pos, replacement, FLAGS);
        BlockEntity next = world.getBlockEntity(pos);
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (next instanceof Inventory inventory && slot < inventory.size()) {
                inventory.setStack(slot, stack);
            } else {
                Block.dropStack(world, pos, stack);
            }
        }
        if (next != null) {
            next.markDirty();
        }
    }

    /** Replaces vanilla plants standing on a blighted block. */
    private static void cleanPlants(ServerWorld world, InfectionState state, BlockPos ground) {
        BlockPos.Mutable pos = ground.mutableCopy().move(Direction.UP);
        for (int height = 0; height < 16; height++) {
            BlockState plant = world.getBlockState(pos);
            if (!plant.isIn(ModBlockTags.VEGETATION)) {
                return;
            }
            BlockState replacement = height == 0 && plant.isIn(ModBlockTags.BECOMES_GRASS)
                    ? ModBlocks.BLIGHTED_GRASS.getDefaultState()
                    : Blocks.AIR.getDefaultState();
            replace(world, state, pos, plant, replacement);
            pos.move(Direction.UP);
        }
    }

    public static boolean fuelPylon(ServerWorld world, BlockPos pos, boolean crystal) {
        InfectionState state = InfectionState.get(world);
        InfectionState.Pylon pylon = state.pylons.computeIfAbsent(pos.asLong(), key -> new InfectionState.Pylon());
        if ((crystal ? pylon.crystal : pylon.coal) >= MAX_FUEL_TICKS) {
            return false;
        }
        if (crystal) {
            pylon.crystal += CRYSTAL_TICKS;
        } else {
            pylon.coal += COAL_TICKS;
        }
        state.markDirty();
        return true;
    }

    public static int pylonRadius(ServerWorld world, BlockPos pos) {
        InfectionState.Pylon pylon = InfectionState.get(world).pylons.get(pos.asLong());
        return pylon == null ? 0 : radiusOf(pylon);
    }

    /** Fuel left, in minutes rounded up. */
    public static int pylonMinutes(ServerWorld world, BlockPos pos) {
        InfectionState.Pylon pylon = InfectionState.get(world).pylons.get(pos.asLong());
        return pylon == null ? 0 : (pylon.coal + pylon.crystal + 1199) / 1200;
    }

    public static void addBioGrid(ServerWorld world, BlockPos pos) {
        InfectionState state = InfectionState.get(world);
        if (state.bioGrids.add(pos.asLong())) {
            state.markDirty();
        }
    }

    public static void removeBioGrid(ServerWorld world, BlockPos pos) {
        InfectionState state = InfectionState.get(world);
        if (state.bioGrids.remove(pos.asLong())) {
            state.markDirty();
        }
    }

    private static boolean coveredByBioGrid(InfectionState state, int x, int z) {
        if (state.bioGrids.isEmpty()) {
            return false;
        }
        int r2 = BIO_GRID_RADIUS * BIO_GRID_RADIUS;
        var it = state.bioGrids.iterator();
        while (it.hasNext()) {
            long packed = it.nextLong();
            int dx = x - BlockPos.unpackLongX(packed);
            int dz = z - BlockPos.unpackLongZ(packed);
            if (dx * dx + dz * dz <= r2) {
                return true;
            }
        }
        return false;
    }

    public static void removePylon(ServerWorld world, BlockPos pos) {
        InfectionState state = InfectionState.get(world);
        InfectionState.Pylon pylon = state.pylons.remove(pos.asLong());
        if (pylon != null) {
            release(state, pylon);
            state.markDirty();
        }
    }

    private static int radiusOf(InfectionState.Pylon pylon) {
        if (pylon.crystal > 0) {
            return CRYSTAL_RADIUS;
        }
        return pylon.coal > 0 ? COAL_RADIUS : 0;
    }

    private static InfectionState.Pylon coveringPylon(InfectionState state, int x, int z) {
        for (var entry : state.pylons.long2ObjectEntrySet()) {
            BlockPos pos = BlockPos.fromLong(entry.getLongKey());
            int radius = radiusOf(entry.getValue());
            int dx = x - pos.getX();
            int dz = z - pos.getZ();
            if (radius > 0 && dx * dx + dz * dz <= radius * radius) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static void release(InfectionState state, InfectionState.Pylon pylon) {
        for (long column : pylon.skipped) {
            long chunk = ChunkPos.toLong(ChunkPos.getPackedX(column) >> 4, ChunkPos.getPackedZ(column) >> 4);
            state.waiting.computeIfAbsent(chunk, key -> new LongArrayList()).add(column);
        }
        pylon.skipped.clear();
    }

    /** Runs once a second. Fuel only burns while the pylon's chunk is loaded. */
    private static void tickPylons(ServerWorld world, InfectionState state) {
        var iterator = state.pylons.long2ObjectEntrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            BlockPos pos = BlockPos.fromLong(entry.getLongKey());
            if (!isLoaded(world, ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4))) {
                continue;
            }
            InfectionState.Pylon pylon = entry.getValue();
            BlockState block = world.getBlockState(pos);
            int before = radiusOf(pylon);
            if (pylon.crystal > 0) {
                pylon.crystal = Math.max(0, pylon.crystal - 20);
            } else {
                pylon.coal = Math.max(0, pylon.coal - 20);
            }
            int after = block.isOf(ModBlocks.PYLON) ? radiusOf(pylon) : 0;
            if (after < before) {
                release(state, pylon);
            }
            state.markDirty();
            if (after == 0) {
                iterator.remove();
                if (block.isOf(ModBlocks.PYLON)) {
                    world.setBlockState(pos, block.with(PylonBlock.LIT, false));
                }
                continue;
            }
            showBorder(world, pos, after);
        }
    }

    private static void showBorder(ServerWorld world, BlockPos pos, int radius) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            for (int i = 0; i < radius * 2; i++) {
                double angle = Math.PI * i / radius;
                world.spawnParticles(player, ParticleTypes.END_ROD, false,
                        pos.getX() + 0.5 + Math.cos(angle) * radius,
                        player.getY() + 0.5,
                        pos.getZ() + 0.5 + Math.sin(angle) * radius,
                        1, 0.0, 0.2, 0.0, 0.0);
            }
        }
    }

    static void replace(ServerWorld world, InfectionState state, BlockPos pos,
                        BlockState original, BlockState replacement) {
        Journal.record(world, state, pos, original);
        put(world, pos, replacement);
    }

    /** Puts a growth on a blighted block if there is air above it. */
    static void grow(ServerWorld world, InfectionState state, BlockPos ground, Block growth) {
        BlockPos above = ground.up();
        BlockState current = world.getBlockState(above);
        BlockState below = world.getBlockState(ground);
        if (!current.isAir()
                || !below.isOf(ModBlocks.BLIGHTED_SOIL) && !below.isOf(ModBlocks.BLIGHTED_SLATE)) {
            return;
        }
        replace(world, state, above, current, growth.getDefaultState());
    }

    /** 0 outside the blight, 1 inside, fading over the edge. */
    public static float intensity(InfectionState state, double x, double z) {
        if (coveringPylon(state, (int) Math.floor(x), (int) Math.floor(z)) != null) {
            return 0.0F;
        }
        double best = 0.0;
        if (state.hive) {
            BlockPos origin = BlockPos.fromLong(state.origin);
            double distance = Math.hypot(x - origin.getX(), z - origin.getZ());
            best = Math.max(0.0, Math.min(1.0, 1.0 - (distance - state.front) / EDGE_BLOCKS));
        }
        for (InfectionState.Focus focus : state.foci) {
            if (focus.cursor == 0) {
                continue;
            }
            int[] offset = OFFSETS[Math.min(focus.cursor, OFFSETS.length - 1)];
            double radius = Math.sqrt(offset[0] * offset[0] + offset[1] * offset[1]);
            double distance = Math.hypot(x - focus.x, z - focus.z);
            best = Math.max(best, Math.min(1.0, 1.0 - (distance - radius) / EDGE_BLOCKS));
        }
        return (float) Math.max(0.0, best);
    }

    /** Keeps fruit coming back, so that carriers never starve. */
    public static void sprout(ServerWorld world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return;
        }
        BlockPos ground = new BlockPos(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        grow(world, InfectionState.get(world), ground, ModBlocks.FRUIT_SAC);
    }

    /**
     * Burns the blight out of one block, putting back what was there if it is remembered.
     * Cores and crystals survive.
     */
    public static boolean cleanse(ServerWorld world, BlockPos pos) {
        BlockState current = world.getBlockState(pos);
        if (!isBlight(current) || current.isOf(ModBlocks.SPIRE_CORE)
                || current.isOf(ModBlocks.ASTRAL_CRYSTAL_CLUSTER)) {
            return false;
        }
        BlockState original = Journal.take(world, InfectionState.get(world), pos);
        BlockState replacement;
        if (original != null && !isBlight(original)) {
            replacement = original;
        } else if (current.isOf(ModBlocks.BLIGHTED_SOIL) || current.isOf(ModBlocks.BLIGHT_FLESH)) {
            replacement = Blocks.COARSE_DIRT.getDefaultState();
        } else if (current.isOf(ModBlocks.BLIGHTED_SLATE)) {
            replacement = Blocks.STONE.getDefaultState();
        } else if (current.isOf(ModBlocks.BLIGHTED_LOG)) {
            replacement = Blocks.BASALT.getDefaultState();
        } else if (current.isOf(BlightVariants.MASS)) {
            replacement = Blocks.COBBLESTONE.getDefaultState();
        } else if (current.isOf(BlightVariants.CHEST)) {
            replacement = Blocks.CHEST.getDefaultState();
        } else if (current.isOf(BlightVariants.FURNACE)) {
            replacement = Blocks.FURNACE.getDefaultState();
        } else if (current.isOf(ModBlocks.ICHOR)) {
            replacement = current.getFluidState().isStill() ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
        } else {
            replacement = Blocks.AIR.getDefaultState();
        }
        put(world, pos, replacement);
        return true;
    }

    /** True if a fair part of the surface around is already blighted. */
    public static boolean blightNearby(ServerWorld world, BlockPos center) {
        int found = 0;
        for (int i = 0; i < 40; i++) {
            int x = center.getX() + world.getRandom().nextBetween(-24, 24);
            int z = center.getZ() + world.getRandom().nextBetween(-24, 24);
            if (world.isChunkLoaded(x >> 4, z >> 4) && isBlight(world.getBlockState(new BlockPos(
                    x, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) - 1, z)))) {
                found++;
            }
        }
        return found >= 4;
    }

    /** Where the Mother Core is, or will wake up. Null before any meteorite. */
    public static BlockPos motherCore(ServerWorld world) {
        InfectionState state = InfectionState.get(world);
        if (state.hive) {
            return BlockPos.fromLong(state.origin);
        }
        return state.crater == Long.MIN_VALUE ? null : BlockPos.fromLong(state.crater);
    }

    private static BlockState treeTargetFor(BlockState state) {
        if (state.isIn(BlockTags.LOGS)) {
            BlockState log = ModBlocks.BLIGHTED_LOG.getDefaultState();
            return state.contains(PillarBlock.AXIS)
                    ? log.with(PillarBlock.AXIS, state.get(PillarBlock.AXIS))
                    : log;
        }
        if (state.isIn(BlockTags.LEAVES)) {
            return ModBlocks.BLIGHTED_LEAVES.getDefaultState();
        }
        return null;
    }

    private static BlockState targetFor(BlockState state) {
        if (state.hasBlockEntity()) {
            return null;
        }
        if (state.isIn(ModBlockTags.BECOMES_SOIL)) {
            return ModBlocks.BLIGHTED_SOIL.getDefaultState();
        }
        if (state.isIn(ModBlockTags.BECOMES_SLATE)) {
            return ModBlocks.BLIGHTED_SLATE.getDefaultState();
        }
        return null;
    }

    private static boolean isBlightedGround(BlockState state) {
        return state.isOf(ModBlocks.BLIGHTED_SOIL)
                || state.isOf(ModBlocks.BLIGHTED_SLATE)
                || state.isOf(ModBlocks.BLIGHT_FLESH)
                || state.isOf(ModBlocks.BLIGHT_EYE);
    }

    private static boolean isGrowth(BlockState state) {
        return state.isOf(ModBlocks.SPORE_GROWTH)
                || state.isOf(ModBlocks.ASTRAL_CRYSTAL_CLUSTER)
                || state.isOf(ModBlocks.BLIGHTED_GRASS)
                || state.isOf(ModBlocks.FRUIT_SAC);
    }

    private static boolean isBlightedTree(BlockState state) {
        return state.isOf(ModBlocks.BLIGHTED_LOG) || state.isOf(ModBlocks.BLIGHTED_LEAVES);
    }

    private static boolean isUnderwaterPlant(BlockState state) {
        return state.isOf(Blocks.SEAGRASS) || state.isOf(Blocks.TALL_SEAGRASS)
                || state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT)
                || state.isOf(Blocks.BUBBLE_COLUMN);
    }

    static boolean isBlight(BlockState state) {
        return BlightVariants.isVariant(state) || state.isOf(ModBlocks.SPIRE_CORE)
                || state.isOf(ModBlocks.ICHOR) || isBlightedGround(state)
                || isGrowth(state) || isBlightedTree(state);
    }

    private static boolean isLoaded(ServerWorld world, long chunk) {
        return world.isChunkLoaded(ChunkPos.getPackedX(chunk), ChunkPos.getPackedZ(chunk));
    }

    private static int[][] buildOffsets() {
        List<int[]> offsets = new ArrayList<>();
        for (int x = -RADIUS_LIMIT; x <= RADIUS_LIMIT; x++) {
            for (int z = -RADIUS_LIMIT; z <= RADIUS_LIMIT; z++) {
                if (x * x + z * z <= RADIUS_LIMIT * RADIUS_LIMIT) {
                    offsets.add(new int[]{x, z});
                }
            }
        }
        offsets.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        return offsets.toArray(new int[0][]);
    }
}
