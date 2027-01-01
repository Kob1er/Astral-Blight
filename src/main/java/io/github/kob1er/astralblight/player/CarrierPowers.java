package io.github.kob1er.astralblight.player;


import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModBlockTags;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What infection does to a body: perks at 25, 50 and 75 percent, sunburn from 50,
 * and the full powers of an ascended Carrier.
 */
public final class CarrierPowers {
    private static final int SHOCKWAVE_COOLDOWN = 120;
    private static final int SUMMON_COOLDOWN = 900;
    private static final DustParticleEffect SHOCK_DUST = new DustParticleEffect(new Vector3f(0.75F, 0.1F, 0.85F), 2.0F);
    private static final DustParticleEffect CRIMSON_DUST = new DustParticleEffect(new Vector3f(0.85F, 0.08F, 0.32F), 1.6F);

    private static final Map<UUID, Integer> TIERS = new HashMap<>();
    private static final Set<UUID> HINTED = new HashSet<>();
    private static final Map<UUID, Integer> SHOCKWAVE_READY = new HashMap<>();
    private static final Map<UUID, Integer> SUMMON_READY = new HashMap<>();

    private CarrierPowers() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CarrierPowers::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            TIERS.clear();
            HINTED.clear();
            SHOCKWAVE_READY.clear();
            SUMMON_READY.clear();
        });
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.SHOCKWAVE,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 0);
                    } else {
                        shockwave(player);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.MIMICRY,
                (server, player, handler, buf, responseSender) -> server.execute(() -> toggleMimicry(player)));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.SUMMON,
                (server, player, handler, buf, responseSender) -> server.execute(() -> {
                    if (PlayerInfection.isCleaner(player)) {
                        CleanerAbilities.use(player, 1);
                    } else {
                        summon(player);
                    }
                }));
        // Vampirism from 75%.
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity attacker && !attacker.isSpectator()
                    && entity instanceof LivingEntity victim && victim.isAlive()
                    && attacker.getAttackCooldownProgress(0.5F) > 0.8F
                    && PlayerInfection.get(attacker) >= 75) {
                attacker.heal(PlayerInfection.isAlpha(attacker) ? 4.0F : PlayerInfection.isCarrier(attacker) ? 3.0F : 1.5F);
            }
            return ActionResult.PASS;
        });
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 10 != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            int infection = PlayerInfection.get(player);
            boolean carrier = PlayerInfection.isCarrier(player);
            announce(player, carrier ? 4 : infection >= 75 ? 3 : infection >= 50 ? 2 : infection >= 25 ? 1 : 0);
            ServerWorld world = player.getServerWorld();
            float intensity = world.getRegistryKey() == World.OVERWORLD
                    ? InfectionManager.intensity(InfectionState.get(world), player.getX(), player.getZ())
                    : 0.0F;

            if (infection >= 25) {
                // Spores no longer choke: no nausea or blindness from them.
                player.removeStatusEffect(StatusEffects.NAUSEA);
                player.removeStatusEffect(StatusEffects.DARKNESS);
                if (intensity >= 0.5F) {
                    give(player, StatusEffects.NIGHT_VISION, 260);
                }
            }
            if (infection >= 50) {
                give(player, StatusEffects.SPEED, 40);
                give(player, StatusEffects.JUMP_BOOST, 40);
                BlockPos below = player.getBlockPos().down();
                if (server.getTicks() % 40 == 0 && world.getBlockState(below).isIn(ModBlockTags.SAMPLEABLE)) {
                    player.heal(1.0F);
                }
                sunburn(server, player, infection, intensity);
            }
            if (carrier) {
                player.removeStatusEffect(ModEffects.INFECTION);
                player.removeStatusEffect(StatusEffects.POISON);
                if (!PlayerInfection.isDisguised(player)) {
                    shed(player);
                }
            }
        }
    }

    private static void give(ServerPlayerEntity player, StatusEffect effect, int ticks) {
        player.addStatusEffect(new StatusEffectInstance(effect, ticks, 0, true, false, false));
    }

    private static void announce(ServerPlayerEntity player, int tier) {
        Integer previous = TIERS.put(player.getUuid(), tier);
        // At 100% without having chosen yet, point the way to the choice.
        boolean full = !PlayerInfection.isCarrier(player) && PlayerInfection.get(player) >= PlayerInfection.MAX;
        if (full && HINTED.add(player.getUuid())) {
            CoreHint.send(player);
        } else if (!full) {
            HINTED.remove(player.getUuid());
        }
        if (previous != null && tier > previous) {
            player.sendMessage(Text.translatable("message.astralblight.tier" + tier)
                    .formatted(Formatting.DARK_PURPLE), false);
        }
    }

    /** Sunlight hurts, unless the player wears a membrane or chitin helmet or stands in the fog. */
    private static void sunburn(MinecraftServer server, ServerPlayerEntity player, int infection, float intensity) {
        ServerWorld world = player.getServerWorld();
        ItemStack helmet = player.getEquippedStack(EquipmentSlot.HEAD);
        if (player.getAbilities().creativeMode || intensity >= 0.5F || world.getRegistryKey() != World.OVERWORLD
                || !world.isDay() || world.isRaining()
                || !world.isSkyVisible(BlockPos.ofFloored(player.getEyePos()))
                || helmet.isOf(ModItems.MEMBRANE_HELMET) || helmet.isOf(ModItems.CHITIN_HELMET)
                || PlayerInfection.isCarrier(player)) {
            return;
        }
        give(player, StatusEffects.WEAKNESS, 60);
        if (infection >= 75 && server.getTicks() % 40 == 0) {
            player.setOnFireFor(2);
        }
    }

    /**
     * A Carrier's body rejects armor. (The Alpha's human disguise will be the exception.)
     * The chitin armor grown by older versions simply falls away.
     */
    private static void shed(ServerPlayerEntity player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack worn = player.getEquippedStack(slot);
            if (worn.isEmpty()) {
                continue;
            }
            ItemStack removed = worn.copy();
            player.equipStack(slot, ItemStack.EMPTY);
            if (!isChitin(removed) || EnchantmentHelper.getLevel(Enchantments.BINDING_CURSE, removed) == 0) {
                player.getInventory().offerOrDrop(removed);
                player.sendMessage(Text.translatable("message.astralblight.no_armor"), true);
            }
        }
    }

    private static boolean isChitin(ItemStack stack) {
        return stack.isOf(ModItems.CHITIN_HELMET) || stack.isOf(ModItems.CHITIN_CHESTPLATE)
                || stack.isOf(ModItems.CHITIN_LEGGINGS) || stack.isOf(ModItems.CHITIN_BOOTS);
    }

    /** Starts a cooldown and tells the client, or explains why the power cannot be used. */
    static boolean ready(ServerPlayerEntity player, Map<UUID, Integer> cooldowns, int cooldown, int ability) {
        if (!PlayerInfection.isCarrier(player)) {
            player.sendMessage(Text.translatable("message.astralblight.not_carrier"), true);
            return false;
        }
        int now = player.getServer().getTicks();
        int readyAt = cooldowns.getOrDefault(player.getUuid(), 0);
        if (now < readyAt) {
            player.sendMessage(Text.translatable("message.astralblight.cooldown", (readyAt - now) / 20 + 1), true);
            return false;
        }
        cooldowns.put(player.getUuid(), now + cooldown);
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(ability);
        buf.writeVarInt(cooldown);
        ServerPlayNetworking.send(player, ModPackets.COOLDOWN, buf);
        return true;
    }

    private static void shockwave(ServerPlayerEntity player) {
        if (player.isSpectator() || !ready(player, SHOCKWAVE_READY, SHOCKWAVE_COOLDOWN, 0)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(9.0),
                entity -> entity != player && entity.isAlive()
                        && !(entity instanceof SporeScoutEntity scout && scout.isAllied())
                        && !(entity instanceof TameableEntity pet && pet.isTamed())
                        && !(entity instanceof ServerPlayerEntity other && PlayerInfection.isCarrier(other)))) {
            victim.damage(world.getDamageSources().playerAttack(player), 18.0F);
            victim.takeKnockback(2.4, player.getX() - victim.getX(), player.getZ() - victim.getZ());
            victim.addVelocity(0.0, 0.35, 0.0);
            victim.velocityModified = true;
        }
        Vec3d origin = player.getPos();
        AbilityVfx.send(player, AbilityVfx.SHOCKWAVE, 24, player.getId(), origin, Vec3d.ZERO, 9.0F);
        for (int i = 0; i < 36; i++) {
            double angle = i * Math.PI / 18.0;
            world.spawnParticles(i % 2 == 0 ? SHOCK_DUST : CRIMSON_DUST,
                    origin.x + Math.cos(angle) * 4.5, origin.y + 0.35,
                    origin.z + Math.sin(angle) * 4.5, 3, 0.3, 0.25, 0.3, 0.04);
        }
        world.spawnParticles(ParticleTypes.SOUL, origin.x, origin.y + 0.8, origin.z, 18, 1.5, 0.5, 1.5, 0.05);
        world.playSound(null, player.getBlockPos(), ModSounds.SHOCKWAVE, SoundCategory.PLAYERS, 2.0F, 0.95F);
        player.addExhaustion(4.0F);
    }

    private static void toggleMimicry(ServerPlayerEntity player) {
        if (player.isSpectator()) {
            return;
        }
        if (!PlayerInfection.isAlpha(player)) {
            player.sendMessage(Text.translatable("message.astralblight.not_alpha"), true);
            return;
        }
        boolean disguised = PlayerInfection.toggleDisguise(player);
        ServerWorld world = player.getServerWorld();
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getBodyY(0.5), player.getZ(),
                45, 0.45, 0.85, 0.45, 0.08);
        world.playSound(null, player.getBlockPos(), ModSounds.STRIDER_TELEPORT, SoundCategory.PLAYERS, 1.2F,
                disguised ? 1.3F : 0.7F);
        player.sendMessage(Text.translatable(disguised
                ? "message.astralblight.mimicry_on"
                : "message.astralblight.mimicry_off").formatted(Formatting.DARK_PURPLE), true);
    }

    private static void summon(ServerPlayerEntity player) {
        if (player.isSpectator() || !ready(player, SUMMON_READY, SUMMON_COOLDOWN, 1)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        player.swingHand(Hand.MAIN_HAND, true);
        Vec3d center = player.getPos();
        AbilityVfx.send(player, AbilityVfx.SUMMON, 34, player.getId(), center, Vec3d.ZERO, 3.2F);
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI * 0.5 + Math.PI * 0.25;
            BlockPos spawnPos = BlockPos.ofFloored(
                    center.x + Math.cos(angle) * 2.4, center.y, center.z + Math.sin(angle) * 2.4);
            SporeScoutEntity scout = ModEntities.SPORE_SCOUT.spawn(world, spawnPos, SpawnReason.MOB_SUMMONED);
            if (scout != null) {
                scout.serve(player, 1200);
                world.spawnParticles(CRIMSON_DUST, scout.getX(), scout.getY() + 0.5, scout.getZ(),
                        16, 0.3, 0.4, 0.3, 0.04);
            }
        }
        world.playSound(null, player.getBlockPos(), ModSounds.SUMMON, SoundCategory.PLAYERS, 1.6F, 0.9F);
        player.addExhaustion(6.0F);
    }
}
