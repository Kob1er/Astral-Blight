package io.github.kob1er.astralblight.player;

import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The Cleaner's counterpart to ascension: a serum is put through the analyzer
 * once more and injected as a vaccine. The choice is deliberate and lasting.
 */
public final class CleanerOath {
    private CleanerOath() {
    }

    public static void swear(ServerPlayerEntity player, ItemStack serum) {
        if (PlayerInfection.isCarrier(player)) {
            player.sendMessage(Text.translatable("message.astralblight.oath_carrier"), true);
            return;
        }
        if (PlayerInfection.isCleaner(player)) {
            player.sendMessage(Text.translatable("message.astralblight.oath_again"), true);
            return;
        }
        if (!player.getAbilities().creativeMode) {
            serum.decrement(1);
            player.getInventory().offerOrDrop(new ItemStack(Items.GLASS_BOTTLE));
        }
        player.removeStatusEffect(ModEffects.INFECTION);
        PlayerInfection.set(player, 0);
        PlayerInfection.makeCleaner(player);
        Titles.show(player,
                Text.translatable("title.astralblight.cleaner").formatted(Formatting.AQUA),
                Text.translatable("title.astralblight.cleaner.sub").formatted(Formatting.GRAY));
        player.getServerWorld().spawnParticles(ParticleTypes.END_ROD,
                player.getX(), player.getBodyY(0.5), player.getZ(), 120, 0.5, 1.0, 0.5, 0.12);
        player.getServerWorld().playSound(null, player.getBlockPos(), ModSounds.OATH,
                SoundCategory.PLAYERS, 1.5F, 1.0F);
        player.getServer().getPlayerManager().broadcast(
                Text.translatable("message.astralblight.sworn", player.getDisplayName()), false);
    }
}
