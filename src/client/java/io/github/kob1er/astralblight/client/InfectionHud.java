package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** Infection bar in the top left corner with 25/50/75 stage markers and path/Alpha badge. */
public final class InfectionHud {
    private static final int BAR_WIDTH = 80;

    private static int infection;

    private InfectionHud() {
    }

    public static void set(int value) {
        infection = value;
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        boolean carrier = ClientCarriers.contains(client.player.getUuid());
        boolean cleaner = ClientCarriers.isCleaner(client.player.getUuid());
        boolean alpha = ClientCarriers.isAlpha(client.player.getUuid());
        boolean disguised = ClientCarriers.isDisguised(client.player.getUuid());
        if (carrier || cleaner) {
            String key = alpha
                    ? (disguised ? "hud.astralblight.alpha_disguised" : "hud.astralblight.alpha")
                    : (carrier ? "hud.astralblight.carrier" : "hud.astralblight.cleaner");
            int col = alpha ? (disguised ? 0xE6D8FF : 0xFF44AA) : (carrier ? 0xC24BE0 : 0x55E6F0);
            context.drawTextWithShadow(client.textRenderer, Text.translatable(key),
                    6, infection > 0 ? 26 : 6, col);
        }
        if (infection <= 0) {
            return;
        }
        int barCol = infection >= 75 ? 0xFFE02068 : infection >= 50 ? 0xFFC232C8 : 0xFF9B3FB5;
        context.drawTextWithShadow(client.textRenderer,
                Text.translatable("hud.astralblight.infection", infection), 6, 6, 0xD9A6FF);
        context.fill(5, 17, 7 + BAR_WIDTH, 23, 0xC0100816);
        context.fill(6, 18, 6 + BAR_WIDTH * infection / 100, 22, barCol);
        // 25%, 50%, 75% stage dividers
        for (int mark : new int[]{25, 50, 75}) {
            int mx = 6 + BAR_WIDTH * mark / 100;
            context.fill(mx, 17, mx + 1, 23, 0xCCFFFFFF);
        }
    }
}
