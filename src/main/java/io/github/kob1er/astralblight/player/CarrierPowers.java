package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.ModBlockTags;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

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
    private static final int SHOCKWAVE_COOLDOWN = 160;
    private static final int SUMMON_COOLDOWN = 900;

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
                (server, player, handler, buf, responseSender) -> server.execute(() -> shockwave(player)));
        ServerPlayNetworking.registerGlobalReceiver(ModPackets.SUMMON,
                (server, player, handler, buf, responseSender) -> server.execute(() -> summon(player)));
        // Vampirism from 75%.
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity attacker && !attacker.isSpectator()
                    && entity instanceof LivingEntity victim && victim.isAlive()
                    && attacker.getAttackCooldownProgress(0.5F) > 0.8F
                    && PlayerInfection.get(attacker) >= 75) {
                attacker.heal(1.5F);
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
                chitin(server, player, intensity);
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
                || helmet.isOf(ModItems.MEMBRANE_HELMET) || helmet.isOf(ModItems.CHITIN_HELMET)) {
            return;
        }
        give(player, StatusEffects.WEAKNESS, 60);
        if (infection >= 75 && server.getTicks() % 40 == 0) {
            player.setOnFireFor(2);
        }
    }

    /** Chitin grows into empty armor slots and mends itself from food or biomass. */
    private static void chitin(MinecraftServer server, ServerPlayerEntity player, float intensity) {
        grow(player, EquipmentSlot.HEAD, ModItems.CHITIN_HELMET);
        grow(player, EquipmentSlot.CHEST, ModItems.CHITIN_CHESTPLATE);
        grow(player, EquipmentSlot.LEGS, ModItems.CHITIN_LEGGINGS);
        grow(player, EquipmentSlot.FEET, ModItems.CHITIN_BOOTS);
        if (server.getTicks() % 60 != 0 || intensity < 0.5F && player.getHungerManager().getFoodLevel() < 18) {
            return;
        }
        for (ItemStack piece : player.getArmorItems()) {
            if (isChitin(piece) && piece.isDamaged()) {
                piece.setDamage(piece.getDamage() - 1);
            }
        }
    }

    private static boolean isChitin(ItemStack stack) {
        return stack.isOf(ModItems.CHITIN_HELMET) || stack.isOf(ModItems.CHITIN_CHESTPLATE)
                || stack.isOf(ModItems.CHITIN_LEGGINGS) || stack.isOf(ModItems.CHITIN_BOOTS);
    }

    private static void grow(ServerPlayerEntity player, EquipmentSlot slot, Item item) {
        if (!player.getEquippedStack(slot).isEmpty()) {
            return;
        }
        ItemStack piece = new ItemStack(item);
        // It is part of the body: it cannot be taken off and does not survive death.
        piece.addEnchantment(Enchantments.BINDING_CURSE, 1);
        piece.addEnchantment(Enchantments.VANISHING_CURSE, 1);
        player.equipStack(slot, piece);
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
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(9.0),
                entity -> entity != player && entity.isAlive() && !(entity instanceof BlightCreature)
                        && !(entity instanceof TameableEntity pet && pet.isTamed())
                        && !(entity instanceof ServerPlayerEntity other && PlayerInfection.isCarrier(other)))) {
            victim.damage(world.getDamageSources().playerAttack(player), 14.0F);
            victim.takeKnockback(2.4, player.getX() - victim.getX(), player.getZ() - victim.getZ());
            victim.velocityModified = true;
        }
        for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI / 24.0;
            world.spawnParticles(ParticleTypes.REVERSE_PORTAL,
                    player.getX() + Math.cos(angle) * 7.0, player.getY() + 0.5,
                    player.getZ() + Math.sin(angle) * 7.0, 6, 0.3, 0.3, 0.3, 0.05);
        }
        world.spawnParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getBodyY(0.5), player.getZ(),
                1, 0.0, 0.0, 0.0, 0.0);
        world.playSound(null, player.getBlockPos(), ModSounds.SHOCKWAVE, SoundCategory.PLAYERS, 2.0F, 1.0F);
        player.addExhaustion(4.0F);
    }

    private static void summon(ServerPlayerEntity player) {
        if (player.isSpectator() || !ready(player, SUMMON_READY, SUMMON_COOLDOWN, 1)) {
            return;
        }
        ServerWorld world = player.getServerWorld();
        for (int i = 0; i < 4; i++) {
            SporeScoutEntity scout = ModEntities.SPORE_SCOUT.spawn(world,
                    player.getBlockPos(), SpawnReason.MOB_SUMMONED);
            if (scout != null) {
                scout.serve(player, 1200);
            }
        }
        world.playSound(null, player.getBlockPos(), ModSounds.SUMMON, SoundCategory.PLAYERS, 1.5F, 1.0F);
        player.addExhaustion(6.0F);
    }
}
