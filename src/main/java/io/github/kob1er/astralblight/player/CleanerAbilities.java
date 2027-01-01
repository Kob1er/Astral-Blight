package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.network.AbilityVfx;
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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Cleaner's road: points for cleansing land and killing the swarm, four ranks,
 * and seven tools that unlock with them.
 */
public final class CleanerAbilities {
    /** Points needed for ranks 1 to 4. */
    public static final int[] RANKS = {0, 150, 600, 1500};
    /** The rank at which each of the seven abilities unlocks. */
    public static final int[] UNLOCK = {1, 1, 2, 2, 3, 3, 4};
    private static final int[] COOLDOWNS = {600, 400, 1200, 300, 100, 260, 500};
    private static final UUID HEALTH_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a21");
    private static final DustParticleEffect CYAN_PLASMA = new DustParticleEffect(new Vector3f(0.28F, 0.92F, 1.0F), 1.4F);

    private static final Map<UUID, int[]> READY = new HashMap<>();
    private static final Map<UUID, Integer> SOFT_LANDING = new HashMap<>();
    private static final Map<UUID, Integer> SHIELDS = new HashMap<>();

    private CleanerAbilities() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CleanerAbilities::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            READY.clear();
            SOFT_LANDING.clear();
            SHIELDS.clear();
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, attacker, killed) -> {
            if (attacker instanceof ServerPlayerEntity player
                    && (killed instanceof BlightCreature || killed instanceof InfectedAnimal)) {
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
            tickShield(player);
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

    private static void tickShield(ServerPlayerEntity player) {
        Integer left = SHIELDS.get(player.getUuid());
        if (left == null) {
            return;
        }
        if (left <= 1 || !player.isAlive() || !PlayerInfection.isCleaner(player)) {
            SHIELDS.remove(player.getUuid());
            return;
        }
        SHIELDS.put(player.getUuid(), left - 1);
        if (left % 5 != 0) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        for (LivingEntity mob : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(4.5), m -> isCleanerTarget(player, m))) {
            Vec3d push = mob.getPos().subtract(player.getPos());
            if (push.lengthSquared() < 1e-4) {
                push = new Vec3d(1.0, 0.2, 0.0);
            } else {
                push = push.normalize();
            }
            mob.setVelocity(push.x * 0.9, 0.3, push.z * 0.9);
            mob.velocityModified = true;
            mob.setOnFireFor(2);
            mob.damage(world.getDamageSources().playerAttack(player), 2.0F);
        }
        if (left % 15 == 0) {
            addPoints(player, cleanseAround(world, player.getBlockPos(), 3));
        }
    }

    public static void use(ServerPlayerEntity player, int ability) {
        if (player.isSpectator() || !player.isAlive() || ability < 0 || ability >= COOLDOWNS.length) {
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
            case 4 -> grapple(player);
            case 5 -> beam(player);
            default -> shield(player);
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

    private static boolean isCleanerTarget(ServerPlayerEntity player, LivingEntity entity) {
        if (entity == player || !entity.isAlive() || entity instanceof TameableEntity pet && pet.isTamed()) {
            return false;
        }
        return entity instanceof BlightCreature || entity instanceof InfectedAnimal || entity instanceof HostileEntity;
    }

    private static void burnSwarm(ServerPlayerEntity player, Box area, float damage) {
        ServerWorld world = player.getServerWorld();
        for (LivingEntity mob : world.getEntitiesByClass(LivingEntity.class, area,
                m -> isCleanerTarget(player, m))) {
            mob.setOnFireFor(5);
            float dealt = (mob instanceof BlightCreature || mob instanceof InfectedAnimal) ? damage : damage * 0.7F;
            mob.damage(world.getDamageSources().playerAttack(player), dealt);
        }
    }

    private static boolean pulse(ServerPlayerEntity player, int rank) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        int radius = rank >= 4 ? 9 : 6;
        addPoints(player, cleanseAround(world, player.getBlockPos(), radius));
        burnSwarm(player, player.getBoundingBox().expand(radius + 1.0), 8.0F);
        AbilityVfx.send(player, AbilityVfx.PULSE, 26, player.getId(), player.getPos(), Vec3d.ZERO, (float) radius);
        world.spawnParticles(CYAN_PLASMA, player.getX(), player.getY() + 0.6, player.getZ(),
                40, radius * 0.4, 0.5, radius * 0.4, 0.04);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.5F, 0.65F);
        return true;
    }

    private static boolean scan(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        var swarm = world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(48.0),
                mob -> mob instanceof BlightCreature || mob instanceof InfectedAnimal);
        swarm.forEach(mob -> mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 200, 0)));
        AbilityVfx.send(player, AbilityVfx.SCAN, 30, player.getId(), player.getPos().add(0.0, 1.0, 0.0),
                Vec3d.ZERO, 34.0F);
        player.sendMessage(Text.translatable("message.astralblight.scan", swarm.size()), true);
        world.playSound(null, player.getBlockPos(), ModSounds.TURRET, SoundCategory.PLAYERS, 1.0F, 1.8F);
        return true;
    }

    private static boolean inject(ServerPlayerEntity player) {
        player.swingHand(Hand.MAIN_HAND, true);
        player.removeStatusEffect(ModEffects.INFECTION);
        player.removeStatusEffect(StatusEffects.POISON);
        PlayerInfection.add(player, -15);
        player.heal(12.0F);
        AbilityVfx.send(player, AbilityVfx.INJECT, 28, player.getId(), player.getPos(), Vec3d.ZERO, 1.1F);
        player.getServerWorld().spawnParticles(CYAN_PLASMA,
                player.getX(), player.getBodyY(0.5), player.getZ(), 18, 0.4, 0.6, 0.4, 0.03);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.SUMMON,
                SoundCategory.PLAYERS, 0.8F, 1.8F);
        return true;
    }

    private static boolean grenade(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d start = player.getEyePos().subtract(0.0, 0.2, 0.0);
        Vec3d target = player.raycast(28.0, 1.0F, false).getPos();
        addPoints(player, cleanseAround(world, BlockPos.ofFloored(target), 3));
        burnSwarm(player, new Box(target, target).expand(4.2), 14.0F);
        AbilityVfx.send(player, AbilityVfx.GRENADE, 22, player.getId(), start, target, 4.2F);
        world.spawnParticles(ParticleTypes.FLAME, target.x, target.y + 0.3, target.z, 90, 1.4, 1.0, 1.4, 0.08);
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
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d to = hit.getPos().subtract(player.getPos());
        Vec3d pull = to.normalize().multiply(Math.min(2.4, 0.4 + to.length() * 0.11));
        player.setVelocity(pull.x, pull.y + 0.35, pull.z);
        player.velocityModified = true;
        SOFT_LANDING.put(player.getUuid(), 80);
        AbilityVfx.send(player, AbilityVfx.GRAPPLE, 18, player.getId(),
                player.getPos().add(0.0, 1.1, 0.0), hit.getPos(), 1.0F);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.DASH,
                SoundCategory.PLAYERS, 1.0F, 1.5F);
        return true;
    }

    /** Fires a searing orbital-grade plasma beam that pierces swarm mobs and purifies the ground. */
    private static boolean beam(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d start = player.getEyePos().subtract(0.0, 0.18, 0.0);
        Vec3d aim = player.getRotationVec(1.0F);
        HitResult hit = player.raycast(24.0, 1.0F, false);
        Vec3d end = hit.getType() == HitResult.Type.MISS ? start.add(aim.multiply(24.0)) : hit.getPos();
        double dist = start.distanceTo(end);
        int cleansed = 0;
        List<LivingEntity> damaged = new ArrayList<>();
        int steps = Math.max(4, (int) Math.ceil(dist * 1.5));
        for (int i = 1; i <= steps; i++) {
            Vec3d p = start.lerp(end, i / (double) steps);
            BlockPos bp = BlockPos.ofFloored(p);
            for (BlockPos around : BlockPos.iterate(bp.add(-1, -1, -1), bp.add(1, 1, 1))) {
                if (InfectionManager.cleanse(world, around.toImmutable())) {
                    cleansed++;
                }
            }
            for (LivingEntity mob : world.getEntitiesByClass(LivingEntity.class,
                    new Box(p, p).expand(1.5), m -> isCleanerTarget(player, m) && !damaged.contains(m))) {
                damaged.add(mob);
                mob.setOnFireFor(6);
                float dealt = (mob instanceof BlightCreature || mob instanceof InfectedAnimal) ? 14.0F : 9.0F;
                mob.damage(world.getDamageSources().playerAttack(player), dealt);
            }
        }
        addPoints(player, cleansed);
        AbilityVfx.send(player, AbilityVfx.BEAM, 18, player.getId(), start, end, 0.45F);
        world.spawnParticles(CYAN_PLASMA, end.x, end.y, end.z, 26, 0.5, 0.5, 0.5, 0.05);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.4F, 1.65F);
        world.playSound(null, player.getBlockPos(), ModSounds.FLAME, SoundCategory.PLAYERS, 1.3F, 1.3F);
        return true;
    }

    /** Deploys a 6-second purifying energy dome that repels the swarm and bolsters the Cleaner. */
    private static boolean shield(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        SHIELDS.put(player.getUuid(), 120);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 1, true, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 120, 1, true, false, false));
        AbilityVfx.send(player, AbilityVfx.SHIELD, 120, player.getId(), player.getPos(), Vec3d.ZERO, 4.3F);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.5F, 1.1F);
        world.playSound(null, player.getBlockPos(), ModSounds.TURRET, SoundCategory.PLAYERS, 1.0F, 1.4F);
        return true;
    }
}
