package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.List;

/** Calm phase timer, falling stars and the meteor itself. */
public final class MeteorManager {
    public static final int CALM_TICKS = 24000;
    public static final int MIN_DISTANCE = 150;
    public static final int MAX_DISTANCE = 400;
    private static final int FLIGHT_TICKS = 100;

    private static Flight flight;

    private static final class Flight {
        final int x;
        final int z;
        final Vec3d from;
        final Vec3d to;
        int age;

        Flight(int x, int z, Vec3d from, Vec3d to) {
            this.x = x;
            this.z = z;
            this.from = from;
            this.to = to;
        }
    }

    private MeteorManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(MeteorManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> flight = null);
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        if (flight != null) {
            tickFlight(world);
            return;
        }
        List<ServerPlayerEntity> players = world.getPlayers();
        if (players.isEmpty()) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        if (state.meteorFallen) {
            return;
        }
        long time = world.getTimeOfDay();
        // The second check covers "/time set" moving the clock backwards.
        if (state.calmStart < 0 || time < state.calmStart) {
            state.calmStart = time;
            state.markDirty();
        }
        if (time - state.calmStart >= CALM_TICKS) {
            ServerPlayerEntity player = players.get(world.getRandom().nextInt(players.size()));
            launch(world, player.getBlockPos(), world.getRandom().nextBetween(MIN_DISTANCE, MAX_DISTANCE));
        } else if (world.isNight() && world.getTime() % 200 == 0) {
            fallingStar(world, players);
        }
    }

    /** Starts a meteor at the given distance from the origin. Returns false if one is already flying. */
    public static boolean launch(ServerWorld world, BlockPos origin, int distance) {
        if (flight != null) {
            return false;
        }
        Random random = world.getRandom();
        int x = origin.getX();
        int z = origin.getZ();
        for (int attempt = 0; attempt < 16; attempt++) {
            float angle = random.nextFloat() * (float) (Math.PI * 2.0);
            x = origin.getX() + Math.round(MathHelper.cos(angle) * distance);
            z = origin.getZ() + Math.round(MathHelper.sin(angle) * distance);
            var biome = world.getBiome(new BlockPos(x, world.getSeaLevel(), z));
            if (!biome.isIn(BiomeTags.IS_OCEAN) && !biome.isIn(BiomeTags.IS_RIVER)) {
                break;
            }
        }
        Meteorite.loadArea(world, x, z);
        Vec3d to = new Vec3d(x + 0.5, Meteorite.groundY(world, x, z), z + 0.5);
        Vec3d from = to.add(120.0, 160.0, 60.0);
        flight = new Flight(x, z, from, to);
        return true;
    }

    private static void tickFlight(ServerWorld world) {
        flight.age++;
        Vec3d pos = flight.from.lerp(flight.to, flight.age / (double) FLIGHT_TICKS);
        for (ServerPlayerEntity player : world.getPlayers()) {
            world.spawnParticles(player, ParticleTypes.FLAME, true, pos.x, pos.y, pos.z, 40, 1.2, 1.2, 1.2, 0.02);
            world.spawnParticles(player, ParticleTypes.END_ROD, true, pos.x, pos.y, pos.z, 20, 0.8, 0.8, 0.8, 0.05);
            world.spawnParticles(player, ParticleTypes.LARGE_SMOKE, true, pos.x, pos.y, pos.z, 15, 1.0, 1.0, 1.0, 0.01);
        }
        if (flight.age >= FLIGHT_TICKS) {
            Flight finished = flight;
            flight = null;
            impact(world, finished);
        }
    }

    private static void impact(ServerWorld world, Flight meteor) {
        InfectionState state = InfectionState.get(world);
        BlockPos core = Meteorite.carve(world, state, meteor.x, meteor.z);
        state.meteorFallen = true;
        state.impactTime = world.getTimeOfDay();
        state.crater = core.asLong();
        state.markDirty();
        InfectionManager.start(world, core, InfectionManager.RADIUS_LIMIT);

        for (ServerPlayerEntity player : world.getPlayers()) {
            double distance = Math.sqrt(player.getBlockPos().getSquaredDistance(core));
            float strength = (float) MathHelper.clamp(1.0 - distance / 600.0, 0.3, 1.0);
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeFloat(strength);
            ServerPlayNetworking.send(player, ModPackets.IMPACT, buf);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 120, 0, false, false, false));
            player.playSound(ModSounds.SCREAM, SoundCategory.AMBIENT, strength, 0.45F);
            player.playSound(ModSounds.METEOR_BOOM, SoundCategory.AMBIENT, strength, 0.6F);
            world.spawnParticles(player, ParticleTypes.EXPLOSION_EMITTER, true,
                    core.getX(), core.getY() + 4, core.getZ(), 8, 5.0, 2.0, 5.0, 0.0);
        }
        BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT, core.up(10), 15, 22, 4);
        BlightSpawner.spawnNear(world, ModEntities.SPITTER, core.up(10), 16, 22, 1);
        world.getServer().getPlayerManager().broadcast(
                Text.translatable("message.astralblight.impact", core.getX(), core.getZ()), false);
    }

    private static void fallingStar(ServerWorld world, List<ServerPlayerEntity> players) {
        Random random = world.getRandom();
        for (ServerPlayerEntity player : players) {
            double x = player.getX() + random.nextBetween(-80, 80);
            double y = player.getY() + random.nextBetween(50, 80);
            double z = player.getZ() + random.nextBetween(-80, 80);
            for (int i = 0; i < 24; i++) {
                world.spawnParticles(player, ParticleTypes.END_ROD, true,
                        x + i * 1.2, y - i * 0.6, z + i * 0.4, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }
}
