package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.block.MotherCoreBlock;
import io.github.kob1er.astralblight.block.OrbitalBeaconBlock;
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
import net.minecraft.block.Blocks;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

/** Manages the 3-minute Orbital Beacon defense siege and the final purifying orbital strike. */
public final class OrbitalSiegeManager {
    private static final int DURATION = 3600; // 3 minutes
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

    public static void start(ServerWorld world, BlockPos pos, ServerPlayerEntity starter) {
        beaconPos = pos.toImmutable();
        starterId = starter.getUuid();
        starterName = starter.getName().getString();
        ticksLeft = DURATION;
        bossSpawned = false;
        BAR.setPercent(0.0F);
        BAR.setName(Text.translatable("boss.astralblight.orbital_beacon"));
        world.getPlayers().forEach(BAR::addPlayer);
        world.playSound(null, pos, ModSounds.OATH, SoundCategory.BLOCKS, 4.0F, 0.7F);
        world.getServer().getPlayerManager().broadcast(
                Text.translatable("message.astralblight.siege_start", starter.getDisplayName())
                        .formatted(Formatting.AQUA), false);
    }

    public static void onBeaconBroken(ServerWorld world, BlockPos pos) {
        if (beaconPos != null && beaconPos.equals(pos)) {
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable("message.astralblight.siege_failed").formatted(Formatting.RED), false);
            reset();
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
        if (ticksLeft % 20 == 0) {
            BAR.clearPlayers();
            world.getPlayers().forEach(BAR::addPlayer);
            // Sky charging beam VFX
            Vec3d base = Vec3d.ofCenter(beaconPos).add(0.0, 0.5, 0.0);
            Vec3d sky = base.add(0.0, 90.0, 0.0);
            for (ServerPlayerEntity p : world.getPlayers()) {
                if (p.squaredDistanceTo(base) < 16384.0) {
                    AbilityVfx.send(p, AbilityVfx.BEAM, 24, p.getId(), base, sky, 0.55F + progress * 0.9F);
                    break;
                }
            }
        }
        // Escalating siege waves every 30 seconds
        if (ticksLeft > 0 && ticksLeft % 600 == 0) {
            ServerPlayerEntity target = world.getServer().getPlayerManager().getPlayer(starterId);
            BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, beaconPos, 18, 30, 4, target);
            BlightSpawner.spawnNear(world, ModEntities.SPITTER, beaconPos, 20, 32, 2, target);
            BlightSpawner.spawnNear(world, ModEntities.STRIDER, beaconPos, 18, 30, 2, target);
            BlightSpawner.spawnNear(world, ModEntities.REAPER, beaconPos, 22, 34, 2, target);
            world.playSound(null, beaconPos, ModSounds.HIVE_HORN, SoundCategory.HOSTILE, 4.0F, 0.8F);
        }
        // Awaken the Astral Leviathan near the final minute!
        if (!bossSpawned && ticksLeft == 1200) {
            bossSpawned = true;
            MotherCoreBlock.summonLeviathan(world, beaconPos.add(0, 10, 18));
        }
        if (ticksLeft <= 0) {
            strike(world);
        }
    }

    /** Orbital beam blasts the Mother Core, ends hive growth and starts world restoration. */
    private static void strike(ServerWorld world) {
        BlockPos firedFrom = beaconPos;
        BlockPos core = InfectionManager.motherCore(world);
        if (core != null && world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)) {
            for (BlockPos p : BlockPos.iterate(core.add(-3, -2, -3), core.add(3, 5, 3))) {
                if (world.getBlockState(p).isOf(ModBlocks.MOTHER_CORE)
                        || world.getBlockState(p).isOf(ModBlocks.BLIGHT_CORE)) {
                    world.setBlockState(p, Blocks.AIR.getDefaultState());
                }
            }
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                    core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 0.5, 8, 3.0, 4.0, 3.0, 0.0);
        }
        Vec3d skyTarget = core != null ? Vec3d.ofCenter(core) : Vec3d.ofCenter(firedFrom);
        for (ServerPlayerEntity p : world.getPlayers()) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeFloat(1.0F);
            ServerPlayNetworking.send(p, ModPackets.IMPACT, buf);
            AbilityVfx.send(p, AbilityVfx.BEAM, 60, p.getId(), skyTarget.add(0.0, 120.0, 0.0), skyTarget, 3.2F);
            p.playSound(ModSounds.METEOR_BOOM, SoundCategory.AMBIENT, 3.0F, 0.7F);
            p.playSound(ModSounds.OATH, SoundCategory.AMBIENT, 2.5F, 1.1F);
            Titles.show(p,
                    Text.translatable("title.astralblight.dawn").formatted(Formatting.AQUA),
                    Text.translatable("title.astralblight.dawn.sub").formatted(Formatting.GRAY));
        }

        InfectionState state = InfectionState.get(world);
        boolean first = state.recordFinale("cleaner", starterName);
        if (first) {
            // Stop hive growth permanently and begin gradual world recovery!
            InfectionManager.setMode(world, InfectionState.Mode.RESTORING);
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
