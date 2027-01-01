package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class ImpactEffects {
    private static final int SHAKE_TICKS = 60;
    private static final int FLASH_TICKS = 24;
    private static final int CRIMSON = 0x7A0014;
    private static final int DAWN_CYAN = 0x8CEEFF;

    private static int age = SHAKE_TICKS;
    private static float strength;
    private static int flashColor = CRIMSON;

    private ImpactEffects() {
    }

    public static void start(float impactStrength) {
        strength = impactStrength;
        flashColor = CRIMSON;
        age = 0;
    }

    /** Radiant cyan-white dawn flash & tremor when the Orbital Beacon fires into the sky. */
    public static void startPurify(float impactStrength) {
        strength = impactStrength;
        flashColor = DAWN_CYAN;
        age = 0;
    }

    public static void tick() {
        if (age < SHAKE_TICKS && !MinecraftClient.getInstance().isPaused()) {
            age++;
        }
    }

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
        int maxAlpha = flashColor == DAWN_CYAN ? 225 : 200;
        int alpha = (int) (maxAlpha * strength * fade);
        context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), (alpha << 24) | flashColor);
    }
}
