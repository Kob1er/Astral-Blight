package io.github.kob1er.astralblight.network;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Sends custom 3D ability animation packets to the caster and all nearby players. */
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

    private AbilityVfx() {
    }

    public static void send(ServerPlayerEntity player, int type, int duration, int sourceId,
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
        ServerPlayNetworking.send(player, ModPackets.ABILITY_VFX, buf);
        for (ServerPlayerEntity watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, ModPackets.ABILITY_VFX, PacketByteBufs.copy(buf));
            }
        }
    }
}
