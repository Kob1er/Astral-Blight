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
 * Infection percent, chosen paths, Cleaner points, Alpha status and Human Mimicry per player.
 * Stored with the world, so it survives death, dimension changes and restarts.
 */
public class PlayerInfection extends PersistentState {
    private static final String ID = "astralblight_players";
    public static final int MAX = 100;

    private final Map<UUID, Integer> values = new HashMap<>();
    private final Set<UUID> carriers = new HashSet<>();
    private final Set<UUID> cleaners = new HashSet<>();
    private final Set<UUID> alphas = new HashSet<>();
    private final Set<UUID> disguised = new HashSet<>();
    private final Map<UUID, Integer> points = new HashMap<>();

    public static int points(ServerPlayerEntity player) {
        return state(player.getServer()).points.getOrDefault(player.getUuid(), 0);
    }

    public static void addPoints(ServerPlayerEntity player, int amount) {
        PlayerInfection state = state(player.getServer());
        state.points.merge(player.getUuid(), amount, Integer::sum);
        state.markDirty();
    }

    public static void setPoints(ServerPlayerEntity player, int amount) {
        PlayerInfection state = state(player.getServer());
        state.points.put(player.getUuid(), Math.max(0, amount));
        state.markDirty();
    }

    public static boolean isCleaner(ServerPlayerEntity player) {
        return state(player.getServer()).cleaners.contains(player.getUuid());
    }

    public static void makeCleaner(ServerPlayerEntity player) {
        PlayerInfection state = state(player.getServer());
        state.cleaners.add(player.getUuid());
        state.carriers.remove(player.getUuid());
        state.alphas.remove(player.getUuid());
        state.disguised.remove(player.getUuid());
        state.markDirty();
        syncCarriers(player.getServer());
    }

    public static boolean isCarrier(ServerPlayerEntity player) {
        return state(player.getServer()).carriers.contains(player.getUuid());
    }

    public static boolean isAlpha(ServerPlayerEntity player) {
        PlayerInfection st = state(player.getServer());
        return st.carriers.contains(player.getUuid()) && st.alphas.contains(player.getUuid());
    }

    public static boolean isDisguised(ServerPlayerEntity player) {
        return isAlpha(player) && state(player.getServer()).disguised.contains(player.getUuid());
    }

    public static boolean hasCarriers(MinecraftServer server) {
        return !state(server).carriers.isEmpty();
    }

    public static void makeCarrier(ServerPlayerEntity player) {
        PlayerInfection state = state(player.getServer());
        state.carriers.add(player.getUuid());
        state.cleaners.remove(player.getUuid());
        state.values.put(player.getUuid(), MAX);
        state.markDirty();
        sync(player);
        syncCarriers(player.getServer());
    }

    public static void makeAlpha(ServerPlayerEntity player) {
        PlayerInfection state = state(player.getServer());
        state.carriers.add(player.getUuid());
        state.alphas.add(player.getUuid());
        state.cleaners.remove(player.getUuid());
        state.values.put(player.getUuid(), MAX);
        state.markDirty();
        sync(player);
        syncCarriers(player.getServer());
    }

    public static boolean toggleDisguise(ServerPlayerEntity player) {
        if (!isAlpha(player)) {
            return false;
        }
        PlayerInfection state = state(player.getServer());
        boolean now;
        if (state.disguised.contains(player.getUuid())) {
            state.disguised.remove(player.getUuid());
            now = false;
        } else {
            state.disguised.add(player.getUuid());
            now = true;
        }
        state.markDirty();
        syncCarriers(player.getServer());
        return now;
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
        PlayerInfection st = state(player.getServer());
        boolean changedRole = false;
        if (clamped < MAX) {
            if (st.carriers.remove(player.getUuid())) {
                changedRole = true;
            }
            if (st.alphas.remove(player.getUuid())) {
                changedRole = true;
            }
            if (st.disguised.remove(player.getUuid())) {
                changedRole = true;
            }
        }
        int prev = get(player);
        if (clamped == prev && !changedRole) {
            return;
        }
        st.values.put(player.getUuid(), clamped);
        st.markDirty();
        sync(player);
        // Sync to all clients when role or visual infection stage (25/50/75/100) changes.
        if (changedRole || stageOf(prev) != stageOf(clamped)) {
            syncCarriers(player.getServer());
        }
    }

    public static int stageOf(int percent) {
        return percent >= 75 ? 3 : percent >= 50 ? 2 : percent >= 25 ? 1 : 0;
    }

    public static void add(ServerPlayerEntity player, int amount) {
        if (amount < 0 && isCarrier(player)) {
            return;
        }
        set(player, get(player) + amount);
    }

    /** Everybody needs to know who the Carriers/Cleaners/Alphas/Disguised are, and infection stages. */
    private static void syncCarriers(MinecraftServer server) {
        server.getPlayerManager().getPlayerList().forEach(PlayerInfection::sendCarriers);
    }

    private static void sendCarriers(ServerPlayerEntity player) {
        PlayerInfection st = state(player.getServer());
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(st.carriers.size());
        st.carriers.forEach(buf::writeUuid);
        buf.writeVarInt(st.cleaners.size());
        st.cleaners.forEach(buf::writeUuid);
        buf.writeVarInt(st.alphas.size());
        st.alphas.forEach(buf::writeUuid);
        buf.writeVarInt(st.disguised.size());
        st.disguised.forEach(buf::writeUuid);
        buf.writeVarInt(st.values.size());
        st.values.forEach((uuid, val) -> {
            buf.writeUuid(uuid);
            buf.writeVarInt(val);
        });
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
        alphas.forEach(uuid -> nbt.putBoolean("alpha:" + uuid, true));
        disguised.forEach(uuid -> nbt.putBoolean("disguised:" + uuid, true));
        points.forEach((uuid, value) -> nbt.putInt("points:" + uuid, value));
        return nbt;
    }

    private static PlayerInfection fromNbt(NbtCompound nbt) {
        PlayerInfection state = new PlayerInfection();
        for (String key : nbt.getKeys()) {
            if (key.startsWith("carrier:")) {
                state.carriers.add(UUID.fromString(key.substring("carrier:".length())));
            } else if (key.startsWith("alpha:")) {
                state.alphas.add(UUID.fromString(key.substring("alpha:".length())));
            } else if (key.startsWith("disguised:")) {
                state.disguised.add(UUID.fromString(key.substring("disguised:".length())));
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
