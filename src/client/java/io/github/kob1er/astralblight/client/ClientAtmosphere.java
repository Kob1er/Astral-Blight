package io.github.kob1er.astralblight.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

/** Smoothed blight intensity, its colors and the falling ash and spores. */
public final class ClientAtmosphere {
    private static final DustParticleEffect SPORE = new DustParticleEffect(new Vector3f(0.45F, 0.08F, 0.55F), 1.5F);
    private static final DustParticleEffect EMBER = new DustParticleEffect(new Vector3f(0.7F, 0.03F, 0.12F), 0.8F);

    private static float target;
    private static float current;

    private ClientAtmosphere() {
    }

    public static void setTarget(float intensity) {
        target = intensity;
    }

    public static void reset() {
        target = 0.0F;
        current = 0.0F;
    }

    public static float intensity() {
        return current;
    }

    /** A dark, bloody sky that is almost black at night. */
    public static Vec3d tintSky(Vec3d color) {
        double brightness = brightness(color);
        return color.lerp(new Vec3d(0.02 + 0.2 * brightness, 0.015 * brightness, 0.01 + 0.09 * brightness),
                current * 0.96);
    }

    public static Vec3d tintFog(Vec3d color) {
        double brightness = brightness(color);
        return color.lerp(new Vec3d(0.025 + 0.15 * brightness, 0.005 + 0.02 * brightness,
                0.03 + 0.13 * brightness), current * 0.95);
    }

    private static double brightness(Vec3d color) {
        return Math.max(color.x, Math.max(color.y, color.z));
    }

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.isPaused()) {
            return;
        }
        current += (target - current) * 0.04F;
        if (current < 0.1F) {
            return;
        }
        Random random = client.world.getRandom();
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
