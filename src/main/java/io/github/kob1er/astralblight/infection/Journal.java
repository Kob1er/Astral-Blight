package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.registry.ModBlockTags;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Original blocks, split into one save file per 8x8 chunks, so that a world-wide
 * blight only rewrites the parts that changed.
 */
final class Journal extends PersistentState {
    private final Long2ObjectLinkedOpenHashMap<Long2ObjectLinkedOpenHashMap<BlockState>> chunks =
            new Long2ObjectLinkedOpenHashMap<>();

    private static Journal region(ServerWorld world, long region) {
        String id = "astralblight_journal_" + ChunkPos.getPackedX(region) + "_" + ChunkPos.getPackedZ(region);
        return world.getPersistentStateManager().getOrCreate(Journal::fromNbt, Journal::new, id);
    }

    /** Remembers the first block that was at a position. */
    static void record(ServerWorld world, InfectionState state, BlockPos pos, BlockState original) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        long key = ChunkPos.toLong(chunkX >> 3, chunkZ >> 3);
        Journal journal = region(world, key);
        BlockState previous = journal.chunks
                .computeIfAbsent(ChunkPos.toLong(chunkX, chunkZ), chunk -> new Long2ObjectLinkedOpenHashMap<>())
                .putIfAbsent(pos.asLong(), original);
        if (previous == null) {
            journal.markDirty();
            state.journalRegions.add(key);
            state.journalCount++;
            state.markDirty();
        }
    }

    /** Removes and returns the remembered block of one position, or null. */
    static BlockState take(ServerWorld world, InfectionState state, BlockPos pos) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        long key = ChunkPos.toLong(chunkX >> 3, chunkZ >> 3);
        if (!state.journalRegions.contains(key)) {
            return null;
        }
        Journal journal = region(world, key);
        var chunk = journal.chunks.get(ChunkPos.toLong(chunkX, chunkZ));
        BlockState original = chunk == null ? null : chunk.remove(pos.asLong());
        if (original != null) {
            state.journalCount--;
            journal.markDirty();
            state.markDirty();
        }
        return original;
    }

    /** Puts back up to {@code budget} blocks in loaded chunks, starting nearest to players. */
    static void restore(ServerWorld world, InfectionState state, int budget) {
        List<ServerPlayerEntity> players = world.getPlayers();
        List<Long> regionOrder = new ArrayList<>(state.journalRegions.size());
        var regionIt = state.journalRegions.iterator();
        while (regionIt.hasNext()) {
            regionOrder.add(regionIt.nextLong());
        }
        if (!players.isEmpty() && regionOrder.size() > 1) {
            regionOrder.sort(Comparator.comparingDouble(r -> regionDistSq(r, players)));
        }

        for (long regionKey : regionOrder) {
            if (budget <= 0) {
                break;
            }
            Journal journal = region(world, regionKey);
            List<Long> loadedChunks = new ArrayList<>();
            var keyIt = journal.chunks.keySet().iterator();
            while (keyIt.hasNext()) {
                long ck = keyIt.nextLong();
                if (world.isChunkLoaded(ChunkPos.getPackedX(ck), ChunkPos.getPackedZ(ck))) {
                    loadedChunks.add(ck);
                }
            }
            if (!players.isEmpty() && loadedChunks.size() > 1) {
                loadedChunks.sort(Comparator.comparingDouble(ck -> chunkDistSq(ck, players)));
            }

            boolean regionChanged = false;
            for (long chunkKey : loadedChunks) {
                if (budget <= 0) {
                    break;
                }
                var blockMap = journal.chunks.get(chunkKey);
                if (blockMap == null) {
                    continue;
                }
                var blocks = blockMap.long2ObjectEntrySet().iterator();
                while (budget > 0 && blocks.hasNext()) {
                    var entry = blocks.next();
                    BlockPos pos = BlockPos.fromLong(entry.getLongKey());
                    BlockState now = world.getBlockState(pos);
                    BlockState orig = entry.getValue();
                    boolean wasClearedProp = orig.isIn(ModBlockTags.VEGETATION)
                            || orig.isOf(Blocks.TORCH) || orig.isOf(Blocks.WALL_TORCH)
                            || orig.isOf(Blocks.LANTERN) || orig.isOf(Blocks.VINE);
                    if (InfectionManager.isBlight(now) || (now.isAir() && wasClearedProp)) {
                        InfectionManager.put(world, pos, orig);
                    }
                    blocks.remove();
                    state.journalCount--;
                    budget--;
                    regionChanged = true;
                }
                if (blockMap.isEmpty()) {
                    journal.chunks.remove(chunkKey);
                    regionChanged = true;
                }
            }
            if (regionChanged) {
                journal.markDirty();
                state.markDirty();
            }
            if (journal.chunks.isEmpty()) {
                state.journalRegions.remove(regionKey);
                state.markDirty();
            }
        }
    }

    private static double regionDistSq(long regionKey, List<ServerPlayerEntity> players) {
        double cx = (ChunkPos.getPackedX(regionKey) << 7) + 64.0;
        double cz = (ChunkPos.getPackedZ(regionKey) << 7) + 64.0;
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity p : players) {
            double dx = p.getX() - cx;
            double dz = p.getZ() - cz;
            double d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    private static double chunkDistSq(long chunkKey, List<ServerPlayerEntity> players) {
        double cx = (ChunkPos.getPackedX(chunkKey) << 4) + 8.0;
        double cz = (ChunkPos.getPackedZ(chunkKey) << 4) + 8.0;
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity p : players) {
            double dx = p.getX() - cx;
            double dz = p.getZ() - cz;
            double d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        NbtList list = new NbtList();
        for (var chunk : chunks.long2ObjectEntrySet()) {
            long[] positions = new long[chunk.getValue().size()];
            int[] states = new int[positions.length];
            int i = 0;
            for (var entry : chunk.getValue().long2ObjectEntrySet()) {
                positions[i] = entry.getLongKey();
                states[i] = palette.computeIfAbsent(entry.getValue(), block -> palette.size());
                i++;
            }
            NbtCompound tag = new NbtCompound();
            tag.putLong("chunk", chunk.getLongKey());
            tag.putLongArray("positions", positions);
            tag.putIntArray("states", states);
            list.add(tag);
        }
        NbtList paletteList = new NbtList();
        for (BlockState block : palette.keySet()) {
            paletteList.add(NbtHelper.fromBlockState(block));
        }
        nbt.put("palette", paletteList);
        nbt.put("chunks", list);
        return nbt;
    }

    private static Journal fromNbt(NbtCompound nbt) {
        Journal journal = new Journal();
        List<BlockState> palette = new ArrayList<>();
        NbtList paletteList = nbt.getList("palette", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < paletteList.size(); i++) {
            palette.add(NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), paletteList.getCompound(i)));
        }
        NbtList list = nbt.getList("chunks", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound tag = list.getCompound(i);
            long[] positions = tag.getLongArray("positions");
            int[] states = tag.getIntArray("states");
            Long2ObjectLinkedOpenHashMap<BlockState> chunk = new Long2ObjectLinkedOpenHashMap<>();
            for (int j = 0; j < positions.length; j++) {
                chunk.put(positions[j], palette.get(states[j]));
            }
            journal.chunks.put(tag.getLong("chunk"), chunk);
        }
        return journal;
    }
}
