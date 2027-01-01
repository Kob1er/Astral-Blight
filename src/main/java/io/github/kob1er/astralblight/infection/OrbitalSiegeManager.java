package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.block.MotherCoreBlock;
import io.github.kob1er.astralblight.block.OrbitalBeaconBlock;
import io.github.kob1er.astralblight.block.PylonBlock;
import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.player.Titles;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.UUID;

/** Manages the 3-minute Orbital Beacon defense siege, visible charging, sky shot and sky purification. */
public final class OrbitalSiegeManager {
    private static final int DURATION = 3600; // 3 minutes
    private static final DustParticleEffect CYAN_DUST = new DustParticleEffect(new Vector3f(0.24F, 0.90F, 1.0F), 1.55F);
    private static final DustParticleEffect GOLD_DUST = new DustParticleEffect(new Vector3f(1.0F, 0.85F, 0.28F), 1.35F);
    private static final ServerBossBar BAR = new ServerBossBar(
            Text.translatable("boss.astralblight.orbital_beacon"),
            BossBar.Color.BLUE, BossBar.Style.PROGRESS);

    private static BlockPos beaconPos;
    private static UUID starterId;
    private static String starterName = "";
    private static int ticksLeft;
    private static boolean bossSpawned;

    private OrbitalSiegeManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(OrbitalSiegeManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> reset());
    }

    public static boolean isActive() {
        return beaconPos != null && ticksLeft > 0;
    }

    /** Command helper: skips remaining siege time down to 5 seconds before launch. */
    public static boolean skipToFinale() {
        if (!isActive()) {
            return false;
        }
        ticksLeft = Math.min(ticksLeft, 100);
        return true;
    }

    public static void start(ServerWorld world, BlockPos pos, ServerPlayerEntity starter) {
        beaconPos = pos.toImmutable();
        starterId = starter.getUuid();
        starterName = starter.getName().getString();
        ticksLeft = DURATION;
        bossSpawned = false;
        BAR.setPercent(0.0F);
        BAR.setName(Text.translatable("boss.astralblight.orbital_beacon"));
        world.getPlayers().forEach(BAR::addPlayer);
        setPylonsLit(world, beaconPos, true);
        Vec3d center = Vec3d.ofCenter(beaconPos).add(0.0, 0.5, 0.0);
        AbilityVfx.broadcast(world, AbilityVfx.BEACON_CHARGE, 24, center, Vec3d.ZERO, 0.05F);
        world.playSound(null, pos, ModSounds.OATH, SoundCategory.BLOCKS, 4.0F, 0.7F);
        world.getServer().getPlayerManager().broadcast(
                Text.translatable("message.astralblight.siege_start", starter.getDisplayName())
                        .formatted(Formatting.AQUA), false);
    }

    public static void onBeaconBroken(ServerWorld world, BlockPos pos) {
        if (beaconPos != null && beaconPos.equals(pos)) {
            setPylonsLit(world, pos, false);
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable("message.astralblight.siege_failed").formatted(Formatting.RED), false);
            reset();
        }
    }

    private static void setPylonsLit(ServerWorld world, BlockPos center, boolean lit) {
        for (BlockPos offset : new BlockPos[]{
                center.north(3), center.south(3), center.east(3), center.west(3)}) {
            BlockState st = world.getBlockState(offset);
            if (st.isOf(ModBlocks.PYLON)) {
                boolean keepLit = lit || InfectionManager.pylonRadius(world, offset) > 0;
                world.setBlockState(offset, st.with(PylonBlock.LIT, keepLit));
            }
        }
    }

    private static void reset() {
        beaconPos = null;
        starterId = null;
        ticksLeft = 0;
        bossSpawned = false;
        BAR.clearPlayers();
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD || !isActive()) {
            return;
        }
        if (!world.getBlockState(beaconPos).isOf(ModBlocks.ORBITAL_BEACON)
                || !OrbitalBeaconBlock.hasStructure(world, beaconPos)) {
            onBeaconBroken(world, beaconPos);
            return;
        }
        ticksLeft--;
        float progress = 1.0F - (ticksLeft / (float) DURATION);
        BAR.setPercent(progress);

        Vec3d center = Vec3d.ofCenter(beaconPos).add(0.0, 0.5, 0.0);

        if (ticksLeft % 2 == 0) {
            spawnChargeParticles(world, center, progress);
        }

        if (ticksLeft % 20 == 0) {
            BAR.clearPlayers();
            world.getPlayers().forEach(BAR::addPlayer);
            AbilityVfx.broadcast(world, AbilityVfx.BEACON_CHARGE, 25, center, Vec3d.ZERO, progress);
        }

        if (ticksLeft <= 100 && ticksLeft > 0 && ticksLeft % 10 == 0) {
            float pitch = 1.0F + (100 - ticksLeft) / 100.0F * 1.0F;
            world.playSound(null, beaconPos, ModSounds.TURRET, SoundCategory.BLOCKS, 2.2F, pitch);
        } else if (ticksLeft > 100 && ticksLeft % 80 == 0) {
            world.playSound(null, beaconPos, ModSounds.OATH, SoundCategory.BLOCKS,
                    1.2F + progress * 1.4F, 0.65F + progress * 0.75F);
        }

        if (ticksLeft > 0 && ticksLeft % 600 == 0) {
            ServerPlayerEntity target = world.getServer().getPlayerManager().getPlayer(starterId);
            BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, beaconPos, 18, 30, 4, target);
            BlightSpawner.spawnNear(world, ModEntities.SPITTER, beaconPos, 20, 32, 2, target);
            BlightSpawner.spawnNear(world, ModEntities.STRIDER, beaconPos, 18, 30, 2, target);
            BlightSpawner.spawnNear(world, ModEntities.REAPER, beaconPos, 22, 34, 2, target);
            world.playSound(null, beaconPos, ModSounds.HIVE_HORN, SoundCategory.HOSTILE, 4.0F, 0.8F);
        }

        if (!bossSpawned && ticksLeft == 1200) {
            bossSpawned = true;
            MotherCoreBlock.summonLeviathan(world, beaconPos.add(0, 10, 18));
        }

        if (ticksLeft <= 0) {
            strike(world);
        }
    }

    private static void spawnChargeParticles(ServerWorld world, Vec3d center, float progress) {
        Vec3d core = center.add(0.0, 2.3, 0.0);
        double time = world.getTime() * (0.18 + progress * 0.35);

        double[][] dirs = {{0, -3}, {0, 3}, {3, 0}, {-3, 0}};
        for (double[] d : dirs) {
            Vec3d pylonTop = center.add(d[0], 0.45, d[1]);
            double t = world.getRandom().nextDouble();
            Vec3d pt = pylonTop.lerp(core, t).add(0.0, Math.sin(t * Math.PI) * 0.55, 0.0);
            Vec3d vel = core.subtract(pylonTop).normalize().multiply(0.28);
            world.spawnParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 0, vel.x, vel.y, vel.z, 0.35);
            world.spawnParticles(CYAN_DUST, pt.x, pt.y, pt.z, 1, 0.05, 0.05, 0.05, 0.0);
        }

        int rings = progress > 0.75F ? 6 : 3;
        for (int i = 0; i < rings; i++) {
            double angle = time + i * (Math.PI * 2.0 / rings);
            double r = 2.6 - progress * 1.1 + world.getRandom().nextDouble() * 0.5;
            double px = core.x + Math.cos(angle) * r;
            double py = center.y + world.getRandom().nextDouble() * 3.5;
            double pz = core.z + Math.sin(angle) * r;
            world.spawnParticles(i % 2 == 0 ? CYAN_DUST : GOLD_DUST, px, py, pz, 1, 0.04, 0.04, 0.04, 0.0);
        }

        double beamY = center.y + 3.0 + world.getRandom().nextDouble() * (18.0 + progress * 45.0);
        world.spawnParticles(ParticleTypes.END_ROD,
                center.x + (world.getRandom().nextDouble() - 0.5) * 0.7,
                beamY,
                center.z + (world.getRandom().nextDouble() - 0.5) * 0.7,
                0, 0.0, 1.0, 0.0, 0.35 + progress * 0.5);

        if (progress > 0.35F) {
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    core.x, core.y, core.z, progress > 0.85F ? 6 : 2,
                    0.5 + progress * 0.5, 0.5 + progress * 0.5, 0.5 + progress * 0.5, 0.08);
        }
    }

    /** Removes the Mother Core and all crater alien/horror structures (ribs, tentacles, eyes, obsidian, scorch) when loaded. */
    public static void vaporizeCore(ServerWorld world, BlockPos core) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        // Top-down sweep so protruding blackstone/basalt spires dissolve cleanly down to ground level
        for (int dy = 28; dy >= -14; dy--) {
            int y = core.getY() + dy;
            if (y < world.getBottomY() || y >= world.getTopY()) {
                continue;
            }
            for (int dx = -26; dx <= 26; dx++) {
                for (int dz = -26; dz <= 26; dz++) {
                    if (dx * dx + dz * dz > 26 * 26) {
                        continue;
                    }
                    pos.set(core.getX() + dx, y, core.getZ() + dz);
                    BlockState st = world.getBlockState(pos);
                    if (st.isAir()) {
                        continue;
                    }
                    if (st.isOf(ModBlocks.MOTHER_CORE)
                            || st.isOf(ModBlocks.BLIGHT_CORE)
                            || st.isOf(ModBlocks.SPIRE_CORE)
                            || st.isOf(ModBlocks.BLIGHT_FLESH)
                            || st.isOf(ModBlocks.BLIGHT_EYE)
                            || st.isOf(ModBlocks.ASTRAL_CRYSTAL_CLUSTER)
                            || st.isOf(ModBlocks.SPORE_GROWTH)
                            || st.isOf(ModBlocks.FRUIT_SAC)
                            || st.isOf(ModBlocks.BLIGHTED_GRASS)
                            || st.isOf(ModBlocks.BLIGHTED_LEAVES)
                            || st.isOf(ModBlocks.BLIGHTED_LOG)
                            || st.isOf(Blocks.BONE_BLOCK)
                            || st.isOf(Blocks.SKELETON_SKULL)
                            || st.isOf(Blocks.COBWEB)
                            || st.isOf(Blocks.OBSIDIAN)
                            || st.isOf(Blocks.CRYING_OBSIDIAN)) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
                    } else if (st.isOf(ModBlocks.ICHOR)) {
                        world.setBlockState(pos, st.getFluidState().isStill()
                                ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState(), 2);
                    } else if (st.isOf(ModBlocks.STAR_SHARD_ORE) || st.isOf(ModBlocks.BLIGHTED_SLATE)) {
                        world.setBlockState(pos, Blocks.STONE.getDefaultState(), 2);
                    } else if (st.isOf(ModBlocks.BLIGHTED_SOIL)) {
                        world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 2);
                    } else if (st.isOf(Blocks.BLACKSTONE) || st.isOf(Blocks.BASALT) || st.isOf(Blocks.MAGMA_BLOCK)) {
                        BlockState below = world.getBlockState(pos.down());
                        boolean spirePart = below.isOf(Blocks.BLACKSTONE) || below.isOf(Blocks.BASALT) || below.isOf(Blocks.MAGMA_BLOCK);
                        if (spirePart && dy > 0) {
                            world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
                        } else {
                            world.setBlockState(pos, dy < 2 ? Blocks.STONE.getDefaultState() : Blocks.DIRT.getDefaultState(), 2);
                        }
                    }
                }
            }
        }
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 0.5, 8, 3.0, 4.0, 3.0, 0.0);
    }

    private static void strike(ServerWorld world) {
        BlockPos firedFrom = beaconPos;
        BlockPos core = InfectionManager.motherCore(world);

        BlockState bState = world.getBlockState(firedFrom);
        if (bState.isOf(ModBlocks.ORBITAL_BEACON)) {
            world.setBlockState(firedFrom, bState.with(OrbitalBeaconBlock.LIT, false));
        }
        setPylonsLit(world, firedFrom, false);

        InfectionState preState = InfectionState.get(world);
        if (core != null) {
            if (world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)) {
                vaporizeCore(world, core);
                preState.pendingCoreRemoval = false;
            } else {
                preState.pendingCoreRemoval = true;
            }
            preState.markDirty();
        }

        Vec3d beaconTop = Vec3d.ofCenter(firedFrom).add(0.0, 0.6, 0.0);
        Vec3d skyApex = beaconTop.add(0.0, 185.0, 0.0);
        Vec3d corePos = core != null ? Vec3d.ofCenter(core) : beaconTop;

        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                beaconTop.x, beaconTop.y + 2.0, beaconTop.z, 4, 2.2, 2.0, 2.2, 0.0);
        world.spawnParticles(ParticleTypes.END_ROD,
                beaconTop.x, beaconTop.y + 1.5, beaconTop.z, 180, 2.8, 8.0, 2.8, 0.45);
        world.spawnParticles(CYAN_DUST,
                beaconTop.x, beaconTop.y + 2.0, beaconTop.z, 140, 3.5, 4.0, 3.5, 0.08);
        world.spawnParticles(GOLD_DUST,
                beaconTop.x, beaconTop.y + 2.0, beaconTop.z, 90, 3.0, 3.0, 3.0, 0.08);

        AbilityVfx.broadcast(world, AbilityVfx.BEACON_FIRE, 125, beaconTop, skyApex, 2.7F);
        AbilityVfx.broadcast(world, AbilityVfx.SKY_CLEAR, 170, beaconTop.add(0.0, 72.0, 0.0), corePos, 230.0F);

        world.setWeather(18000, 0, false, false);

        for (ServerPlayerEntity p : world.getPlayers()) {
            p.playSound(ModSounds.METEOR_BOOM, SoundCategory.AMBIENT, 3.2F, 0.65F);
            p.playSound(ModSounds.SHOCKWAVE, SoundCategory.AMBIENT, 2.8F, 0.85F);
            p.playSound(ModSounds.OATH, SoundCategory.AMBIENT, 2.8F, 1.15F);
            Titles.show(p,
                    Text.translatable("title.astralblight.dawn").formatted(Formatting.AQUA),
                    Text.translatable("title.astralblight.dawn.sub").formatted(Formatting.GRAY));
        }

        InfectionState state = InfectionState.get(world);
        state.purified = true;
        state.markDirty();
        BlightSpawner.purgeMonsters(world, true);
        boolean first = state.recordFinale("cleaner", starterName);
        if (first) {
            InfectionManager.setMode(world, InfectionState.Mode.RESTORING);
            for (ServerPlayerEntity p : world.getPlayers()) {
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeFloat(0.0F);
                ServerPlayNetworking.send(p, ModPackets.ATMOSPHERE, buf);
            }
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable("message.astralblight.finale_cleaner", starterName)
                            .formatted(Formatting.AQUA), false);
        } else {
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable("message.astralblight.beacon_done", starterName)
                            .formatted(Formatting.AQUA), false);
        }
        reset();
    }
}
