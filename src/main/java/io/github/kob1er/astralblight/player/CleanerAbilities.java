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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
 * The Cleaner's road: combat exo-suit scaling across 4 ranks, points for cleansing & slaying mobs,
 * and seven high-impact tactical tools.
 */
public final class CleanerAbilities {
    /** Points needed for ranks 1 to 4. */
    public static final int[] RANKS = {0, 100, 350, 900};
    /** The rank at which each of the seven abilities unlocks. */
    public static final int[] UNLOCK = {1, 1, 2, 2, 3, 3, 4};
    private static final int[] COOLDOWNS = {300, 240, 400, 140, 60, 140, 320};

    private static final UUID HEALTH_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a21");
    private static final UUID ARMOR_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a22");
    private static final UUID TOUGHNESS_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a23");
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a24");
    private static final UUID DAMAGE_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a25");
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
            if (attacker instanceof ServerPlayerEntity player && PlayerInfection.isCleaner(player)) {
                if (killed instanceof BlightCreature || killed instanceof InfectedAnimal) {
                    addPoints(player, 15);
                } else if (killed instanceof HostileEntity) {
                    addPoints(player, 5);
                }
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
            // Combat exo-suit scales powerfully from Rank 1 to Rank 4 and stacks with worn armor!
            double bonusHp = 2.0 + rank * 6.0;          // +8 / +14 / +20 / +26 HP (14..23 hearts)
            double bonusArmor = 2.0 + rank * 4.0;       // +6 / +10 / +14 / +18 armor
            double bonusTough = 2.0 + rank * 2.0;       // +4 / +6 / +8 / +10 toughness
            double bonusKb = 0.05 + rank * 0.15;        // +0.20..+0.65 knockback resistance
            double bonusDmg = 0.5 + rank * 1.65;        // +2.15 / +3.8 / +5.45 / +7.1 attack damage

            boolean grown = CarrierAbilities.modifier(player, EntityAttributes.GENERIC_MAX_HEALTH, HEALTH_ID, bonusHp, cleaner);
            CarrierAbilities.modifier(player, EntityAttributes.GENERIC_ARMOR, ARMOR_ID, bonusArmor, cleaner);
            CarrierAbilities.modifier(player, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, TOUGHNESS_ID, bonusTough, cleaner);
            CarrierAbilities.modifier(player, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, KNOCKBACK_ID, bonusKb, cleaner);
            CarrierAbilities.modifier(player, EntityAttributes.GENERIC_ATTACK_DAMAGE, DAMAGE_ID, bonusDmg, cleaner);
            if (grown && cleaner) {
                player.heal(8.0F);
            } else if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
            if (!cleaner) {
                continue;
            }
            // Respirator + exo-stimulants
            player.removeStatusEffect(StatusEffects.NAUSEA);
            player.removeStatusEffect(StatusEffects.DARKNESS);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, rank >= 4 ? 1 : 0, true, false, false));
            if (rank >= 2) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 0, true, false, false));
            }
            if (PlayerInfection.get(player) < 25) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, false, false));
            }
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
                player.getBoundingBox().expand(4.8), m -> isCleanerTarget(player, m))) {
            Vec3d push = mob.getPos().subtract(player.getPos());
            if (push.lengthSquared() < 1e-4) {
                push = new Vec3d(1.0, 0.2, 0.0);
            } else {
                push = push.normalize();
            }
            mob.setVelocity(push.x * 1.15, 0.35, push.z * 1.15);
            mob.velocityModified = true;
            mob.setOnFireFor(3);
            mob.damage(world.getDamageSources().playerAttack(player), 4.0F);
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

    private static void burnSwarm(ServerPlayerEntity player, Box area, float swarmDmg, float normalDmg, boolean knockback) {
        ServerWorld world = player.getServerWorld();
        for (LivingEntity mob : world.getEntitiesByClass(LivingEntity.class, area,
                m -> isCleanerTarget(player, m))) {
            mob.setOnFireFor(5);
            float dealt = (mob instanceof BlightCreature || mob instanceof InfectedAnimal) ? swarmDmg : normalDmg;
            mob.damage(world.getDamageSources().playerAttack(player), dealt);
            if (knockback) {
                mob.takeKnockback(1.8, player.getX() - mob.getX(), player.getZ() - mob.getZ());
                mob.addVelocity(0.0, 0.3, 0.0);
                mob.velocityModified = true;
            }
        }
    }

    private static boolean pulse(ServerPlayerEntity player, int rank) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        int radius = rank >= 4 ? 10 : 7;
        addPoints(player, cleanseAround(world, player.getBlockPos(), radius));
        burnSwarm(player, player.getBoundingBox().expand(radius + 1.0), 14.0F, 10.0F, true);
        AbilityVfx.send(player, AbilityVfx.PULSE, 26, player.getId(), player.getPos(), Vec3d.ZERO, (float) radius);
        world.spawnParticles(CYAN_PLASMA, player.getX(), player.getY() + 0.6, player.getZ(),
                40, radius * 0.4, 0.5, radius * 0.4, 0.04);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.5F, 0.65F);
        return true;
    }

    private static boolean scan(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        var enemies = world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(48.0),
                mob -> isCleanerTarget(player, mob));
        enemies.forEach(mob -> mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 240, 0)));
        // Tactical combat overdrive while scanner locks targets
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 160, 1, true, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 1, true, false, false));
        AbilityVfx.send(player, AbilityVfx.SCAN, 30, player.getId(), player.getPos().add(0.0, 1.0, 0.0),
                Vec3d.ZERO, 34.0F);
        player.sendMessage(Text.translatable("message.astralblight.scan", enemies.size()), true);
        world.playSound(null, player.getBlockPos(), ModSounds.TURRET, SoundCategory.PLAYERS, 1.0F, 1.8F);
        return true;
    }

    private static boolean inject(ServerPlayerEntity player) {
        player.swingHand(Hand.MAIN_HAND, true);
        player.removeStatusEffect(ModEffects.INFECTION);
        player.removeStatusEffect(StatusEffects.POISON);
        player.removeStatusEffect(StatusEffects.WITHER);
        player.removeStatusEffect(StatusEffects.WEAKNESS);
        PlayerInfection.add(player, -25);
        player.heal(16.0F);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 300, 1, true, false, false));
        AbilityVfx.send(player, AbilityVfx.INJECT, 28, player.getId(), player.getPos(), Vec3d.ZERO, 1.1F);
        player.getServerWorld().spawnParticles(CYAN_PLASMA,
                player.getX(), player.getBodyY(0.5), player.getZ(), 22, 0.4, 0.6, 0.4, 0.03);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.SUMMON,
                SoundCategory.PLAYERS, 0.8F, 1.8F);
        return true;
    }

    private static boolean grenade(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d start = player.getEyePos().subtract(0.0, 0.2, 0.0);
        Vec3d target = player.raycast(30.0, 1.0F, false).getPos();
        addPoints(player, cleanseAround(world, BlockPos.ofFloored(target), 3));
        burnSwarm(player, new Box(target, target).expand(4.8), 22.0F, 16.0F, true);
        AbilityVfx.send(player, AbilityVfx.GRENADE, 22, player.getId(), start, target, 4.8F);
        world.spawnParticles(ParticleTypes.FLAME, target.x, target.y + 0.3, target.z, 90, 1.5, 1.0, 1.5, 0.08);
        world.playSound(null, BlockPos.ofFloored(target), ModSounds.METEOR_BOOM, SoundCategory.PLAYERS,
                1.5F, 1.5F);
        return true;
    }

    private static boolean grapple(ServerPlayerEntity player) {
        HitResult hit = player.raycast(34.0, 1.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.sendMessage(Text.translatable("message.astralblight.no_anchor"), true);
            return false;
        }
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d to = hit.getPos().subtract(player.getPos());
        Vec3d pull = to.normalize().multiply(Math.min(2.5, 0.45 + to.length() * 0.11));
        player.setVelocity(pull.x, pull.y + 0.38, pull.z);
        player.velocityModified = true;
        SOFT_LANDING.put(player.getUuid(), 90);
        AbilityVfx.send(player, AbilityVfx.GRAPPLE, 18, player.getId(),
                player.getPos().add(0.0, 1.1, 0.0), hit.getPos(), 1.0F);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.DASH,
                SoundCategory.PLAYERS, 1.0F, 1.5F);
        return true;
    }

    /** Fires a searing orbital-grade plasma beam that pierces mobs and purifies the ground. */
    private static boolean beam(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d start = player.getEyePos().subtract(0.0, 0.18, 0.0);
        Vec3d aim = player.getRotationVec(1.0F);
        HitResult hit = player.raycast(28.0, 1.0F, false);
        Vec3d end = hit.getType() == HitResult.Type.MISS ? start.add(aim.multiply(28.0)) : hit.getPos();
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
                    new Box(p, p).expand(1.6), m -> isCleanerTarget(player, m) && !damaged.contains(m))) {
                damaged.add(mob);
                mob.setOnFireFor(6);
                float dealt = (mob instanceof BlightCreature || mob instanceof InfectedAnimal) ? 20.0F : 14.0F;
                mob.damage(world.getDamageSources().playerAttack(player), dealt);
            }
        }
        addPoints(player, cleansed);
        AbilityVfx.send(player, AbilityVfx.BEAM, 18, player.getId(), start, end, 0.5F);
        world.spawnParticles(CYAN_PLASMA, end.x, end.y, end.z, 26, 0.5, 0.5, 0.5, 0.05);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.4F, 1.65F);
        world.playSound(null, player.getBlockPos(), ModSounds.FLAME, SoundCategory.PLAYERS, 1.3F, 1.3F);
        return true;
    }

    /** Deploys an 8-second purifying energy dome that repels all hostile mobs and bolsters the Cleaner. */
    private static boolean shield(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        SHIELDS.put(player.getUuid(), 160);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 160, 1, true, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 160, 1, true, false, false));
        AbilityVfx.send(player, AbilityVfx.SHIELD, 160, player.getId(), player.getPos(), Vec3d.ZERO, 4.5F);
        world.playSound(null, player.getBlockPos(), ModSounds.OATH, SoundCategory.PLAYERS, 1.5F, 1.1F);
        world.playSound(null, player.getBlockPos(), ModSounds.TURRET, SoundCategory.PLAYERS, 1.0F, 1.4F);
        return true;
    }
}
