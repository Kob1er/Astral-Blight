package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** Tells each client how deep in the blight it is, plays the sounds and draws the crater smoke. */
public final class AtmosphereManager {
    private AtmosphereManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(AtmosphereManager::tick);
    }

    private static void tick(ServerWorld world) {
        boolean overworld = world.getRegistryKey() == World.OVERWORLD;
        if (overworld && world.getTime() % 10 == 0) {
            craterSmoke(world);
        }
        if (world.getTime() % 20 != 0) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            float intensity = overworld
                    ? InfectionManager.intensity(InfectionState.get(world), player.getX(), player.getZ())
                    : 0.0F;
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeFloat(intensity);
            ServerPlayNetworking.send(player, ModPackets.ATMOSPHERE, buf);
            if (intensity >= 0.3F) {
                playSounds(world, player, intensity);
            }
        }
    }

    private static void playSounds(ServerWorld world, ServerPlayerEntity player, float intensity) {
        Random random = world.getRandom();
        // The hum lasts five seconds, so this keeps it continuous.
        if (world.getTime() % 100 == 0) {
            player.playSound(ModSounds.BLIGHT_HUM, SoundCategory.AMBIENT, 0.8F * intensity, 0.85F);
        }
        if (intensity >= 0.5F && world.getTime() % 40 == 0) {
            player.playSound(ModSounds.HEARTBEAT, SoundCategory.AMBIENT, 0.7F * intensity, 1.0F);
        }
        if (random.nextInt(6) == 0) {
            player.playSound(ModSounds.BLIGHT_CRUNCH, SoundCategory.AMBIENT, 0.6F * intensity,
                    0.6F + random.nextFloat() * 0.5F);
        }
        if (random.nextInt(30) == 0) {
            player.playSound(ModSounds.WHISPER, SoundCategory.AMBIENT, 0.6F * intensity,
                    0.8F + random.nextFloat() * 0.3F);
        }
        if (random.nextInt(55) == 0) {
            // Played somewhere out in the fog, so that it has a direction.
            double angle = random.nextDouble() * Math.PI * 2.0;
            world.playSound(null, player.getX() + Math.cos(angle) * 22.0, player.getY(),
                    player.getZ() + Math.sin(angle) * 22.0, ModSounds.SCREAM, SoundCategory.AMBIENT,
                    2.0F, 0.6F + random.nextFloat() * 0.5F);
        }
    }

    private static void craterSmoke(ServerWorld world) {
        InfectionState state = InfectionState.get(world);
        if (state.crater == Long.MIN_VALUE) {
            return;
        }
        BlockPos core = BlockPos.fromLong(state.crater);
        if (!world.isChunkLoaded(core.getX() >> 4, core.getZ() >> 4)
                || !world.getBlockState(core).isOf(ModBlocks.BLIGHT_CORE)) {
            return;
        }
        Random random = world.getRandom();
        for (ServerPlayerEntity player : world.getPlayers()) {
            for (int i = 0; i < 4; i++) {
                // A count of zero makes the deltas a velocity.
                world.spawnParticles(player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                        core.getX() + 0.5 + random.nextBetween(-3, 3), core.getY() + 1.5,
                        core.getZ() + 0.5 + random.nextBetween(-3, 3), 0, 0.0, 1.0, 0.0, 0.09);
            }
        }
    }
}
