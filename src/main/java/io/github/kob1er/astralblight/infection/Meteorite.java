package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/** Builds the impact site: the pit, scorched forest, giant ribs, veins and the heart. */
final class Meteorite {
    private static final int RADIUS = 14;
    private static final int DEPTH = 9;
    private static final int SCORCH = 9;
    private static final int VEIN_LENGTH = 22;
    private static final int AREA = RADIUS + VEIN_LENGTH + 3;
    private static final int CLEAR_HEIGHT = 30;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private final ServerWorld world;
    private final InfectionState state;
    private final Random random;
    private final int x;
    private final int z;
    private final int y;
    private final double phase;

    private Meteorite(ServerWorld world, InfectionState state, int x, int z) {
        this.world = world;
        this.state = state;
        this.random = world.getRandom();
        this.x = x;
        this.z = z;
        this.y = Math.max(groundY(world, x, z), world.getBottomY() + DEPTH + 4);
        this.phase = random.nextDouble() * Math.PI * 2.0;
    }

    /** Generates and loads the chunks around the impact point. */
    static void loadArea(ServerWorld world, int x, int z) {
        for (int cx = (x - AREA) >> 4; cx <= (x + AREA) >> 4; cx++) {
            for (int cz = (z - AREA) >> 4; cz <= (z + AREA) >> 4; cz++) {
                world.getChunk(cx, cz);
            }
        }
    }

    static int groundY(ServerWorld world, int x, int z) {
        BlockPos.Mutable pos = new BlockPos.Mutable(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1, z);
        while (pos.getY() > world.getBottomY() + 1) {
            BlockState block = world.getBlockState(pos);
            boolean skip = block.isReplaceable()
                    || block.isIn(BlockTags.LOGS)
                    || block.isIn(BlockTags.LEAVES)
                    || !block.getFluidState().isEmpty();
            if (!skip) {
                break;
            }
            pos.move(0, -1, 0);
        }
        return pos.getY();
    }

    /** Returns the position of the biomass core. */
    static BlockPos carve(ServerWorld world, InfectionState state, int x, int z) {
        loadArea(world, x, z);
        Meteorite site = new Meteorite(world, state, x, z);
        site.pit();
        site.scorch();
        site.ribs();
        site.tentacles();
        site.veins();
        site.remains();
        site.spikes();
        site.ores();
        BlockPos core = site.heart();
        site.ichorPool();
        state.markDirty();
        return core;
    }

    private double edge(double angle) {
        return RADIUS + 1.8 * Math.sin(angle * 3.0 + phase) + 1.2 * Math.sin(angle * 7.0 + phase * 2.0);
    }

    /** Height of the pit floor at an offset from the centre. */
    private int floor(int dx, int dz) {
        double t = Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / edge(Math.atan2(dz, dx)));
        return y - (int) Math.round(DEPTH * (1.0 - t * t));
    }

    private void pit() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -RADIUS - 4; dx <= RADIUS + 4; dx++) {
            for (int dz = -RADIUS - 4; dz <= RADIUS + 4; dz++) {
                if (Math.sqrt(dx * dx + dz * dz) > edge(Math.atan2(dz, dx))) {
                    continue;
                }
                int floor = floor(dx, dz) - (random.nextInt(5) == 0 ? 1 : 0);
                int top = Math.min(world.getTopY(Heightmap.Type.WORLD_SURFACE, x + dx, z + dz) - 1,
                        y + CLEAR_HEIGHT);
                for (int by = top; by > floor; by--) {
                    set(pos.set(x + dx, by, z + dz), Blocks.AIR.getDefaultState());
                }
                for (int by = floor; by > floor - 2; by--) {
                    int roll = random.nextInt(10);
                    Block block = roll < 4 ? ModBlocks.BLIGHT_FLESH
                            : roll < 7 ? ModBlocks.BLIGHTED_SLATE : ModBlocks.BLIGHTED_SOIL;
                    infect(pos.set(x + dx, by, z + dz), block.getDefaultState());
                }
                if (random.nextInt(70) == 0) {
                    set(pos.set(x + dx, floor, z + dz), ModBlocks.BLIGHT_EYE.getDefaultState());
                }
            }
        }
    }

    /** A burnt ring: dead trunks, black ground and a jagged rim. */
    private void scorch() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int reach = RADIUS + SCORCH + 3;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double outside = Math.sqrt(dx * dx + dz * dz) - edge(Math.atan2(dz, dx));
                if (outside <= 0.0 || outside > SCORCH) {
                    continue;
                }
                int ground = groundY(world, x + dx, z + dz);
                int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x + dx, z + dz) - 1;
                for (int by = top; by > ground; by--) {
                    BlockState block = world.getBlockState(pos.set(x + dx, by, z + dz));
                    if (block.isIn(BlockTags.LOGS)) {
                        set(pos, Blocks.BASALT.getDefaultState());
                    } else if (block.isIn(BlockTags.LEAVES) || block.isReplaceable()
                            && block.getFluidState().isEmpty()) {
                        set(pos, Blocks.AIR.getDefaultState());
                    }
                }
                if (random.nextDouble() > 1.0 - outside / SCORCH) {
                    int roll = random.nextInt(20);
                    Block burnt = roll == 0 ? Blocks.MAGMA_BLOCK : roll < 7 ? Blocks.BASALT : Blocks.BLACKSTONE;
                    set(pos.set(x + dx, ground, z + dz), burnt.getDefaultState());
                }
                if (outside < 2.5 && random.nextInt(3) == 0) {
                    int height = 1 + random.nextInt(random.nextInt(6) == 0 ? 6 : 3);
                    for (int i = 1; i <= height; i++) {
                        set(pos.set(x + dx, ground + i, z + dz), Blocks.BLACKSTONE.getDefaultState());
                    }
                }
            }
        }
    }

    /** Huge ribs that rise from the rim and curl over the pit. */
    private void ribs() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int rib = 0; rib < 8; rib++) {
            double angle = phase + rib * Math.PI / 4.0 + (random.nextDouble() - 0.5) * 0.3;
            double height = 11.0 + random.nextInt(6);
            for (int step = 0; step <= 60; step++) {
                double t = step / 60.0;
                double radial = RADIUS + 1.0 - t * t * 10.0;
                int bx = x + (int) Math.round(Math.cos(angle) * radial);
                int bz = z + (int) Math.round(Math.sin(angle) * radial);
                int by = y - 2 + (int) Math.round(Math.sin(t * Math.PI * 0.72) * height);
                set(pos.set(bx, by, bz), Blocks.BONE_BLOCK.getDefaultState());
                if (t < 0.35) {
                    set(pos.set(bx + 1, by, bz), Blocks.BONE_BLOCK.getDefaultState());
                    set(pos.set(bx, by, bz + 1), Blocks.BONE_BLOCK.getDefaultState());
                }
            }
        }
    }

    /** Flesh stalks reaching out of the pit, each with an eye on top. */
    private void tentacles() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < 9; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int radial = random.nextBetween(5, RADIUS - 3);
            int dx = (int) Math.round(Math.cos(angle) * radial);
            int dz = (int) Math.round(Math.sin(angle) * radial);
            int length = random.nextBetween(5, 11);
            double bx = x + dx;
            double bz = z + dz;
            int by = floor(dx, dz);
            for (int step = 0; step < length; step++) {
                by++;
                if (random.nextInt(3) == 0) {
                    bx += random.nextBetween(-1, 1);
                    bz += random.nextBetween(-1, 1);
                }
                set(pos.set((int) bx, by, (int) bz), ModBlocks.BLIGHT_FLESH.getDefaultState());
                set(pos.set((int) bx, by - 1, (int) bz), ModBlocks.BLIGHT_FLESH.getDefaultState());
            }
            set(pos.set((int) bx, by + 1, (int) bz), ModBlocks.BLIGHT_EYE.getDefaultState());
        }
    }

    /** Cracks of living flesh that crawl away from the crater. */
    private void veins() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int vein = 0; vein < 12; vein++) {
            double angle = vein * Math.PI / 6.0 + random.nextDouble() * 0.4;
            double bx = x + Math.cos(angle) * edge(angle);
            double bz = z + Math.sin(angle) * edge(angle);
            int length = random.nextBetween(VEIN_LENGTH / 2, VEIN_LENGTH);
            for (int step = 0; step < length; step++) {
                angle += (random.nextDouble() - 0.5) * 0.7;
                bx += Math.cos(angle);
                bz += Math.sin(angle);
                int column = (int) Math.floor(bx);
                int row = (int) Math.floor(bz);
                infect(pos.set(column, groundY(world, column, row), row), ModBlocks.BLIGHT_FLESH.getDefaultState());
                if (step < length / 3) {
                    infect(pos.set(column + 1, groundY(world, column + 1, row), row),
                            ModBlocks.BLIGHT_FLESH.getDefaultState());
                }
            }
        }
    }

    /** Skulls, broken bones and webs on the floor of the pit. */
    private void remains() {
        for (int i = 0; i < 36; i++) {
            int dx = random.nextBetween(-RADIUS + 3, RADIUS - 3);
            int dz = random.nextBetween(-RADIUS + 3, RADIUS - 3);
            BlockPos pos = new BlockPos(x + dx, floor(dx, dz) + 1, z + dz);
            if (!world.getBlockState(pos).isAir()) {
                continue;
            }
            BlockState block = i < 9 ? Blocks.SKELETON_SKULL.getDefaultState()
                    : i < 20 ? Blocks.BONE_BLOCK.getDefaultState().with(PillarBlock.AXIS,
                    random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z)
                    : Blocks.COBWEB.getDefaultState();
            set(pos, block);
        }
    }

    /** Shards of the meteorite itself. */
    private void spikes() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < 6; i++) {
            double angle = phase + i * Math.PI / 3.0;
            int dx = (int) Math.round(Math.cos(angle) * 4.0);
            int dz = (int) Math.round(Math.sin(angle) * 4.0);
            int height = random.nextBetween(3, 7);
            for (int step = 0; step < height; step++) {
                double lean = 1.0 + step * 0.45;
                pos.set(x + (int) Math.round(Math.cos(angle) * (3.0 + lean)), floor(dx, dz) + 1 + step,
                        z + (int) Math.round(Math.sin(angle) * (3.0 + lean)));
                Block block = random.nextInt(3) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
                set(pos, block.getDefaultState());
            }
        }
    }

    private void ores() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int shards = random.nextBetween(12, 18);
        for (int i = 0; i < shards; i++) {
            int dx = random.nextBetween(-7, 7);
            int dz = random.nextBetween(-7, 7);
            set(pos.set(x + dx, floor(dx, dz), z + dz), ModBlocks.STAR_SHARD_ORE.getDefaultState());
        }
        for (int i = 0; i < 24; i++) {
            int dx = random.nextBetween(-10, 10);
            int dz = random.nextBetween(-10, 10);
            InfectionManager.grow(world, state, new BlockPos(x + dx, floor(dx, dz), z + dz),
                    i < 12 ? ModBlocks.ASTRAL_CRYSTAL_CLUSTER : ModBlocks.SPORE_GROWTH);
        }
    }

    /** A mound of flesh with eyes, and the core on top of it. */
    private BlockPos heart() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int base = y - DEPTH;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    if (Math.abs(dx) + Math.abs(dz) + dy > 3) {
                        continue;
                    }
                    Block block = dy == 1 && Math.abs(dx) + Math.abs(dz) == 2
                            ? ModBlocks.BLIGHT_EYE : ModBlocks.BLIGHT_FLESH;
                    set(pos.set(x + dx, base + dy, z + dz), block.getDefaultState());
                }
            }
        }
        BlockPos core = new BlockPos(x, base + 3, z);
        set(core, ModBlocks.BLIGHT_CORE.getDefaultState());
        return core;
    }

    /** Shallow pool of glowing ichor at the bottom of the pit, ringing the heart mound. */
    private void ichorPool() {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int surface = y - DEPTH + 1;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (dx * dx + dz * dz > 64) {
                    continue;
                }
                for (int by = y - DEPTH; by <= surface; by++) {
                    pos.set(x + dx, by, z + dz);
                    if (world.getBlockState(pos).isAir()) {
                        set(pos, ModBlocks.ICHOR.getDefaultState());
                    }
                }
            }
        }
    }

    /** Places blighted ground and remembers the solid block that was there. */
    private void infect(BlockPos pos, BlockState replacement) {
        BlockState original = world.getBlockState(pos);
        if (!canChange(original) || original.isAir()) {
            return;
        }
        // Only solid ground is remembered, so restoring never puts water or air back.
        if (!original.isReplaceable() && original.getFluidState().isEmpty()) {
            Journal.record(world, state, pos, original);
        }
        world.setBlockState(pos, replacement, FLAGS);
    }

    private void set(BlockPos pos, BlockState replacement) {
        BlockState current = world.getBlockState(pos);
        if (current != replacement && canChange(current)) {
            world.setBlockState(pos, replacement, FLAGS);
        }
    }

    private static boolean canChange(BlockState block) {
        return !block.hasBlockEntity()
                && !block.isOf(Blocks.BEDROCK)
                && !block.isOf(Blocks.END_PORTAL_FRAME)
                && !block.isOf(ModBlocks.BLIGHT_CORE);
    }
}
