package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** Infection bar in the top left corner. Hidden at 0%. */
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
        // The chosen path is always on screen.
        boolean carrier = ClientCarriers.contains(client.player.getUuid());
        boolean cleaner = ClientCarriers.isCleaner(client.player.getUuid());
        if (carrier || cleaner) {
            context.drawTextWithShadow(client.textRenderer,
                    Text.translatable(carrier ? "hud.astralblight.carrier" : "hud.astralblight.cleaner"),
                    6, infection > 0 ? 26 : 6, carrier ? 0xC24BE0 : 0x55E6F0);
        }
        if (infection <= 0) {
            return;
        }
        context.drawTextWithShadow(client.textRenderer,
                Text.translatable("hud.astralblight.infection", infection), 6, 6, 0xD9A6FF);
        context.fill(5, 17, 7 + BAR_WIDTH, 23, 0xC0100816);
        context.fill(6, 18, 6 + BAR_WIDTH * infection / 100, 22, 0xFF9B3FB5);
    }
}
