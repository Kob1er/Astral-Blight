package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The strength of a Carrier's body, and the tendril grab, acid burst and dash. */
public final class CarrierAbilities {
    private static final UUID HEALTH_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a11");
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a12");
    private static final DustParticleEffect SINEW = new DustParticleEffect(new Vector3f(0.6F, 0.05F, 0.25F), 1.4F);

    private static final Map<UUID, Integer> GRAB_READY = new HashMap<>();
    private static final Map<UUID, Integer> ACID_READY = new HashMap<>();
    private static final Map<UUID, Integer> DASH_READY = new HashMap<>();

    private CarrierAbilities() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CarrierAbilities::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            GRAB_READY.clear();
            ACID_READY.clear();
            DASH_READY.clear();
        });
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.GRAB,
                (server, player, handler, buf, responseSender) -> server.execute(() -> grab(player)));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.ACID,
                (server, player, handler, buf, responseSender) -> server.execute(() -> acid(player)));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.DASH,
                (server, player, handler, buf, responseSender) -> server.execute(() -> dash(player)));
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
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            boolean carrier = PlayerInfection.isCarrier(player);
            // A Carrier lands on its feet from any height.
            if (carrier) {
                player.fallDistance = 0.0F;
            }
            if (server.getTicks() % 10 != 0 || !player.isAlive()) {
                continue;
            }
            boolean grown = modifier(player, EntityAttributes.GENERIC_MAX_HEALTH, HEALTH_ID, 20.0, carrier);
            modifier(player, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, KNOCKBACK_ID, 0.6, carrier);
            if (grown && carrier) {
                player.heal(20.0F);
            } else if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
            if (carrier) {
                // Strength II.
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 1, true, false, false));
            }
        }
    }

    /** Adds or removes a modifier. True if it was added just now. */
    private static boolean modifier(ServerPlayerEntity player, EntityAttribute attribute, UUID id,
                                    double amount, boolean wanted) {
        EntityAttributeInstance instance = player.getAttributeInstance(attribute);
        if (instance == null) {
            return false;
        }
        boolean present = instance.getModifier(id) != null;
        if (wanted && !present) {
            instance.addPersistentModifier(new EntityAttributeModifier(id, "Carrier body", amount,
                    EntityAttributeModifier.Operation.ADDITION));
            return true;
        }
        if (!wanted && present) {
            instance.removeModifier(id);
        }
        return false;
    }

    private static boolean isEnemy(ServerPlayerEntity carrier, LivingEntity entity) {
        return entity != carrier && entity.isAlive() && !(entity instanceof BlightCreature)
                && !(entity instanceof TameableEntity pet && pet.isTamed())
                && !(entity instanceof ServerPlayerEntity other && PlayerInfection.isCarrier(other));
    }

    private static void cleave(ServerPlayerEntity player, LivingEntity struck) {
        ServerWorld world = player.getServerWorld();
        for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class, struck.getBoundingBox().expand(2.5),
                entity -> entity != struck && isEnemy(player, entity))) {
            other.damage(world.getDamageSources().playerAttack(player), 5.0F);
            world.spawnParticles(SINEW, other.getX(), other.getBodyY(0.5), other.getZ(), 12, 0.3, 0.3, 0.3, 0.0);
        }
    }

    /** Lashes out at whatever the Carrier is looking at and drags it in. */
    private static void grab(ServerPlayerEntity player) {
        if (player.isSpectator()) {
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
            if (to.length() < nearest && to.normalize().dotProduct(aim) > 0.96 && player.canSee(entity)) {
                nearest = to.length();
                target = entity;
            }
        }
        if (target == null) {
            player.sendMessage(Text.translatable("message.astralblight.no_target"), true);
            return;
        }
        if (!CarrierPowers.ready(player, GRAB_READY, 100, 2)) {
            return;
        }
        Vec3d pull = player.getPos().subtract(target.getPos()).normalize().multiply(Math.min(2.2, 0.5 + nearest * 0.11));
        target.damage(world.getDamageSources().playerAttack(player), 7.0F);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 2));
        target.setVelocity(pull.x, pull.y + 0.35, pull.z);
        target.velocityModified = true;
        Vec3d end = target.getBoundingBox().getCenter();
        for (int i = 1; i <= 24; i++) {
            Vec3d point = eye.subtract(0.0, 0.5, 0.0).lerp(end, i / 24.0);
            world.spawnParticles(SINEW, point.x, point.y, point.z, 3, 0.05, 0.05, 0.05, 0.0);
        }
        world.playSound(null, player.getBlockPos(), ModSounds.GRAB, SoundCategory.PLAYERS, 1.5F, 1.0F);
    }

    /** A fan of five acid blobs that leave poisonous puddles. */
    private static void acid(ServerPlayerEntity player) {
        if (player.isSpectator() || !CarrierPowers.ready(player, ACID_READY, 140, 3)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        Vec3d aim = player.getRotationVec(1.0F);
        for (int i = -2; i <= 2; i++) {
            Vec3d direction = aim.rotateY(i * 0.16F);
            AcidBlobEntity blob = new AcidBlobEntity(world, player);
            blob.setVelocity(direction.x, direction.y + 0.08, direction.z, 1.5F, 1.0F);
            world.spawnEntity(blob);
        }
        world.playSound(null, player.getBlockPos(), ModSounds.SCOUT_SPIT, SoundCategory.PLAYERS, 2.0F, 0.6F);
        player.addExhaustion(3.0F);
    }

    /** A leap where the Carrier is looking, tearing through whatever is just ahead. */
    private static void dash(ServerPlayerEntity player) {
        if (player.isSpectator() || !CarrierPowers.ready(player, DASH_READY, 70, 4)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        Vec3d aim = player.getRotationVec(1.0F);
        player.setVelocity(aim.x * 1.9, Math.max(0.3, aim.y * 1.3 + 0.2), aim.z * 1.9);
        player.velocityModified = true;
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().stretch(aim.multiply(6.0)).expand(1.0),
                entity -> isEnemy(player, entity))) {
            victim.damage(world.getDamageSources().playerAttack(player), 9.0F);
        }
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getBodyY(0.5), player.getZ(),
                50, 0.4, 0.6, 0.4, 0.1);
        world.playSound(null, player.getBlockPos(), ModSounds.DASH, SoundCategory.PLAYERS, 1.5F, 1.0F);
        player.addExhaustion(2.0F);
    }
}
