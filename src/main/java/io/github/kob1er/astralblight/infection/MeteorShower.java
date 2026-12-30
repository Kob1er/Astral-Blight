package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** The sky falls when the first player chooses to become a Carrier. */
public final class MeteorShower {
    private static final int DURATION = 12000;
    private static final double WHOLE_WORLD = 30_000_000.0;
    private static final int FLIGHT = 30;
    private static final List<Rock> ROCKS = new ArrayList<>();

    private static final class Rock {
        final BlockPos target;
        int age;

        Rock(BlockPos target) {
            this.target = target;
        }
    }

    private MeteorShower() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(MeteorShower::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ROCKS.clear());
    }

    public static void start(ServerWorld world) {
        InfectionState state = InfectionState.get(world);
        // The fall of the sky wakes the hive, if it still sleeps, and it takes everything.
        if (!state.hive) {
            HiveManager.awaken(world, world.getPlayers().isEmpty()
                    ? world.getSpawnPos() : world.getPlayers().get(0).getBlockPos());
        }
        state.mode = InfectionState.Mode.SPREADING;
        state.front = WHOLE_WORLD;
        state.surge = DURATION;
        state.showerDone = true;
        state.shower = DURATION;
        state.markDirty();
        for (ServerPlayerEntity player : world.getPlayers()) {
            player.playSound(ModSounds.HIVE_AWAKEN, SoundCategory.AMBIENT, 1.0F, 0.7F);
        }
        world.getServer().getPlayerManager().broadcast(Text.translatable("message.astralblight.shower"), false);
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        List<ServerPlayerEntity> players = world.getPlayers();
        if (players.isEmpty()) {
            return;
        }
        InfectionState state = InfectionState.get(world);
        if (state.shower > 0) {
            state.shower--;
            state.markDirty();
            if (state.shower % 10 == 0) {
                launch(world, players);
            }
        }
        var iterator = ROCKS.iterator();
        while (iterator.hasNext()) {
            Rock rock = iterator.next();
            rock.age++;
            double left = 1.0 - rock.age / (double) FLIGHT;
            Vec3d pos = Vec3d.ofCenter(rock.target).add(40.0 * left, 70.0 * left, 20.0 * left);
            for (ServerPlayerEntity player : players) {
                world.spawnParticles(player, ParticleTypes.FLAME, true, pos.x, pos.y, pos.z, 10, 0.4, 0.4, 0.4, 0.01);
                world.spawnParticles(player, ParticleTypes.LARGE_SMOKE, true, pos.x, pos.y, pos.z,
                        4, 0.3, 0.3, 0.3, 0.01);
            }
            if (rock.age >= FLIGHT) {
                iterator.remove();
                impact(world, state, rock.target);
            }
        }
    }

    private static void launch(ServerWorld world, List<ServerPlayerEntity> players) {
        Random random = world.getRandom();
        ServerPlayerEntity player = players.get(random.nextInt(players.size()));
        double angle = random.nextDouble() * Math.PI * 2.0;
        int distance = random.nextBetween(14, 90);
        int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
        int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
        if (world.isChunkLoaded(x >> 4, z >> 4)) {
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            ROCKS.add(new Rock(new BlockPos(x, y, z)));
        }
    }

    /** A small crater. It is remembered in the journal like any other change. */
    private static void impact(ServerWorld world, InfectionState state, BlockPos center) {
        Random random = world.getRandom();
        int radius = random.nextBetween(2, 4);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int distance = dx * dx + dy * dy * 2 + dz * dz;
                    if (distance > (radius + 1) * (radius + 1)) {
                        continue;
                    }
                    BlockPos pos = center.add(dx, dy, dz);
                    BlockState current = world.getBlockState(pos);
                    if (current.isAir() || current.hasBlockEntity() || !current.getFluidState().isEmpty()
                            || current.getHardness(world, pos) < 0.0F) {
                        continue;
                    }
                    BlockState replacement = distance < radius * radius / 2 + dy * radius
                            ? Blocks.AIR.getDefaultState()
                            : random.nextInt(8) == 0 ? Blocks.CRYING_OBSIDIAN.getDefaultState()
                            : ModBlocks.BLIGHT_FLESH.getDefaultState();
                    InfectionManager.replace(world, state, pos, current, replacement);
                }
            }
        }
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class, new Box(center).expand(radius + 1),
                entity -> !(entity instanceof ServerPlayerEntity) && !(entity instanceof BlightCreature))) {
            victim.damage(world.getDamageSources().explosion(null, null), 8.0F);
        }
        world.playSound(null, center, ModSounds.METEOR_BOOM, SoundCategory.AMBIENT, 4.0F,
                0.8F + random.nextFloat() * 0.4F);
        for (ServerPlayerEntity player : world.getPlayers()) {
            world.spawnParticles(player, ParticleTypes.EXPLOSION_EMITTER, true,
                    center.getX(), center.getY() + 1, center.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            if (player.getBlockPos().isWithinDistance(center, 22.0)) {
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeFloat(0.3F);
                ServerPlayNetworking.send(player, ModPackets.IMPACT, buf);
            }
        }
    }
}
