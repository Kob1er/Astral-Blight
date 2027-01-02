package io.github.kob1er.astralblight.network;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Sends custom 3D ability and world-event animation packets to players. */
public final class AbilityVfx {
    public static final int SHOCKWAVE = 0;
    public static final int SUMMON = 1;
    public static final int ACID = 2;
    public static final int DASH = 3;
    public static final int SPIKES = 4;
    public static final int SIPHON = 5;
    public static final int PULSE = 6;
    public static final int SCAN = 7;
    public static final int INJECT = 8;
    public static final int GRENADE = 9;
    public static final int GRAPPLE = 10;
    public static final int BEAM = 11;
    public static final int SHIELD = 12;
    public static final int BEACON_CHARGE = 13;
    public static final int BEACON_FIRE = 14;
    public static final int SKY_CLEAR = 15;
    public static final int BARRIER_DOME = 16;

    private AbilityVfx() {
    }

    private static PacketByteBuf build(int type, int duration, int sourceId,
                                       Vec3d start, Vec3d end, float radius, int... extra) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(type);
        buf.writeVarInt(duration);
        buf.writeVarInt(sourceId);
        buf.writeDouble(start.x);
        buf.writeDouble(start.y);
        buf.writeDouble(start.z);
        buf.writeDouble(end.x);
        buf.writeDouble(end.y);
        buf.writeDouble(end.z);
        buf.writeFloat(radius);
        buf.writeVarInt(extra.length);
        for (int value : extra) {
            buf.writeVarInt(value);
        }
        return buf;
    }

    public static void send(ServerPlayerEntity player, int type, int duration, int sourceId,
                            Vec3d start, Vec3d end, float radius, int... extra) {
        PacketByteBuf buf = build(type, duration, sourceId, start, end, radius, extra);
        ServerPlayNetworking.send(player, ModPackets.ABILITY_VFX, buf);
        for (ServerPlayerEntity watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, ModPackets.ABILITY_VFX, PacketByteBufs.copy(buf));
            }
        }
    }

    /** Sends a world-scale VFX to every player in the world. */
    public static void broadcast(ServerWorld world, int type, int duration,
                                 Vec3d start, Vec3d end, float radius, int... extra) {
        PacketByteBuf buf = build(type, duration, -1, start, end, radius, extra);
        for (ServerPlayerEntity player : world.getPlayers()) {
            ServerPlayNetworking.send(player, ModPackets.ABILITY_VFX, PacketByteBufs.copy(buf));
        }
    }
}
