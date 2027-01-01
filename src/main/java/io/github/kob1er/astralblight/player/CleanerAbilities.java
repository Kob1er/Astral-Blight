package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Cleaner's road: points for cleansing land and killing the swarm, four ranks,
 * and tools that unlock with them.
 */
public final class CleanerAbilities {
    /** Points needed for ranks 1 to 4. */
    public static final int[] RANKS = {0, 150, 600, 1500};
    /** The rank at which each of the five abilities unlocks. */
    public static final int[] UNLOCK = {1, 1, 2, 2, 3};
    private static final int[] COOLDOWNS = {600, 400, 1200, 300, 100};
    private static final UUID HEALTH_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a21");

    private static final Map<UUID, int[]> READY = new HashMap<>();
    private static final Map<UUID, Integer> SOFT_LANDING = new HashMap<>();

    private CleanerAbilities() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CleanerAbilities::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            READY.clear();
            SOFT_LANDING.clear();
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, attacker, killed) -> {
            if (attacker instanceof ServerPlayerEntity player && killed instanceof HostileEntity
                    && killed instanceof BlightCreature) {
                addPoints(player, 10);
            }
        });
    }

    public static int rankOf(int points) {
        int rank = 1;
        for (int i = 1; i < RANKS.length; i++) {
            if (points >= RANKS[i]) {
                rank = i + 1;
            }
        }
        return rank;
    }

    /** Does nothing for anyone but a Cleaner. */
    public static void addPoints(ServerPlayerEntity player, int amount) {
        if (amount <= 0 || !PlayerInfection.isCleaner(player)) {
            return;
        }
        int before = rankOf(PlayerInfection.points(player));
        PlayerInfection.addPoints(player, amount);
        int after = rankOf(PlayerInfection.points(player));
        if (after > before) {
            player.sendMessage(Text.translatable("message.astralblight.rank" + after)
                    .formatted(Formatting.AQUA), false);
            Titles.show(player, Text.translatable("rank.astralblight." + after).formatted(Formatting.AQUA),
                    Text.translatable("title.astralblight.rank_up").formatted(Formatting.GRAY));
            player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.OATH,
                    SoundCategory.PLAYERS, 1.5F, 1.2F);
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            int soft = SOFT_LANDING.getOrDefault(player.getUuid(), 0);
            if (soft > 0) {
                player.fallDistance = 0.0F;
                SOFT_LANDING.put(player.getUuid(), soft - 1);
            }
            if (server.getTicks() % 10 != 0 || !player.isAlive()) {
                continue;
            }
            boolean cleaner = PlayerInfection.isCleaner(player);
            int rank = cleaner ? rankOf(PlayerInfection.points(player)) : 1;
            // Two extra hearts for every rank above the first.
            CarrierAbilities.modifier(player, EntityAttributes.GENERIC_MAX_HEALTH, HEALTH_ID,
                    (rank - 1) * 4.0, cleaner && rank > 1);
            if (!cleaner) {
                continue;
            }
            // The respirator keeps spores out of eyes and stomach.
            player.removeStatusEffect(StatusEffects.NAUSEA);
            player.removeStatusEffect(StatusEffects.DARKNESS);
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(PlayerInfection.points(player));
            ServerPlayNetworking.send(player, ModPackets.CLEANER_STATE, buf);
        }
    }

    public static void use(ServerPlayerEntity player, int ability) {
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        int rank = rankOf(PlayerInfection.points(player));
        if (rank < UNLOCK[ability]) {
            player.sendMessage(Text.translatable("message.astralblight.locked",
                    Text.translatable("rank.astralblight." + UNLOCK[ability])), true);
            return;
        }
        int now = player.getServer().getTicks();
        int[] ready = READY.computeIfAbsent(player.getUuid(), id -> new int[COOLDOWNS.length]);
        if (now < ready[ability]) {
            player.sendMessage(Text.translatable("message.astralblight.cooldown",
                    (ready[ability] - now) / 20 + 1), true);
            return;
        }
        boolean used = switch (ability) {
            case 0 -> pulse(player, rank);
            case 1 -> scan(player);
            case 2 -> inject(player);
            case 3 -> grenade(player);
            default -> grapple(player);
        };
        if (!used) {
            return;
        }
        // The highest rank halves every cooldown.
        int cooldown = rank >= 4 ? COOLDOWNS[ability] / 2 : COOLDOWNS[ability];
        ready[ability] = now + cooldown;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(ability);
        buf.writeVarInt(cooldown);
        ServerPlayNetworking.send(player, ModPackets.COOLDOWN, buf);
    }

    /** Burns the blight out of a ball of blocks. Returns how many were cleansed. */
    private static int cleanseAround(ServerWorld world, BlockPos center, int radius) {
        int cleansed = 0;
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -radius, -radius),
                center.add(radius, radius, radius))) {
            if (pos.getSquaredDistance(center) <= radius * radius
                    && InfectionManager.cleanse(world, pos.toImmutable())) {
                cleansed++;
            }
        }
        return cleansed;
    }

    private static void burnSwarm(ServerPlayerEntity player, Box area, float damage) {
        ServerWorld world = player.getServerWorld();
        for (HostileEntity mob : world.getEntitiesByClass(HostileEntity.class, area,
                mob -> mob instanceof BlightCreature && mob.isAlive())) {
            mob.setOnFireFor(5);
            mob.damage(world.getDamageSources().playerAttack(player), damage);
        }
    }

    private static boolean pulse(ServerPlayerEntity player, int rank) {
        ServerWorld world = player.getServerWorld();
        int radius = rank >= 4 ? 9 : 6;
        addPoints(player, cleanseAround(world, player.getBlockPos(), radius));
        burnSwarm(player, player.getBoundingBox().expand(radius + 1.0), 8.0F);
        for (int i = 0; i < 64; i++) {
            double angle = i * Math.PI / 32.0;
            world.spawnParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(angle) * radius,
                    player.getY() + 0.4, player.getZ() + Math.sin(angle) * radius, 2, 0.1, 0.5, 0.1, 0.02);
        }
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.5F, 0.6F);
        return true;
    }

    private static boolean scan(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        var swarm = world.getEntitiesByClass(HostileEntity.class, player.getBoundingBox().expand(48.0),
                mob -> mob instanceof BlightCreature);
        swarm.forEach(mob -> mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 200, 0)));
        player.sendMessage(Text.translatable("message.astralblight.scan", swarm.size()), true);
        world.playSound(null, player.getBlockPos(), ModSounds.TURRET, SoundCategory.PLAYERS, 1.0F, 1.8F);
        return true;
    }

    private static boolean inject(ServerPlayerEntity player) {
        player.removeStatusEffect(ModEffects.INFECTION);
        player.removeStatusEffect(StatusEffects.POISON);
        PlayerInfection.add(player, -15);
        player.heal(12.0F);
        player.getServerWorld().spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getBodyY(0.5), player.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.SUMMON,
                SoundCategory.PLAYERS, 0.8F, 1.8F);
        return true;
    }

    private static boolean grenade(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        Vec3d target = player.raycast(28.0, 1.0F, false).getPos();
        addPoints(player, cleanseAround(world, BlockPos.ofFloored(target), 3));
        burnSwarm(player, new Box(target, target).expand(4.0), 14.0F);
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, target.x, target.y, target.z, 1, 0, 0, 0, 0);
        world.spawnParticles(ParticleTypes.FLAME, target.x, target.y, target.z, 160, 1.6, 1.2, 1.6, 0.08);
        world.playSound(null, BlockPos.ofFloored(target), ModSounds.METEOR_BOOM, SoundCategory.PLAYERS,
                1.5F, 1.5F);
        return true;
    }

    private static boolean grapple(ServerPlayerEntity player) {
        HitResult hit = player.raycast(32.0, 1.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.sendMessage(Text.translatable("message.astralblight.no_anchor"), true);
            return false;
        }
        Vec3d to = hit.getPos().subtract(player.getPos());
        Vec3d pull = to.normalize().multiply(Math.min(2.4, 0.4 + to.length() * 0.11));
        player.setVelocity(pull.x, pull.y + 0.35, pull.z);
        player.velocityModified = true;
        SOFT_LANDING.put(player.getUuid(), 80);
        ServerWorld world = player.getServerWorld();
        Vec3d from = player.getPos().add(0.0, 1.2, 0.0);
        for (int i = 1; i <= 20; i++) {
            Vec3d point = from.lerp(hit.getPos(), i / 20.0);
            world.spawnParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        world.playSound(null, player.getBlockPos(), ModSounds.DASH, SoundCategory.PLAYERS, 1.0F, 1.5F);
        return true;
    }
}
