package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Darkness closing in from the edges of the screen, beating like a heart. */
public final class HorrorOverlay {
    private static final int SHADE = 0x12000A;
    private static final int STRIPS = 16;

    private HorrorOverlay() {
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        float intensity = ClientAtmosphere.intensity();
        if (client.world == null || intensity < 0.2F) {
            return;
        }
        double phase = ((client.world.getTime() % 40) + tickDelta) / 40.0;
        double beat = Math.exp(-90.0 * Math.pow(phase - 0.05, 2)) + 0.6 * Math.exp(-90.0 * Math.pow(phase - 0.3, 2));
        int alpha = (int) (intensity * (130 + 90 * Math.min(1.0, beat)));
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        int edge = color(alpha);

        context.fillGradient(0, 0, width, height / 3, edge, SHADE);
        context.fillGradient(0, height - height / 3, width, height, SHADE, edge);
        int strip = Math.max(1, width / 4 / STRIPS);
        for (int i = 0; i < STRIPS; i++) {
            float fade = 1.0F - i / (float) STRIPS;
            int side = color((int) (alpha * fade * fade));
            context.fill(i * strip, 0, (i + 1) * strip, height, side);
            context.fill(width - (i + 1) * strip, 0, width - i * strip, height, side);
        }
    }

    private static int color(int alpha) {
        return (Math.min(255, alpha) << 24) | SHADE;
    }
}
