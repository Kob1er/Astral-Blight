package io.github.kob1er.astralblight.story;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancement.Advancement;
import net.minecraft.item.ItemConvertible;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/**
 * The two storylines. Each step is an advancement (see the "L" screen) and
 * a chronicle entry sent to the player the moment it is reached.
 */
public final class Story {
    private Story() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Story::tick);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 40 != 0) {
            return;
        }
        InfectionState state = InfectionState.get(server.getWorld(World.OVERWORLD));
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            reach(player, "root");
            if (state.meteorFallen()) {
                reach(player, "impact");
            }
            if (state.hive()) {
                reach(player, "hive");
            }
            if (PlayerInfection.isCarrier(player)) {
                reach(player, "call");
                reach(player, "ascension");
                reach(player, "swarm");
                if (PlayerInfection.isAlpha(player)) {
                    reach(player, "alpha");
                }
                continue;
            }
            if (PlayerInfection.isCleaner(player)) {
                reach(player, "hunter");
                reach(player, "sample");
                reach(player, "serum");
                reach(player, "oath");
            }
            if (has(player, ModItems.ICHOR_CONCENTRATE)) {
                reach(player, "call");
            }
            // The Cleaner's road.
            if (has(player, ModItems.SAMPLER)) {
                reach(player, "hunter");
            }
            if (has(player, ModItems.BLIGHT_SAMPLE)) {
                reach(player, "sample");
            }
            if (has(player, ModItems.CLEANSING_SERUM)) {
                reach(player, "serum");
            }
            if (has(player, ModBlocks.PYLON)) {
                reach(player, "dome");
            }
            if (has(player, ModItems.PLASMA_THROWER)) {
                reach(player, "flame");
            }
            if ("cleaner".equals(state.finale()) && PlayerInfection.isCleaner(player)) {
                reach(player, "dawn");
            }
        }
    }

    private static boolean has(ServerPlayerEntity player, ItemConvertible item) {
        return player.getInventory().count(item.asItem()) > 0;
    }

    private static void reach(ServerPlayerEntity player, String step) {
        Advancement advancement = player.getServer().getAdvancementLoader().get(AstralBlight.id("story/" + step));
        // grantCriterion is true only the first time.
        if (advancement != null && player.getAdvancementTracker().grantCriterion(advancement, "code")) {
            player.sendMessage(Text.translatable("story.astralblight." + step).formatted(Formatting.LIGHT_PURPLE),
                    false);
        }
    }
}
