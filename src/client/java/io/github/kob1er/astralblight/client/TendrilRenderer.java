package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.network.ModPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Draws the tendrils that reach from a Carrier and coil around what they seize. */
public final class TendrilRenderer {
    private static final Identifier TEXTURE = AstralBlight.id("textures/entity/tendril.png");
    private static final int REACH_TICKS = 4;
    private static final Map<Integer, Grab> GRABS = new HashMap<>();

    private static final class Grab {
        final int target;
        final int duration;
        int age;

        Grab(int target, int duration) {
            this.target = target;
            this.duration = duration;
        }
    }

    private TendrilRenderer() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.GRAB_VISUAL, (client, handler, buf, responseSender) -> {
            int carrier = buf.readVarInt();
            int target = buf.readVarInt();
            int duration = buf.readVarInt();
            client.execute(() -> {
                if (duration <= 0) {
                    GRABS.remove(carrier);
                } else {
                    GRABS.put(carrier, new Grab(target, duration));
                }
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) {
                GRABS.clear();
            } else if (!client.isPaused()) {
                GRABS.values().removeIf(grab -> {
                    Entity target = client.world.getEntityById(grab.target);
                    return ++grab.age > grab.duration || target == null || !target.isAlive();
                });
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(TendrilRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (GRABS.isEmpty() || context.consumers() == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        float tickDelta = context.tickDelta();
        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        VertexConsumer consumer = context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        for (var entry : GRABS.entrySet()) {
            Entity carrier = context.world().getEntityById(entry.getKey());
            Entity target = context.world().getEntityById(entry.getValue().target);
            if (carrier == null || target == null) {
                continue;
            }
            float time = entry.getValue().age + tickDelta;
            Vec3d look = carrier.getRotationVec(tickDelta);
            Vec3d flat = new Vec3d(look.x, 0.0, look.z).normalize();
            Vec3d right = new Vec3d(-flat.z, 0.0, flat.x);
            boolean firstPerson = carrier == client.player && client.options.getPerspective().isFirstPerson();
            Vec3d feet = carrier.getLerpedPos(tickDelta);
            Vec3d centre = target.getLerpedPos(tickDelta).add(0.0, target.getHeight() * 0.5, 0.0);
            double progress = Math.min(1.0, time / REACH_TICKS);

            for (int side = -1; side <= 1; side += 2) {
                Vec3d start = firstPerson
                        ? feet.add(0.0, carrier.getStandingEyeHeight() - 0.5, 0.0)
                        .add(right.multiply(side * 0.5)).add(flat.multiply(0.3))
                        : feet.add(0.0, carrier.getHeight() * 0.72, 0.0)
                        .add(right.multiply(side * 0.3)).subtract(flat.multiply(0.3));
                Vec3d end = start.lerp(centre, progress);
                Vec3d bend = start.lerp(end, 0.5).add(right.multiply(side * 1.1)).add(0.0, 0.7, 0.0);
                Vec3d previous = start;
                for (int i = 1; i <= 16; i++) {
                    double t = i / 16.0;
                    Vec3d point = start.multiply((1 - t) * (1 - t))
                            .add(bend.multiply(2 * t * (1 - t)))
                            .add(end.multiply(t * t))
                            .add(0.0, Math.sin(time * 0.8 + i * 0.7 + side) * 0.08 * Math.sin(Math.PI * t), 0.0);
                    segment(context, matrices, consumer, previous, point, 0.13 - 0.06 * t);
                    previous = point;
                }
            }

            // Once it has arrived, a coil wraps the victim and tightens.
            if (progress >= 1.0) {
                double radius = target.getWidth() * (0.85 - Math.min(0.22, time * 0.008)) + 0.08;
                double height = target.getHeight();
                Vec3d previous = null;
                for (int i = 0; i <= 40; i++) {
                    double t = i / 40.0;
                    double angle = t * Math.PI * 6.0 + time * 0.15;
                    Vec3d point = centre.add(Math.cos(angle) * radius, (t - 0.5) * height * 0.8,
                            Math.sin(angle) * radius);
                    if (previous != null) {
                        segment(context, matrices, consumer, previous, point, 0.075);
                    }
                    previous = point;
                }
            }
        }
        matrices.pop();
    }

    /** A square prism from one point to another. */
    private static void segment(WorldRenderContext context, MatrixStack matrices, VertexConsumer consumer,
                                Vec3d from, Vec3d to, double half) {
        Vec3d direction = to.subtract(from).normalize();
        Vec3d reference = Math.abs(direction.y) > 0.9 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d side = direction.crossProduct(reference).normalize().multiply(half);
        Vec3d up = side.crossProduct(direction).normalize().multiply(half);
        Vec3d[] ring = {side.add(up), up.subtract(side), side.add(up).multiply(-1.0), side.subtract(up)};
        int light = WorldRenderer.getLightmapCoordinates(context.world(), BlockPos.ofFloored(from));
        Matrix4f position = matrices.peek().getPositionMatrix();
        Matrix3f normal = matrices.peek().getNormalMatrix();
        for (int face = 0; face < 4; face++) {
            Vec3d a = ring[face];
            Vec3d b = ring[(face + 1) % 4];
            Vec3d out = a.add(b).normalize();
            vertex(consumer, position, normal, from.add(a), 0.0F, 0.0F, light, out);
            vertex(consumer, position, normal, from.add(b), 1.0F, 0.0F, light, out);
            vertex(consumer, position, normal, to.add(b), 1.0F, 1.0F, light, out);
            vertex(consumer, position, normal, to.add(a), 0.0F, 1.0F, light, out);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f position, Matrix3f normal, Vec3d point,
                               float u, float v, int light, Vec3d out) {
        consumer.vertex(position, (float) point.x, (float) point.y, (float) point.z)
                .color(255, 255, 255, 255)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(normal, (float) out.x, (float) out.y, (float) out.z)
                .next();
    }
}
