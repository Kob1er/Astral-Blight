package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.infection.InfectionManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Tells a player where to look for the Mother Core. */
public final class CoreHint {
    private CoreHint() {
    }

    public static void send(ServerPlayerEntity player) {
        BlockPos core = InfectionManager.motherCore(player.getServer().getOverworld());
        player.sendMessage(core == null
                ? Text.translatable("message.astralblight.no_core")
                : Text.translatable("message.astralblight.core_at", core.getX(), core.getY(), core.getZ()), false);
    }
}
