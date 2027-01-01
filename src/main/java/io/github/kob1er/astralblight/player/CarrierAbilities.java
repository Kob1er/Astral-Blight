package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.network.PacketByteBuf;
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
    private static final UUID ARMOR_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a13");
    private static final UUID TOUGHNESS_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a14");
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f0a4c1e-5b0a-4f6e-9c55-0b6a3f1d2a12");
    private static final DustParticleEffect SINEW = new DustParticleEffect(new Vector3f(0.6F, 0.05F, 0.25F), 1.4F);

    private static final Map<UUID, Integer> GRAB_READY = new HashMap<>();
    private static final Map<UUID, Integer> ACID_READY = new HashMap<>();
    private static final Map<UUID, Integer> DASH_READY = new HashMap<>();

    private static final int GRAB_TICKS = 30;
    private static final Map<UUID, Grab> GRABS = new HashMap<>();

    private static final class Grab {
        final LivingEntity target;
        int ticks = GRAB_TICKS;

        Grab(LivingEntity target) {
            this.target = target;
        }
    }

    private CarrierAbilities() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CarrierAbilities::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            GRAB_READY.clear();
            ACID_READY.clear();
            DASH_READY.clear();
            GRABS.clear();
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
            hold(player);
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
            // As good as netherite: armor 20, toughness 12.
            modifier(player, EntityAttributes.GENERIC_ARMOR, ARMOR_ID, 20.0, carrier);
            modifier(player, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, TOUGHNESS_ID, 12.0, carrier);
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
        target.damage(world.getDamageSources().playerAttack(player), 5.0F);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 2));
        GRABS.put(player.getUuid(), new Grab(target));

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        buf.writeVarInt(target.getId());
        buf.writeVarInt(GRAB_TICKS);
        ServerPlayNetworking.send(player, ModPackets.GRAB_VISUAL, buf);
        for (ServerPlayerEntity watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, ModPackets.GRAB_VISUAL, PacketByteBufs.copy(buf));
            }
        }
        world.playSound(null, player.getBlockPos(), ModSounds.GRAB, SoundCategory.PLAYERS, 1.5F, 1.0F);
    }

    /** Each tick the tendrils drag the victim to a spot in front of the Carrier and crush it. */
    private static void hold(ServerPlayerEntity player) {
        Grab grab = GRABS.get(player.getUuid());
        if (grab == null) {
            return;
        }
        LivingEntity target = grab.target;
        if (--grab.ticks <= 0 || !player.isAlive() || !target.isAlive() || target.getWorld() != player.getWorld()) {
            GRABS.remove(player.getUuid());
            return;
        }
        Vec3d spot = player.getEyePos().add(player.getRotationVec(1.0F).multiply(2.6))
                .subtract(0.0, target.getHeight() * 0.5, 0.0);
        Vec3d move = spot.subtract(target.getPos()).multiply(0.3);
        if (move.length() > 1.6) {
            move = move.normalize().multiply(1.6);
        }
        target.setVelocity(move);
        target.velocityModified = true;
        target.fallDistance = 0.0F;
        if (grab.ticks % 10 == 0) {
            target.damage(player.getServerWorld().getDamageSources().playerAttack(player), 3.0F);
        }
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
