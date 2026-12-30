package io.github.kob1er.astralblight.player;

import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** Big on-screen announcements for the moments a path is chosen. */
public final class Titles {
    private Titles() {
    }

    public static void show(ServerPlayerEntity player, Text title, Text subtitle) {
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
    }
}
