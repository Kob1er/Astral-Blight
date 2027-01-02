package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Tentacle locomotion (Alpha-only):
 * - Double-tap Space to toggle full 3D creative-like tentacle hover-flight (enabled by server while
 *   solid terrain is within 8 blocks).
 * - Renders 6 organic 3D tentacles reaching out from the Carrier's back and gripping nearby walls,
 *   floors, ceilings and pillars as you move through the air or sprint on the ground!
 */
public final class TendrilLocomotion {
    private static final Identifier TEXTURE = AstralBlight.id("textures/entity/tendril.png");
    private static int animTick;

    private TendrilLocomotion() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(TendrilLocomotion::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(TendrilLocomotion::render);
    }

    private static void tick(MinecraftClient client) {
        if (client.isPaused() || client.world == null || client.player == null) {
            return;
        }
        animTick++;
        ClientPlayerEntity player = client.player;
        boolean alphaForm = ClientCarriers.isAlpha(player.getUuid())
                && ClientCarriers.showsCarrierForm(player.getUuid())
                && !player.isSpectator();

        if (!alphaForm) {
            if (player.getStepHeight() > 0.65F) {
                player.setStepHeight(0.6F);
            }
            return;
        }

        // Smooth 1.25-block step-up on tentacles while walking
        player.setStepHeight(1.25F);

        if (!player.getAbilities().flying && player.isOnGround() && player.isSprinting()) {
            Vec3d vel = player.getVelocity();
            double horiz = Math.hypot(vel.x, vel.z);
            if (horiz > 0.05 && horiz < 0.45) {
                player.setVelocity(vel.x * 1.12, vel.y, vel.z * 1.12);
            }
        }
    }

    private static void render(WorldRenderContext context) {
        if (context.world() == null || context.consumers() == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        float tickDelta = context.tickDelta();
        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        VertexConsumer consumer = context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        for (AbstractClientPlayerEntity player : context.world().getPlayers()) {
            if (player.isInvisible() || !ClientCarriers.isAlpha(player.getUuid())
                    || !ClientCarriers.showsCarrierForm(player.getUuid())) {
                continue;
            }
            boolean flying = player.getAbilities().flying;
            if (!flying) {
                continue;
            }
            boolean firstPerson = player == client.player && client.options.getPerspective().isFirstPerson();
            Vec3d feet = player.getLerpedPos(tickDelta);
            Vec3d look = player.getRotationVec(tickDelta);
            Vec3d flat = new Vec3d(look.x, 0.0, look.z);
            if (flat.lengthSquared() < 1e-4) {
                flat = new Vec3d(0.0, 0.0, 1.0);
            } else {
                flat = flat.normalize();
            }
            Vec3d right = new Vec3d(-flat.z, 0.0, flat.x);
            float time = animTick + tickDelta;
            int tentacleCount = flying ? 6 : 4;

            for (int leg = 0; leg < tentacleCount; leg++) {
                int side = (leg % 2 == 0) ? -1 : 1;
                int tier = leg / 2; // 0 = upper, 1 = mid, 2 = lower
                double phase = time * 0.22 + leg * 1.15;

                // Keep start behind/beside eyes in first-person so tentacles frame the screen cleanly
                Vec3d start = firstPerson
                        ? feet.add(0.0, player.getStandingEyeHeight() - 0.3 - tier * 0.25, 0.0)
                            .add(right.multiply(side * (0.72 + tier * 0.08))).subtract(flat.multiply(0.15))
                        : feet.add(0.0, player.getHeight() * (0.74 - tier * 0.14), 0.0)
                            .add(right.multiply(side * 0.26)).subtract(flat.multiply(0.24));

                // Search in this tentacle's sector for a real solid block to grip!
                double angleOffset = side * (0.65 + tier * 0.72) + Math.sin(phase) * 0.18;
                Vec3d sectorDir = flat.rotateY((float) angleOffset);
                double yBias = flying
                        ? (tier == 0 ? 0.35 : tier == 1 ? -0.35 : -0.85)
                        : -0.75;
                Vec3d rayDir = new Vec3d(sectorDir.x, yBias, sectorDir.z).normalize();

                Vec3d anchor = findAnchor(context.world(), feet.add(0.0, 1.0, 0.0), rayDir, flying ? 9.0 : 3.5);
                if (anchor == null) {
                    if (flying) {
                        // Try straight down/side fallback when hovering over ground
                        anchor = findAnchor(context.world(), feet.add(0.0, 0.5, 0.0),
                                new Vec3d(sectorDir.x * 0.45, -1.0, sectorDir.z * 0.45).normalize(), 9.5);
                    }
                    if (anchor == null) {
                        continue;
                    }
                }

                // Arch outward organically between back and anchor block
                double dist = start.distanceTo(anchor);
                Vec3d mid = start.lerp(anchor, 0.48)
                        .add(right.multiply(side * Math.min(1.6, 0.55 + dist * 0.14)))
                        .add(0.0, flying ? (0.45 + Math.sin(phase) * 0.22) : 0.65, 0.0);

                Vec3d prev = start;
                int segs = flying ? 14 : 10;
                for (int s = 1; s <= segs; s++) {
                    double t = s / (double) segs;
                    Vec3d pt = start.multiply((1 - t) * (1 - t))
                            .add(mid.multiply(2 * t * (1 - t)))
                            .add(anchor.multiply(t * t));
                    drawSegment(context, matrices, consumer, prev, pt, 0.105 - 0.055 * t);
                    prev = pt;
                }
            }
        }
        matrices.pop();
    }

    /** Steps along a ray from the player to snap the tentacle tip onto a real solid block surface. */
    private static Vec3d findAnchor(World world, Vec3d origin, Vec3d dir, double maxDist) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (double d = 1.1; d <= maxDist; d += 0.55) {
            double px = origin.x + dir.x * d;
            double py = origin.y + dir.y * d;
            double pz = origin.z + dir.z * d;
            pos.set((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
            BlockState state = world.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(world, pos).isEmpty()) {
                // Anchor right on the surface we struck
                return new Vec3d(px - dir.x * 0.2, py - dir.y * 0.2, pz - dir.z * 0.2);
            }
        }
        return null;
    }

    private static void drawSegment(WorldRenderContext context, MatrixStack matrices, VertexConsumer consumer,
                                    Vec3d from, Vec3d to, double half) {
        Vec3d diff = to.subtract(from);
        if (diff.lengthSquared() < 1e-6) {
            return;
        }
        Vec3d dir = diff.normalize();
        Vec3d ref = Math.abs(dir.y) > 0.9 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d side = dir.crossProduct(ref).normalize().multiply(half);
        Vec3d up = side.crossProduct(dir).normalize().multiply(half);
        Vec3d[] ring = {side.add(up), up.subtract(side), side.add(up).multiply(-1.0), side.subtract(up)};
        int light = WorldRenderer.getLightmapCoordinates(context.world(), BlockPos.ofFloored(from));
        Matrix4f posMat = matrices.peek().getPositionMatrix();
        Matrix3f normMat = matrices.peek().getNormalMatrix();
        for (int f = 0; f < 4; f++) {
            Vec3d a = ring[f];
            Vec3d b = ring[(f + 1) % 4];
            Vec3d out = a.add(b).normalize();
            emit(consumer, posMat, normMat, from.add(a), 0.0F, 0.0F, light, out);
            emit(consumer, posMat, normMat, from.add(b), 1.0F, 0.0F, light, out);
            emit(consumer, posMat, normMat, to.add(b), 1.0F, 1.0F, light, out);
            emit(consumer, posMat, normMat, to.add(a), 0.0F, 1.0F, light, out);
        }
    }

    private static void emit(VertexConsumer vc, Matrix4f posMat, Matrix3f normMat, Vec3d pt,
                             float u, float v, int light, Vec3d out) {
        vc.vertex(posMat, (float) pt.x, (float) pt.y, (float) pt.z)
                .color(255, 255, 255, 255)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(normMat, (float) out.x, (float) out.y, (float) out.z)
                .next();
    }
}
