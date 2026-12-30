package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class ImpactEffects {
    private static final int SHAKE_TICKS = 60;
    private static final int FLASH_TICKS = 20;

    private static int age = SHAKE_TICKS;
    private static float strength;

    private ImpactEffects() {
    }

    public static void start(float impactStrength) {
        strength = impactStrength;
        age = 0;
    }

    public static void tick() {
        if (age < SHAKE_TICKS && !MinecraftClient.getInstance().isPaused()) {
            age++;
        }
    }

    /** Camera shake in degrees for the current frame. */
    public static float shake(float tickDelta, float phase) {
        if (age >= SHAKE_TICKS) {
            return 0.0F;
        }
        float time = age + tickDelta;
        float fade = Math.max(0.0F, 1.0F - time / SHAKE_TICKS);
        return (float) Math.sin(time * 2.7F + phase) * 2.5F * strength * fade;
    }

    public static void render(DrawContext context, float tickDelta) {
        if (age >= FLASH_TICKS) {
            return;
        }
        float fade = Math.max(0.0F, 1.0F - (age + tickDelta) / FLASH_TICKS);
        int alpha = (int) (200 * strength * fade);
        context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), (alpha << 24) | 0x7A0014);
    }
}
