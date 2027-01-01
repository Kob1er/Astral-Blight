package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.network.ModPackets;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Infection percent per player. Stored with the world, so it survives death,
 * dimension changes and restarts.
 */
public class PlayerInfection extends PersistentState {
    private static final String ID = "astralblight_players";
    public static final int MAX = 100;

    private final Map<UUID, Integer> values = new HashMap<>();

    /** Players who chose the symbiosis. The choice cannot be undone by serum. */
    private final Set<UUID> carriers = new HashSet<>();

    /** What each Cleaner has earned. */
    private final Map<UUID, Integer> points = new HashMap<>();

    public static int points(ServerPlayerEntity player) {
        return state(player.getServer()).points.getOrDefault(player.getUuid(), 0);
    }

    static void addPoints(ServerPlayerEntity player, int amount) {
        PlayerInfection state = state(player.getServer());
        state.points.merge(player.getUuid(), amount, Integer::sum);
        state.markDirty();
    }

    /** Players who swore the Cleaner's oath. */
    private final Set<UUID> cleaners = new HashSet<>();

    public static boolean isCleaner(ServerPlayerEntity player) {
        return state(player.getServer()).cleaners.contains(player.getUuid());
    }

    public static void makeCleaner(ServerPlayerEntity player) {
        PlayerInfection state = state(player.getServer());
        state.cleaners.add(player.getUuid());
        state.markDirty();
        syncCarriers(player.getServer());
    }

    public static boolean isCarrier(ServerPlayerEntity player) {
        return state(player.getServer()).carriers.contains(player.getUuid());
    }

    public static boolean hasCarriers(MinecraftServer server) {
        return !state(server).carriers.isEmpty();
    }

    public static void makeCarrier(ServerPlayerEntity player) {
        PlayerInfection state = state(player.getServer());
        state.carriers.add(player.getUuid());
        state.markDirty();
        syncCarriers(player.getServer());
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sync(handler.player);
            sendCarriers(handler.player);
            syncCarriers(server);
        });
    }

    private static PlayerInfection state(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
                .getOrCreate(PlayerInfection::fromNbt, PlayerInfection::new, ID);
    }

    public static int get(ServerPlayerEntity player) {
        return state(player.getServer()).values.getOrDefault(player.getUuid(), 0);
    }

    public static void set(ServerPlayerEntity player, int value) {
        int clamped = MathHelper.clamp(value, 0, MAX);
        // Only a command can lower a carrier's infection, and that resets the choice.
        if (clamped < MAX && state(player.getServer()).carriers.remove(player.getUuid())) {
            state(player.getServer()).markDirty();
            syncCarriers(player.getServer());
        }
        if (clamped == get(player)) {
            return;
        }
        PlayerInfection state = state(player.getServer());
        state.values.put(player.getUuid(), clamped);
        state.markDirty();
        sync(player);
    }

    public static void add(ServerPlayerEntity player, int amount) {
        if (amount < 0 && isCarrier(player)) {
            return;
        }
        set(player, get(player) + amount);
    }

    /** Everybody needs to know who the Carriers are, to draw them. */
    private static void syncCarriers(MinecraftServer server) {
        server.getPlayerManager().getPlayerList().forEach(PlayerInfection::sendCarriers);
    }

    private static void sendCarriers(ServerPlayerEntity player) {
        Set<UUID> carriers = state(player.getServer()).carriers;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(carriers.size());
        carriers.forEach(uuid -> buf.writeUuid(uuid));
        Set<UUID> cleaners = state(player.getServer()).cleaners;
        buf.writeVarInt(cleaners.size());
        cleaners.forEach(uuid -> buf.writeUuid(uuid));
        ServerPlayNetworking.send(player, ModPackets.CARRIERS, buf);
    }

    private static void sync(ServerPlayerEntity player) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(get(player));
        ServerPlayNetworking.send(player, ModPackets.INFECTION, buf);
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        values.forEach((uuid, value) -> nbt.putInt(uuid.toString(), value));
        carriers.forEach(uuid -> nbt.putBoolean("carrier:" + uuid, true));
        cleaners.forEach(uuid -> nbt.putBoolean("cleaner:" + uuid, true));
        points.forEach((uuid, value) -> nbt.putInt("points:" + uuid, value));
        return nbt;
    }

    private static PlayerInfection fromNbt(NbtCompound nbt) {
        PlayerInfection state = new PlayerInfection();
        for (String key : nbt.getKeys()) {
            if (key.startsWith("carrier:")) {
                state.carriers.add(UUID.fromString(key.substring("carrier:".length())));
            } else if (key.startsWith("points:")) {
                state.points.put(UUID.fromString(key.substring("points:".length())), nbt.getInt(key));
            } else if (key.startsWith("cleaner:")) {
                state.cleaners.add(UUID.fromString(key.substring("cleaner:".length())));
            } else {
                state.values.put(UUID.fromString(key), nbt.getInt(key));
            }
        }
        return state;
    }
}
