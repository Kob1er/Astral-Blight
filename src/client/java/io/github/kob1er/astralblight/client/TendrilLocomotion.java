package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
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
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Tentacle locomotion for Carriers:
 * - Vertical climbing up walls (auto-grip when pushing into a wall or jumping next to one; sneak to cling in place).
 * - Horizontal high-speed tendril stride (1.25-block step-up + smooth boost when sprinting/wall-running).
 * - 3D animated anchoring tentacles dynamically reaching out and planting onto nearby walls & ground!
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
        boolean active = ClientCarriers.showsCarrierForm(player.getUuid())
                && !player.isSpectator() && !player.getAbilities().flying;

        if (!active) {
            if (player.getStepHeight() > 0.65F) {
                player.setStepHeight(0.6F);
            }
            return;
        }

        // Effortless 1.25-block vertical step-up on tentacles while moving horizontally
        player.setStepHeight(1.25F);

        boolean touchingWall = player.horizontalCollision || hasAdjacentWall(client.world, player);
        Vec3d vel = player.getVelocity();
        boolean movingForward = player.input != null && player.input.movementForward > 0.05F;
        boolean movingSide = player.input != null && Math.abs(player.input.movementSideways) > 0.05F;
        boolean jumping = player.input != null && player.input.jumping;

        if (touchingWall) {
            player.fallDistance = 0.0F;
            if (player.isSneaking() && !jumping) {
                // Cling firmly to wall with tentacles
                player.setVelocity(vel.x * 0.4, 0.02, vel.z * 0.4);
            } else if (jumping || movingForward) {
                // Smooth vertical wall-climb on tentacles
                double climbY = jumping ? 0.32 : 0.25;
                player.setVelocity(vel.x, Math.max(vel.y, climbY), vel.z);
            } else if (movingSide && !player.isOnGround()) {
                // Horizontal wall-running along vertical surfaces!
                Vec3d look = player.getRotationVec(1.0F);
                Vec3d flat = new Vec3d(look.x, 0.0, look.z);
                if (flat.lengthSquared() > 1e-4) {
                    flat = flat.normalize();
                    Vec3d right = new Vec3d(-flat.z, 0.0, flat.x);
                    Vec3d run = right.multiply(-player.input.movementSideways * 0.34);
                    player.setVelocity(run.x, Math.max(vel.y, 0.03), run.z);
                }
            } else if (!player.isOnGround() && vel.y < -0.1) {
                // Slow tentacle slide down wall
                player.setVelocity(vel.x, -0.08, vel.z);
            }
        } else if (player.isOnGround() && player.isSprinting() && (movingForward || movingSide)) {
            // Horizontal tentacle-stride acceleration
            double horiz = Math.hypot(vel.x, vel.z);
            if (horiz > 0.05 && horiz < 0.44) {
                player.setVelocity(vel.x * 1.12, vel.y, vel.z * 1.12);
            }
        }
    }

    private static boolean hasAdjacentWall(World world, AbstractClientPlayerEntity player) {
        BlockPos base = player.getBlockPos();
        for (Direction dir : Direction.Type.HORIZONTAL) {
            BlockPos side = base.offset(dir);
            BlockPos sideUp = side.up();
            if (world.getBlockState(side).isSolidBlock(world, side)
                    || world.getBlockState(sideUp).isSolidBlock(world, sideUp)) {
                double dx = (side.getX() + 0.5) - player.getX();
                double dz = (side.getZ() + 0.5) - player.getZ();
                if (dx * dx + dz * dz < 1.35) {
                    return true;
                }
            }
        }
        return false;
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
            if (player.isInvisible() || !ClientCarriers.showsCarrierForm(player.getUuid())) {
                continue;
            }
            boolean climbing = player.horizontalCollision || hasAdjacentWall(context.world(), player);
            boolean sprinting = player.isSprinting() || player.getVelocity().horizontalLengthSquared() > 0.035;
            if (!climbing && !sprinting) {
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

            // Render 4 dynamically stepping tentacles gripping nearby walls / ground!
            for (int leg = 0; leg < 4; leg++) {
                int side = (leg % 2 == 0) ? -1 : 1;
                boolean upper = leg < 2;
                double phase = time * 0.35 + leg * 1.65;
                double stride = Math.sin(phase) * 0.9;
                double lift = Math.max(0.0, Math.cos(phase)) * 0.45;

                Vec3d start = firstPerson
                        ? feet.add(0.0, player.getStandingEyeHeight() - (upper ? 0.35 : 0.65), 0.0)
                            .add(right.multiply(side * 0.62)).add(flat.multiply(0.15))
                        : feet.add(0.0, player.getHeight() * (upper ? 0.72 : 0.52), 0.0)
                            .add(right.multiply(side * 0.25)).subtract(flat.multiply(0.22));

                Vec3d ideal = climbing
                        ? feet.add(0.0, (upper ? 1.55 : 0.55) + stride * 0.65, 0.0)
                            .add(right.multiply(side * 1.15)).add(flat.multiply(0.95))
                        : feet.add(0.0, 0.05 + lift, 0.0)
                            .add(right.multiply(side * (upper ? 1.55 : 1.15)))
                            .add(flat.multiply((upper ? 0.95 : -0.75) + stride));

                Vec3d anchor = snapToSolid(context.world(), ideal, start);
                Vec3d mid = start.lerp(anchor, 0.5)
                        .add(right.multiply(side * 0.55))
                        .add(0.0, climbing ? 0.35 : 0.65, 0.0);

                Vec3d prev = start;
                for (int s = 1; s <= 10; s++) {
                    double t = s / 10.0;
                    Vec3d pt = start.multiply((1 - t) * (1 - t))
                            .add(mid.multiply(2 * t * (1 - t)))
                            .add(anchor.multiply(t * t));
                    drawSegment(context, matrices, consumer, prev, pt, 0.095 - 0.045 * t);
                    prev = pt;
                }
            }
        }
        matrices.pop();
    }

    private static Vec3d snapToSolid(World world, Vec3d ideal, Vec3d fallback) {
        BlockPos bp = BlockPos.ofFloored(ideal);
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos check = bp.up(dy);
            if (world.getBlockState(check).isSolidBlock(world, check)) {
                return new Vec3d(check.getX() + 0.5, check.getY() + 0.85, check.getZ() + 0.5);
            }
        }
        return ideal;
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
