package io.github.kob1er.astralblight.infection;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * World-wide spreading once the hive is awake. A front grows from the origin, and every
 * chunk behind it is converted when a player is near enough to have it loaded.
 */
final class GlobalSpread {
    private static final int VIEW = 10;
    private static final List<int[]> OFFSETS = offsets();

    private static long chunk;
    private static int column = -1;

    private GlobalSpread() {
    }

    static void reset() {
        column = -1;
    }

    static void tick(ServerWorld world, InfectionState state) {
        // About a third of a block per second.
        state.front += 0.018;
        if (world.getTime() % 100 == 0) {
            state.markDirty();
        }
        int budget = state.surge > 0 ? state.speed * 3 : state.speed * 3 / 2;
        while (budget > 0) {
            if (column < 0 || !loaded(world, chunk)) {
                if (!next(world, state)) {
                    return;
                }
            }
            int startX = ChunkPos.getPackedX(chunk) << 4;
            int startZ = ChunkPos.getPackedZ(chunk) << 4;
            while (budget > 0 && column < 256) {
                InfectionManager.infectColumn(world, state, startX + column % 16, startZ + column / 16);
                column++;
                budget--;
            }
            if (column >= 256) {
                state.done.add(chunk);
                state.markDirty();
                column = -1;
            }
        }
    }

    /** Picks the unfinished loaded chunk that is nearest to any player. */
    private static boolean next(ServerWorld world, InfectionState state) {
        BlockPos origin = BlockPos.fromLong(state.origin);
        for (int[] offset : OFFSETS) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                int x = player.getChunkPos().x + offset[0];
                int z = player.getChunkPos().z + offset[1];
                long candidate = ChunkPos.toLong(x, z);
                if (!state.done.contains(candidate) && loaded(world, candidate)
                        && Math.hypot((x << 4) + 8 - origin.getX(), (z << 4) + 8 - origin.getZ()) <= state.front) {
                    chunk = candidate;
                    column = 0;
                    return true;
                }
            }
        }
        column = -1;
        return false;
    }

    private static boolean loaded(ServerWorld world, long position) {
        return world.isChunkLoaded(ChunkPos.getPackedX(position), ChunkPos.getPackedZ(position));
    }

    private static List<int[]> offsets() {
        List<int[]> offsets = new ArrayList<>();
        for (int x = -VIEW; x <= VIEW; x++) {
            for (int z = -VIEW; z <= VIEW; z++) {
                offsets.add(new int[]{x, z});
            }
        }
        offsets.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        return offsets;
    }
}
