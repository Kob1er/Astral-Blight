package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

/** Smoothed blight intensity, its colors, falling ash/spores, and the sky-clearing sequence. */
public final class ClientAtmosphere {
    private static final DustParticleEffect SPORE = new DustParticleEffect(new Vector3f(0.45F, 0.08F, 0.55F), 1.5F);
    private static final DustParticleEffect EMBER = new DustParticleEffect(new Vector3f(0.7F, 0.03F, 0.12F), 0.8F);
    private static final DustParticleEffect DAWN_CYAN = new DustParticleEffect(new Vector3f(0.42F, 0.92F, 1.0F), 1.3F);
    private static final DustParticleEffect DAWN_GOLD = new DustParticleEffect(new Vector3f(1.0F, 0.88F, 0.42F), 1.1F);
    private static final int CLEAR_DURATION = 160; // 8 seconds

    private static float target;
    private static float current;
    private static int clearTicks;
    private static float clearFrom;

    private ClientAtmosphere() {
    }

    public static void setTarget(float intensity) {
        target = intensity;
    }

    public static void startSkyClear() {
        clearFrom = Math.max(current, 0.85F);
        clearTicks = CLEAR_DURATION;
        target = 0.0F;
    }

    public static void reset() {
        target = 0.0F;
        current = 0.0F;
        clearTicks = 0;
        clearFrom = 0.0F;
    }

    public static float intensity() {
        return current;
    }

    public static boolean hasEffect() {
        return current > 0.01F || clearTicks > 0;
    }

    private static float dawnGlow() {
        if (clearTicks <= 0) {
            return 0.0F;
        }
        float p = 1.0F - (clearTicks / (float) CLEAR_DURATION);
        if (p < 0.25F) {
            return p / 0.25F;
        }
        return (float) Math.pow(1.0F - (p - 0.25F) / 0.75F, 1.4);
    }

    public static float skyBrightnessMultiplier() {
        float dim = 1.0F - 0.6F * current;
        float glow = dawnGlow();
        return MathHelper.clamp(dim + glow * 0.45F, 0.35F, 1.0F);
    }

    public static Vec3d tintSky(Vec3d color) {
        Vec3d result = color;
        if (current > 0.01F) {
            double brightness = brightness(color);
            result = result.lerp(new Vec3d(0.02 + 0.2 * brightness, 0.015 * brightness, 0.01 + 0.09 * brightness),
                    current * 0.96);
        }
        float glow = dawnGlow();
        if (glow > 0.01F) {
            Vec3d radiantDawn = new Vec3d(0.45, 0.88, 1.0);
            result = result.lerp(radiantDawn, glow * 0.72);
        }
        return result;
    }

    public static Vec3d tintFog(Vec3d color) {
        Vec3d result = color;
        if (current > 0.01F) {
            double brightness = brightness(color);
            result = result.lerp(new Vec3d(0.025 + 0.15 * brightness, 0.005 + 0.02 * brightness,
                    0.03 + 0.13 * brightness), current * 0.95);
        }
        float glow = dawnGlow();
        if (glow > 0.01F) {
            Vec3d radiantFog = new Vec3d(0.55, 0.90, 0.98);
            result = result.lerp(radiantFog, glow * 0.55);
        }
        return result;
    }

    private static double brightness(Vec3d color) {
        return Math.max(color.x, Math.max(color.y, color.z));
    }

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.isPaused()) {
            return;
        }
        Random random = client.world.getRandom();
        if (clearTicks > 0) {
            clearTicks--;
            float p = 1.0F - (clearTicks / (float) CLEAR_DURATION);
            current = clearFrom * MathHelper.clamp(1.0F - p * 1.65F, 0.0F, 1.0F);
            for (int i = 0; i < 10; i++) {
                double x = client.player.getX() + random.nextBetween(-180, 180) / 10.0;
                double y = client.player.getY() + random.nextBetween(40, 180) / 10.0;
                double z = client.player.getZ() + random.nextBetween(-180, 180) / 10.0;
                if (i < 4) {
                    client.world.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, -0.06, 0.0);
                } else if (i < 7) {
                    client.world.addParticle(DAWN_CYAN, x, y, z, 0.0, -0.04, 0.0);
                } else {
                    client.world.addParticle(DAWN_GOLD, x, y, z, 0.0, -0.03, 0.0);
                }
            }
            return;
        }
        current += (target - current) * 0.04F;
        if (current < 0.1F) {
            return;
        }
        for (int i = 0; i < 16; i++) {
            if (random.nextFloat() >= current) {
                continue;
            }
            double x = client.player.getX() + random.nextBetween(-140, 140) / 10.0;
            double y = client.player.getY() + random.nextBetween(-10, 90) / 10.0;
            double z = client.player.getZ() + random.nextBetween(-140, 140) / 10.0;
            if (i < 7) {
                client.world.addParticle(SPORE, x, y, z, 0.0, 0.0, 0.0);
            } else if (i < 9) {
                client.world.addParticle(EMBER, x, y, z, 0.0, 0.0, 0.0);
            } else {
                client.world.addParticle(ParticleTypes.ASH, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }
}
