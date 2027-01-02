package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The strength of a Carrier's body, tentacle flight, tendril grab, acid burst, dash, spike surge and life siphon. */
public final class CarrierAbilities {
    private static final UUID HEALTH_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a11");
    private static final UUID ARMOR_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a13");
    private static final UUID TOUGHNESS_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a14");
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a12");
    private static final UUID DAMAGE_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a15");
    private static final DustParticleEffect SINEW = new DustParticleEffect(new Vector3f(0.6F, 0.05F, 0.25F), 1.4F);
    private static final DustParticleEffect VIOLET_SLASH = new DustParticleEffect(new Vector3f(0.75F, 0.12F, 0.92F), 1.5F);

    private static final Map<UUID, Integer> GRAB_READY = new HashMap<>();
    private static final Map<UUID, Integer> ACID_READY = new HashMap<>();
    private static final Map<UUID, Integer> DASH_READY = new HashMap<>();
    private static final Map<UUID, Integer> SPIKES_READY = new HashMap<>();
    private static final Map<UUID, Integer> SIPHON_READY = new HashMap<>();

    /** Players currently granted double-space tentacle hover-flight by Astral Blight. */
    private static final Set<UUID> TENDRIL_FLIGHT = new HashSet<>();
    /** Grace ticks before losing tentacle grip when briefly crossing a gap. */
    private static final Map<UUID, Integer> FLIGHT_GRACE = new HashMap<>();

    /** Hold victim for up to 6 seconds (120 ticks); pressing V again hurls the victim away. */
    private static final int GRAB_TICKS = 120;
    private static final int GRAB_COOLDOWN = 140;
    private static final Map<UUID, Grab> GRABS = new HashMap<>();
    private static final Map<UUID, Siphon> SIPHONS = new HashMap<>();

    private static final class Grab {
        final LivingEntity target;
        final boolean hadNoGravity;
        int ticks = GRAB_TICKS;

        Grab(LivingEntity target) {
            this.target = target;
            this.hadNoGravity = target.hasNoGravity();
        }
    }

    private static final class Siphon {
        final List<LivingEntity> targets;
        int ticks = 70;

        Siphon(List<LivingEntity> targets) {
            this.targets = targets;
        }
    }

    private CarrierAbilities() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CarrierAbilities::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> {
                    release(handler.player, false);
                    SIPHONS.remove(handler.player.getUuid());
                    TENDRIL_FLIGHT.remove(handler.player.getUuid());
                    FLIGHT_GRACE.remove(handler.player.getUuid());
                }));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Grab grab : GRABS.values()) {
                grab.target.setNoGravity(grab.hadNoGravity);
            }
            GRAB_READY.clear();
            ACID_READY.clear();
            DASH_READY.clear();
            SPIKES_READY.clear();
            SIPHON_READY.clear();
            GRABS.clear();
            SIPHONS.clear();
            TENDRIL_FLIGHT.clear();
            FLIGHT_GRACE.clear();
        });
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.GRAB,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 2);
                    } else {
                        grab(player);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.ACID,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 3);
                    } else {
                        acid(player);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.DASH,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 4);
                    } else {
                        dash(player);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.SPIKES,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 5);
                    } else {
                        spikes(player);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.SIPHON,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 6);
                    } else {
                        siphon(player);
                    }
                }));
        // The tendrils lash whatever stands next to the one being struck.
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity attacker && !attacker.isSpectator()
                    && entity instanceof LivingEntity victim && PlayerInfection.isCarrier(attacker)
                    && attacker.getAttackCooldownProgress(0.5F) > 0.8F) {
                cleave(attacker, victim);
            }
            return ActionResult.PASS;
        });
    }

    private static void tick(MinecraftServer server) {
        int ticks = server.getTicks();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            hold(player);
            tickSiphon(player);
            boolean carrier = PlayerInfection.isCarrier(player);
            if (carrier) {
                player.fallDistance = 0.0F;
            }
            if (ticks % 4 == 0) {
                tickTendrilFlight(player);
            }
            if (ticks % 10 != 0 || !player.isAlive()) {
                continue;
            }
            boolean alpha = PlayerInfection.isAlpha(player);
            double bonusHp = alpha ? 40.0 : 30.0;
            double bonusDmg = alpha ? 6.0 : 4.0;
            boolean grown = modifier(player, EntityAttributes.GENERIC_MAX_HEALTH, HEALTH_ID, bonusHp, carrier);
            modifier(player, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, KNOCKBACK_ID, 0.8, carrier);
            modifier(player, EntityAttributes.GENERIC_ATTACK_DAMAGE, DAMAGE_ID, bonusDmg, carrier);
            // Superior natural carapace while in monstrous form; disguised Alpha wears real armor.
            boolean naturalArmor = carrier && !PlayerInfection.isDisguised(player);
            modifier(player, EntityAttributes.GENERIC_ARMOR, ARMOR_ID, alpha ? 24.0 : 22.0, naturalArmor);
            modifier(player, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, TOUGHNESS_ID, alpha ? 16.0 : 14.0, naturalArmor);
            if (grown && carrier) {
                player.heal((float) bonusHp);
            } else if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
            if (carrier) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 1, true, false, false));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, false, false));
            }
        }
    }

    /**
     * Grants native double-space creative-like flight exclusively to an undisguised Alpha
     * whenever their tentacles can reach solid blocks (within 8 blocks in any direction).
     * Leaving solid reach drops grip.
     */
    private static void tickTendrilFlight(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        if (player.getAbilities().creativeMode || player.isSpectator()) {
            TENDRIL_FLIGHT.remove(id);
            FLIGHT_GRACE.remove(id);
            return;
        }
        boolean eligible = PlayerInfection.isAlpha(player) && player.isAlive() && !PlayerInfection.isDisguised(player);
        boolean anchored = eligible && hasSolidAnchor(player.getServerWorld(), player);
        if (anchored) {
            FLIGHT_GRACE.put(id, 3); // 12 ticks (0.6s) grace over small gaps
        } else {
            int left = FLIGHT_GRACE.getOrDefault(id, 0);
            if (eligible && left > 0) {
                FLIGHT_GRACE.put(id, left - 1);
                anchored = true;
            } else {
                FLIGHT_GRACE.remove(id);
            }
        }

        if (anchored) {
            boolean changed = false;
            if (!player.getAbilities().allowFlying) {
                player.getAbilities().allowFlying = true;
                changed = true;
            }
            if (Math.abs(player.getAbilities().getFlySpeed() - 0.068F) > 0.002F) {
                player.getAbilities().setFlySpeed(0.068F);
                changed = true;
            }
            TENDRIL_FLIGHT.add(id);
            if (changed) {
                player.sendAbilitiesUpdate();
            }
        } else if (TENDRIL_FLIGHT.remove(id)) {
            player.getAbilities().flying = false;
            player.getAbilities().allowFlying = false;
            player.getAbilities().setFlySpeed(0.05F);
            player.sendAbilitiesUpdate();
        }
    }

    /** True if any solid block is within 8 blocks for the Carrier's tentacles to grip. */
    private static boolean hasSolidAnchor(ServerWorld world, ServerPlayerEntity player) {
        BlockPos origin = player.getBlockPos();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        // Fast vertical check (ground beneath & ceiling above)
        for (int dy = -1; dy >= -8; dy--) {
            pos.set(origin.getX(), origin.getY() + dy, origin.getZ());
            if (isGrippable(world, pos)) {
                return true;
            }
        }
        for (int dy = 2; dy <= 8; dy++) {
            pos.set(origin.getX(), origin.getY() + dy, origin.getZ());
            if (isGrippable(world, pos)) {
                return true;
            }
        }
        // Fast 3D sparse grid within radius 8 (step 2 -> checks walls, pillars, trees, cliffs in all directions)
        for (int r = 2; r <= 8; r += 2) {
            for (int dx = -r; dx <= r; dx += 2) {
                for (int dz = -r; dz <= r; dz += 2) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) {
                        continue;
                    }
                    if (dx * dx + dz * dz > 68) {
                        continue;
                    }
                    for (int dy = -4; dy <= 4; dy += 2) {
                        pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        if (isGrippable(world, pos)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isGrippable(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isAir() && !state.getCollisionShape(world, pos).isEmpty();
    }

    /** Adds, updates or removes a modifier. True if it was added or changed just now. */
    static boolean modifier(ServerPlayerEntity player, EntityAttribute attribute, UUID id,
                            double amount, boolean wanted) {
        EntityAttributeInstance instance = player.getAttributeInstance(attribute);
        if (instance == null) {
            return false;
        }
        EntityAttributeModifier present = instance.getModifier(id);
        if (present != null && (!wanted || present.getValue() != amount)) {
            instance.removeModifier(id);
            present = null;
        }
        if (wanted && present == null) {
            instance.addPersistentModifier(new EntityAttributeModifier(id, "Astral Blight path", amount,
                    EntityAttributeModifier.Operation.ADDITION));
            return true;
        }
        return false;
    }

    private static boolean isEnemy(ServerPlayerEntity carrier, LivingEntity entity) {
        return entity != carrier && entity.isAlive()
                && !(entity instanceof SporeScoutEntity scout && scout.isAllied())
                && !(entity instanceof TameableEntity pet && pet.isTamed())
                && !(entity instanceof ServerPlayerEntity other && PlayerInfection.isCarrier(other));
    }

    private static void cleave(ServerPlayerEntity player, LivingEntity struck) {
        ServerWorld world = player.getServerWorld();
        for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class, struck.getBoundingBox().expand(2.8),
                entity -> entity != struck && isEnemy(player, entity))) {
            other.damage(world.getDamageSources().playerAttack(player), 7.0F);
            world.spawnParticles(SINEW, other.getX(), other.getBodyY(0.5), other.getZ(), 12, 0.3, 0.3, 0.3, 0.0);
        }
    }

    private static void sendGrabVisual(ServerPlayerEntity player, int targetId, int duration) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        buf.writeVarInt(targetId);
        buf.writeVarInt(duration);
        ServerPlayNetworking.send(player, ModPackets.GRAB_VISUAL, buf);
        for (ServerPlayerEntity watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, ModPackets.GRAB_VISUAL, PacketByteBufs.copy(buf));
            }
        }
    }

    private static void release(ServerPlayerEntity player, boolean hurl) {
        Grab grab = GRABS.remove(player.getUuid());
        if (grab == null) {
            return;
        }
        LivingEntity target = grab.target;
        target.setNoGravity(grab.hadNoGravity);
        if (hurl && target.isAlive() && target.getWorld() == player.getWorld()) {
            Vec3d aim = player.getRotationVec(1.0F);
            target.setVelocity(aim.x * 2.2, Math.max(0.35, aim.y * 1.4 + 0.4), aim.z * 2.2);
            target.velocityModified = true;
            ServerWorld world = player.getServerWorld();
            target.damage(world.getDamageSources().playerAttack(player), 6.0F);
            world.spawnParticles(SINEW, target.getX(), target.getBodyY(0.5), target.getZ(),
                    20, 0.4, 0.4, 0.4, 0.08);
            world.playSound(null, player.getBlockPos(), ModSounds.DASH, SoundCategory.PLAYERS, 1.2F, 1.2F);
        }
        sendGrabVisual(player, -1, 0);
    }

    /** Lashes out at whatever the Carrier is looking at and holds it in tendrils; press again to hurl. */
    private static void grab(ServerPlayerEntity player) {
        if (player.isSpectator()) {
            return;
        }
        if (GRABS.containsKey(player.getUuid())) {
            release(player, true);
            return;
        }
        ServerWorld world = player.getServerWorld();
        Vec3d eye = player.getEyePos();
        Vec3d aim = player.getRotationVec(1.0F);
        LivingEntity target = null;
        double nearest = 18.0;
        for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(18.0), entity -> isEnemy(player, entity))) {
            Vec3d to = entity.getBoundingBox().getCenter().subtract(eye);
            if (to.length() < nearest && to.normalize().dotProduct(aim) > 0.93 && player.canSee(entity)) {
                nearest = to.length();
                target = entity;
            }
        }
        if (target == null) {
            player.sendMessage(Text.translatable("message.astralblight.no_target"), true);
            return;
        }
        if (!CarrierPowers.ready(player, GRAB_READY, GRAB_COOLDOWN, 2)) {
            return;
        }
        target.damage(world.getDamageSources().playerAttack(player), 5.0F);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 4, true, false, false));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 1, true, false, false));
        Grab grab = new Grab(target);
        target.setNoGravity(true);
        GRABS.put(player.getUuid(), grab);
        sendGrabVisual(player, target.getId(), GRAB_TICKS);
        world.playSound(null, player.getBlockPos(), ModSounds.GRAB, SoundCategory.PLAYERS, 1.5F, 1.0F);
    }

    /** Each tick the tendrils hold the victim firmly in front of the Carrier and crush it. */
    private static void hold(ServerPlayerEntity player) {
        Grab grab = GRABS.get(player.getUuid());
        if (grab == null) {
            return;
        }
        LivingEntity target = grab.target;
        if (--grab.ticks <= 0 || !player.isAlive() || !PlayerInfection.isCarrier(player)
                || !target.isAlive() || target.isRemoved() || target.getWorld() != player.getWorld()) {
            release(player, false);
            return;
        }
        Vec3d spot = player.getEyePos().add(player.getRotationVec(1.0F).multiply(2.8))
                .subtract(0.0, target.getHeight() * 0.5, 0.0);
        Vec3d move = spot.subtract(target.getPos()).multiply(0.45);
        if (move.length() > 1.8) {
            move = move.normalize().multiply(1.8);
        }
        target.setVelocity(move);
        target.velocityModified = true;
        target.fallDistance = 0.0F;
        if (target instanceof MobEntity mob) {
            mob.getNavigation().stop();
        }
        if (grab.ticks % 20 == 0) {
            ServerWorld world = player.getServerWorld();
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 4, true, false, false));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 30, 1, true, false, false));
            target.damage(world.getDamageSources().playerAttack(player), 3.5F);
            world.spawnParticles(SINEW, target.getX(), target.getBodyY(0.5), target.getZ(),
                    10, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** A fan of five acid blobs with a glowing toxic muzzle blast. */
    private static void acid(ServerPlayerEntity player) {
        if (player.isSpectator() || !CarrierPowers.ready(player, ACID_READY, 110, 3)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d eye = player.getEyePos().subtract(0.0, 0.15, 0.0);
        Vec3d aim = player.getRotationVec(1.0F);
        AbilityVfx.send(player, AbilityVfx.ACID, 16, player.getId(), eye, aim, 4.5F);
        for (int i = -2; i <= 2; i++) {
            Vec3d direction = aim.rotateY(i * 0.16F);
            AcidBlobEntity blob = new AcidBlobEntity(world, player);
            blob.setVelocity(direction.x, direction.y + 0.08, direction.z, 1.55F, 0.8F);
            world.spawnEntity(blob);
        }
        world.playSound(null, player.getBlockPos(), ModSounds.SCOUT_SPIT, SoundCategory.PLAYERS, 2.0F, 0.6F);
        player.addExhaustion(2.0F);
    }

    /** A ferocious void-claw lunge tearing through whatever is ahead. */
    private static void dash(ServerPlayerEntity player) {
        if (player.isSpectator() || !CarrierPowers.ready(player, DASH_READY, 60, 4)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d start = player.getPos().add(0.0, 1.0, 0.0);
        Vec3d aim = player.getRotationVec(1.0F);
        Vec3d end = start.add(aim.multiply(8.5));
        AbilityVfx.send(player, AbilityVfx.DASH, 18, player.getId(), start, end, 1.4F);

        player.setVelocity(aim.x * 1.95, Math.max(0.32, aim.y * 1.3 + 0.2), aim.z * 1.95);
        player.velocityModified = true;
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().stretch(aim.multiply(7.5)).expand(1.3),
                entity -> isEnemy(player, entity))) {
            victim.damage(world.getDamageSources().playerAttack(player), 13.0F);
            world.spawnParticles(SINEW, victim.getX(), victim.getBodyY(0.5), victim.getZ(),
                    16, 0.35, 0.4, 0.35, 0.05);
        }
        world.spawnParticles(VIOLET_SLASH, start.x, start.y, start.z, 26, 0.5, 0.6, 0.5, 0.08);
        world.playSound(null, player.getBlockPos(), ModSounds.DASH, SoundCategory.PLAYERS, 1.6F, 0.9F);
        player.addExhaustion(1.5F);
    }

    /** Erupts a line of giant jagged chitin spikes out of the earth in front of the Carrier. */
    private static void spikes(ServerPlayerEntity player) {
        if (player.isSpectator() || !CarrierPowers.ready(player, SPIKES_READY, 100, 5)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d look = player.getRotationVec(1.0F);
        Vec3d flat = new Vec3d(look.x, 0.0, look.z);
        if (flat.lengthSquared() < 1e-4) {
            flat = new Vec3d(0.0, 0.0, 1.0);
        } else {
            flat = flat.normalize();
        }
        Vec3d origin = player.getPos();
        int count = 8;
        int[] heights = new int[count];
        List<LivingEntity> hit = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double dist = 2.0 + i * 1.65;
            double sx = origin.x + flat.x * dist;
            double sz = origin.z + flat.z * dist;
            int sy = findSurfaceY(world, (int) Math.floor(sx), (int) Math.floor(origin.y), (int) Math.floor(sz));
            heights[i] = sy;
            Box box = new Box(sx - 1.9, sy - 1.5, sz - 1.9, sx + 1.9, sy + 4.4, sz + 1.9);
            for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class, box,
                    entity -> isEnemy(player, entity) && !hit.contains(entity))) {
                hit.add(victim);
                victim.damage(world.getDamageSources().playerAttack(player), 15.0F);
                victim.addVelocity(flat.x * 0.25, 0.82, flat.z * 0.25);
                victim.velocityModified = true;
                victim.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 120, 1));
                victim.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
            }
            world.spawnParticles(SINEW, sx, sy + 0.4, sz, 10, 0.45, 0.4, 0.45, 0.05);
        }
        AbilityVfx.send(player, AbilityVfx.SPIKES, 30, player.getId(), origin, flat, 14.0F, heights);
        world.playSound(null, player.getBlockPos(), ModSounds.BLIGHT_CRUNCH, SoundCategory.PLAYERS, 2.0F, 0.65F);
        world.playSound(null, player.getBlockPos(), ModSounds.SHOCKWAVE, SoundCategory.PLAYERS, 1.3F, 1.35F);
        player.addExhaustion(2.5F);
    }

    private static int findSurfaceY(ServerWorld world, int x, int baseY, int z) {
        BlockPos.Mutable pos = new BlockPos.Mutable(x, baseY + 3, z);
        for (int dy = 3; dy >= -4; dy--) {
            pos.set(x, baseY + dy, z);
            if (world.getBlockState(pos).isSolidBlock(world, pos) && world.getBlockState(pos.up()).isAir()) {
                return baseY + dy + 1;
            }
        }
        return baseY;
    }

    /** Latches crimson bio-tethers onto nearby foes, draining their life to heal the Carrier. */
    private static void siphon(ServerPlayerEntity player) {
        if (player.isSpectator()) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        List<LivingEntity> victims = world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(11.5), entity -> isEnemy(player, entity) && player.canSee(entity));
        if (victims.isEmpty()) {
            player.sendMessage(Text.translatable("message.astralblight.no_siphon_target"), true);
            return;
        }
        if (!CarrierPowers.ready(player, SIPHON_READY, 180, 6)) {
            return;
        }
        player.swingHand(Hand.MAIN_HAND, true);
        if (victims.size() > 6) {
            victims = new ArrayList<>(victims.subList(0, 6));
        }
        int[] ids = new int[victims.size()];
        for (int i = 0; i < victims.size(); i++) {
            ids[i] = victims.get(i).getId();
        }
        SIPHONS.put(player.getUuid(), new Siphon(victims));
        AbilityVfx.send(player, AbilityVfx.SIPHON, 70, player.getId(), player.getPos(), Vec3d.ZERO, 11.5F, ids);
        world.playSound(null, player.getBlockPos(), ModSounds.STRIDER_TELEPORT, SoundCategory.PLAYERS, 1.5F, 0.7F);
        world.playSound(null, player.getBlockPos(), ModSounds.BLIGHT_HUM, SoundCategory.PLAYERS, 1.2F, 1.25F);
        player.addExhaustion(2.0F);
    }

    private static void tickSiphon(ServerPlayerEntity player) {
        Siphon siphon = SIPHONS.get(player.getUuid());
        if (siphon == null) {
            return;
        }
        if (--siphon.ticks <= 0 || !player.isAlive() || !PlayerInfection.isCarrier(player)) {
            SIPHONS.remove(player.getUuid());
            return;
        }
        if (siphon.ticks % 10 != 0) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        int drained = 0;
        for (LivingEntity victim : siphon.targets) {
            if (!victim.isAlive() || victim.isRemoved() || victim.getWorld() != world
                    || victim.squaredDistanceTo(player) > 196.0) {
                continue;
            }
            victim.damage(world.getDamageSources().magic(), 3.5F);
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 25, 1, true, false, false));
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 25, 0, true, false, false));
            world.spawnParticles(SINEW, victim.getX(), victim.getBodyY(0.5), victim.getZ(),
                    8, 0.25, 0.35, 0.25, 0.03);
            drained++;
        }
        if (drained > 0) {
            player.heal(drained * 2.5F);
            world.spawnParticles(VIOLET_SLASH, player.getX(), player.getBodyY(0.6), player.getZ(),
                    6, 0.35, 0.4, 0.35, 0.02);
        } else {
            SIPHONS.remove(player.getUuid());
        }
    }
}
