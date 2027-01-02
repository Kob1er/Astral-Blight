package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.network.AbilityVfx;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Renders animated 3D world-space effects for every Carrier and Cleaner ability (except Grab). */
public final class AbilityVfxRenderer {
    private static final Identifier GLOW_TEX = AstralBlight.id("textures/misc/vfx_glow.png");
    private static final Identifier SPIKE_TEX = AstralBlight.id("textures/misc/vfx_spike.png");
    private static final int FULLBRIGHT = 15728640;
    private static final List<Effect> EFFECTS = new ArrayList<>();

    private static final class Effect {
        final int type;
        final int duration;
        final int sourceId;
        final Vec3d start;
        final Vec3d end;
        final float radius;
        final int[] extra;
        int age;

        Effect(int type, int duration, int sourceId, Vec3d start, Vec3d end, float radius, int[] extra) {
            this.type = type;
            this.duration = Math.max(1, duration);
            this.sourceId = sourceId;
            this.start = start;
            this.end = end;
            this.radius = radius;
            this.extra = extra;
        }
    }

    private AbilityVfxRenderer() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.ABILITY_VFX, (client, handler, buf, responseSender) -> {
            int type = buf.readVarInt();
            int duration = buf.readVarInt();
            int sourceId = buf.readVarInt();
            Vec3d start = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3d end = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float radius = buf.readFloat();
            int count = buf.readVarInt();
            int[] extra = new int[count];
            for (int i = 0; i < count; i++) {
                extra[i] = buf.readVarInt();
            }
            client.execute(() -> {
                if (type == AbilityVfx.BEACON_CHARGE) {
                    EFFECTS.removeIf(existing -> existing.type == AbilityVfx.BEACON_CHARGE);
                } else if (type == AbilityVfx.SKY_CLEAR) {
                    ImpactEffects.startPurify(1.0F);
                    ClientAtmosphere.startSkyClear();
                }
                EFFECTS.add(new Effect(type, duration, sourceId, start, end, radius, extra));
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) {
                EFFECTS.clear();
            } else if (!client.isPaused()) {
                EFFECTS.removeIf(effect -> ++effect.age > effect.duration);
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(AbilityVfxRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (EFFECTS.isEmpty() || context.consumers() == null || context.world() == null) {
            return;
        }
        float tickDelta = context.tickDelta();
        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        VertexConsumer glow = context.consumers().getBuffer(RenderLayer.getEyes(GLOW_TEX));
        VertexConsumer spikes = context.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(SPIKE_TEX));

        for (Effect e : EFFECTS) {
            float progress = MathHelper.clamp((e.age + tickDelta) / e.duration, 0.0F, 1.0F);
            float time = e.age + tickDelta;
            switch (e.type) {
                case AbilityVfx.SHOCKWAVE -> renderShockwave(context, matrices, glow, spikes, e, progress);
                case AbilityVfx.SUMMON -> renderSummon(matrices, glow, e, progress, time);
                case AbilityVfx.ACID -> renderAcid(matrices, glow, e, progress);
                case AbilityVfx.DASH -> renderDash(matrices, glow, e, progress);
                case AbilityVfx.SPIKES -> renderSpikes(context, matrices, glow, spikes, e, progress);
                case AbilityVfx.SIPHON -> renderSiphon(context, matrices, glow, e, progress, time, tickDelta);
                case AbilityVfx.PULSE -> renderPulse(matrices, glow, e, progress);
                case AbilityVfx.SCAN -> renderScan(matrices, glow, e, progress, time);
                case AbilityVfx.INJECT -> renderInject(context, matrices, glow, e, progress, time, tickDelta);
                case AbilityVfx.GRENADE -> renderGrenade(matrices, glow, e, progress);
                case AbilityVfx.GRAPPLE -> renderGrapple(context, matrices, glow, e, progress, time, tickDelta);
                case AbilityVfx.BEAM -> renderBeam(matrices, glow, e, progress, time);
                case AbilityVfx.SHIELD -> renderShield(context, matrices, glow, e, progress, time, tickDelta);
                case AbilityVfx.BEACON_CHARGE -> renderBeaconCharge(matrices, glow, e, time);
                case AbilityVfx.BEACON_FIRE -> renderBeaconFire(matrices, glow, e, progress, time);
                case AbilityVfx.SKY_CLEAR -> renderSkyClear(matrices, glow, e, progress, time);
                case AbilityVfx.BARRIER_DOME -> renderBarrierDome(matrices, glow, e, progress, time);
                default -> { }
            }
        }
        matrices.pop();
    }

    /** 1. Carrier Shockwave: twin expanding violet-crimson rings + bursting 3D chitin ground spikes. */
    private static void renderShockwave(WorldRenderContext context, MatrixStack matrices,
                                        VertexConsumer glow, VertexConsumer spikes, Effect e, float p) {
        float fade = (1.0F - p) * (1.0F - p * 0.4F);
        double outerR = 0.8 + e.radius * Math.pow(p, 0.55);
        double innerR = 0.4 + e.radius * 0.72 * Math.pow(p, 0.7);
        drawRingRibbon(matrices, glow, e.start.add(0.0, 0.15, 0.0), outerR, 1.35 * (1.0 - p * 0.5), 36,
                215, 36, 245, fade);
        drawRingRibbon(matrices, glow, e.start.add(0.0, 0.1, 0.0), innerR, 0.85 * (1.0 - p * 0.4), 32,
                235, 30, 95, fade * 0.9F);
        drawRingRibbon(matrices, glow, e.start.add(0.0, 0.35 + p * 1.4, 0.0), outerR * 0.78, 0.45, 28,
                160, 42, 255, fade * 0.7F);

        // 10 jagged 3D chitin spikes bursting up along the wave front then retracting
        float spikeScale = p < 0.25F ? p / 0.25F : Math.max(0.0F, 1.0F - (p - 0.25F) / 0.75F);
        if (spikeScale > 0.05F) {
            double spikeR = Math.min(e.radius * 0.85, 1.4 + e.radius * 0.75 * Math.pow(p, 0.6));
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI * 0.2 + 0.15;
                Vec3d base = e.start.add(Math.cos(a) * spikeR, -0.1, Math.sin(a) * spikeR);
                Vec3d tip = base.add(Math.cos(a) * 0.75 * spikeScale, 2.4 * spikeScale, Math.sin(a) * 0.75 * spikeScale);
                drawSpike(context, matrices, spikes, base, tip, 0.34 * spikeScale);
            }
        }
    }

    /** 2. Carrier Summon: rotating eldritch ritual circle + 4 rising dark-crimson biomass pillars. */
    private static void renderSummon(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        float fade = p < 0.15F ? p / 0.15F : (1.0F - (p - 0.15F) / 0.85F);
        Vec3d c = e.start.add(0.0, 0.08, 0.0);
        double r = e.radius * Math.min(1.0, p * 4.0);
        drawFlatRing(matrices, glow, c, r - 0.22, r + 0.18, 36, 196, 36, 232, fade);
        drawFlatRing(matrices, glow, c.add(0.0, 0.03, 0.0), r * 0.55 - 0.12, r * 0.55 + 0.12, 28,
                232, 34, 98, fade * 0.85F);

        // Rotating ritual star lines
        double rot = time * 0.09;
        for (int i = 0; i < 4; i++) {
            double a1 = rot + i * Math.PI * 0.5;
            double a2 = rot + (i + 1) * Math.PI * 0.5;
            Vec3d p1 = c.add(Math.cos(a1) * r, 0.05, Math.sin(a1) * r);
            Vec3d p2 = c.add(Math.cos(a2) * r, 0.05, Math.sin(a2) * r);
            drawBeam(matrices, glow, p1, p2, 0.09, 215, 42, 168, fade * 0.85F);
        }

        // 4 rising biomass pillars at scout spawn corners
        double pillarH = 3.4 * Math.sin(Math.min(1.0F, p * 1.1F) * Math.PI);
        if (pillarH > 0.1) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI * 0.5 + Math.PI * 0.25;
                Vec3d base = e.start.add(Math.cos(a) * 2.4, 0.0, Math.sin(a) * 2.4);
                drawRingRibbon(matrices, glow, base, 0.55 * (1.0 - p * 0.4), pillarH, 14,
                        185, 24, 142, fade * 0.75F);
                drawBeam(matrices, glow, base, base.add(0.0, pillarH * 1.15, 0.0), 0.18 * fade,
                        245, 78, 220, fade);
            }
        }
    }

    /** 3. Carrier Acid Volley: toxic emerald-violet muzzle shock-cone + 5 fanning launch arcs. */
    private static void renderAcid(MatrixStack matrices, VertexConsumer glow, Effect e, float p) {
        float fade = 1.0F - p;
        Vec3d aim = safeNorm(e.end);
        Vec3d right = safeNorm(aim.crossProduct(new Vec3d(0.0, 1.0, 0.0)));
        Vec3d up = safeNorm(right.crossProduct(aim));

        // Expanding muzzle shock ring oriented perpendicular to aim
        Vec3d ringCenter = e.start.add(aim.multiply(0.9 + p * 2.2));
        double ringR = 0.25 + p * 1.25;
        drawOrientedRing(matrices, glow, ringCenter, right, up, ringR, 0.16, 20, 132, 245, 42, fade);

        // 5 fanning glowing acid launch arcs
        for (int i = -2; i <= 2; i++) {
            Vec3d dir = aim.rotateY(i * 0.16F);
            Vec3d prev = e.start.add(dir.multiply(0.4));
            double reach = 1.8 + p * e.radius;
            for (int s = 1; s <= 6; s++) {
                double t = s / 6.0;
                Vec3d next = e.start.add(dir.multiply(0.4 + reach * t))
                        .add(0.0, Math.sin(t * Math.PI) * 0.25 - t * t * 0.4, 0.0);
                drawBeam(matrices, glow, prev, next, 0.11 * fade * (1.0 - t * 0.5),
                        i % 2 == 0 ? 128 : 184, i % 2 == 0 ? 245 : 64, i % 2 == 0 ? 44 : 230, fade * 0.85F);
                prev = next;
            }
        }
    }

    /** 4. Carrier Dash: streaking dark-crimson/violet claw-slash tunnel ribbons + cross-slash arcs. */
    private static void renderDash(MatrixStack matrices, VertexConsumer glow, Effect e, float p) {
        float fade = (1.0F - p) * (1.0F - p * 0.35F);
        Vec3d dir = safeNorm(e.end.subtract(e.start));
        Vec3d right = safeNorm(dir.crossProduct(new Vec3d(0.0, 1.0, 0.0)));
        Vec3d up = safeNorm(right.crossProduct(dir));

        // 4 spiraling crimson-violet claw trails along the lunge path
        for (int claw = 0; claw < 4; claw++) {
            double baseAngle = claw * Math.PI * 0.5 + 0.4;
            Vec3d prev = null;
            for (int s = 0; s <= 12; s++) {
                double t = s / 12.0;
                double twist = baseAngle + t * 1.4;
                double r = 0.65 * Math.sin(t * Math.PI) + 0.25;
                Vec3d pt = e.start.lerp(e.end, t)
                        .add(right.multiply(Math.cos(twist) * r))
                        .add(up.multiply(Math.sin(twist) * r));
                if (prev != null) {
                    int red = claw % 2 == 0 ? 232 : 172;
                    int grn = claw % 2 == 0 ? 26 : 38;
                    int blu = claw % 2 == 0 ? 104 : 245;
                    drawBeam(matrices, glow, prev, pt, 0.14 * fade, red, grn, blu, fade);
                }
                prev = pt;
            }
        }
        // 3 shock rings slicing through the dash tunnel
        for (int i = 1; i <= 3; i++) {
            double t = i * 0.28;
            Vec3d center = e.start.lerp(e.end, t);
            drawOrientedRing(matrices, glow, center, right, up, 0.75 + p * 0.9, 0.16, 18,
                    205, 40, 228, fade * 0.85F);
        }
    }

    /** 5. NEW Carrier Spikes: sequential erupting line of giant 3D chitin spikes + glowing fissures. */
    private static void renderSpikes(WorldRenderContext context, MatrixStack matrices,
                                     VertexConsumer glow, VertexConsumer spikes, Effect e, float p) {
        Vec3d flat = safeNorm(e.end);
        int count = e.extra.length;
        for (int i = 0; i < count; i++) {
            float delay = i * 0.045F;
            float local = (p - delay) / Math.max(0.15F, 1.0F - delay);
            if (local <= 0.0F || local >= 1.0F) {
                continue;
            }
            float growth = local < 0.22F ? local / 0.22F
                    : local < 0.72F ? 1.0F
                    : (1.0F - local) / 0.28F;
            double dist = 2.0 + i * 1.65;
            Vec3d base = new Vec3d(e.start.x + flat.x * dist, e.extra[i] - 0.15, e.start.z + flat.z * dist);
            double height = (2.35 + (i % 3) * 0.55) * growth;
            Vec3d tip = base.add(flat.x * 0.65 * growth, height, flat.z * 0.65 * growth);
            drawSpike(context, matrices, spikes, base, tip, 0.42 * growth);
            // Glowing crimson-violet fissure ring at the spike base
            drawFlatRing(matrices, glow, base.add(0.0, 0.2, 0.0), 0.1, 0.85 * growth, 14,
                    220, 36, 148, growth * 0.85F);
            // Secondary flanking mini-spike
            Vec3d side = new Vec3d(-flat.z, 0.0, flat.x).multiply((i % 2 == 0 ? 1 : -1) * 0.55);
            Vec3d subBase = base.add(side);
            Vec3d subTip = subBase.add(side.x * 0.7 * growth, height * 0.62, side.z * 0.7 * growth);
            drawSpike(context, matrices, spikes, subBase, subTip, 0.25 * growth);
        }
    }

    /** 6. NEW Carrier Life Siphon: pulsing 3D blood-violet bio-tethers draining every linked foe. */
    private static void renderSiphon(WorldRenderContext context, MatrixStack matrices,
                                     VertexConsumer glow, Effect e, float p, float time, float tickDelta) {
        Entity caster = context.world().getEntityById(e.sourceId);
        if (caster == null) {
            return;
        }
        float fade = p < 0.08F ? p / 0.08F : (p > 0.85F ? (1.0F - p) / 0.15F : 1.0F);
        Vec3d chest = caster.getLerpedPos(tickDelta).add(0.0, caster.getHeight() * 0.58, 0.0);
        drawRingRibbon(matrices, glow, chest.subtract(0.0, 0.2, 0.0), 0.75 + Math.sin(time * 0.4) * 0.1,
                0.28, 20, 210, 30, 145, fade * 0.7F);

        for (int targetId : e.extra) {
            Entity victim = context.world().getEntityById(targetId);
            if (victim == null || !victim.isAlive()) {
                continue;
            }
            Vec3d vCenter = victim.getLerpedPos(tickDelta).add(0.0, victim.getHeight() * 0.5, 0.0);
            Vec3d mid = vCenter.lerp(chest, 0.5).add(0.0, 0.75 + Math.sin(time * 0.35 + targetId) * 0.3, 0.0);
            Vec3d prev = vCenter;
            for (int s = 1; s <= 12; s++) {
                double t = s / 12.0;
                Vec3d pt = vCenter.multiply((1 - t) * (1 - t))
                        .add(mid.multiply(2 * t * (1 - t)))
                        .add(chest.multiply(t * t));
                // Pulsing bead moving from victim -> caster
                double wave = 0.5 + 0.5 * Math.sin((t * 8.0 - time * 0.65) * Math.PI);
                double width = 0.07 + 0.08 * wave;
                drawBeam(matrices, glow, prev, pt, width,
                        (int) (180 + 75 * wave), 24, (int) (110 + 125 * wave), fade);
                prev = pt;
            }
            // Draining ring orbiting the victim
            drawRingRibbon(matrices, glow, vCenter.subtract(0.0, 0.15, 0.0),
                    victim.getWidth() * 0.75 + 0.15, 0.22, 16, 235, 32, 118, fade * 0.85F);
        }
    }

    /** 7. Cleaner Purifying Pulse: expanding cyan-white plasma dome & concentric cleansing rings. */
    private static void renderPulse(MatrixStack matrices, VertexConsumer glow, Effect e, float p) {
        float fade = (1.0F - p) * (1.0F - p * 0.3F);
        double r = 0.6 + e.radius * Math.pow(p, 0.55);
        Vec3d c = e.start.add(0.0, 0.12, 0.0);
        drawRingRibbon(matrices, glow, c, r, 1.5 * (1.0 - p * 0.4), 40, 72, 235, 255, fade);
        drawFlatRing(matrices, glow, c, Math.max(0.1, r - 0.8), r, 36, 175, 248, 255, fade * 0.75F);
        // Translucent expanding purifying dome rings
        for (int i = 1; i <= 3; i++) {
            double lat = i * Math.PI / 8.0;
            double rr = r * Math.cos(lat);
            double yy = r * Math.sin(lat) * 0.6;
            drawRingRibbon(matrices, glow, c.add(0.0, yy, 0.0), rr, 0.24, 32, 95, 224, 255, fade * 0.55F);
        }
    }

    /** 8. Cleaner Swarm Scanner: expanding holographic cyan radar dome & meridian arcs. */
    private static void renderScan(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        float fade = (1.0F - p) * (1.0F - p * 0.25F);
        double r = 1.0 + e.radius * p;
        drawRingRibbon(matrices, glow, e.start, r, 0.45, 48, 56, 232, 255, fade);
        drawRingRibbon(matrices, glow, e.start.add(0.0, r * 0.35, 0.0), r * 0.88, 0.25, 40,
                92, 245, 255, fade * 0.65F);
        drawRingRibbon(matrices, glow, e.start.subtract(0.0, r * 0.25, 0.0), r * 0.92, 0.25, 40,
                92, 245, 255, fade * 0.55F);
        // Rotating vertical radar meridian ring
        double rot = time * 0.14;
        Vec3d axis1 = new Vec3d(Math.cos(rot), 0.0, Math.sin(rot));
        Vec3d axis2 = new Vec3d(0.0, 1.0, 0.0);
        drawOrientedRing(matrices, glow, e.start, axis1, axis2, r * 0.55, 0.2, 32, 130, 248, 255, fade * 0.5F);
    }

    /** 9. Cleaner Bio-Injector: rising twin-helix cyan & gold healing spiral around the player. */
    private static void renderInject(WorldRenderContext context, MatrixStack matrices,
                                     VertexConsumer glow, Effect e, float p, float time, float tickDelta) {
        Entity caster = context.world().getEntityById(e.sourceId);
        Vec3d base = caster != null ? caster.getLerpedPos(tickDelta) : e.start;
        float fade = p < 0.15F ? p / 0.15F : (1.0F - (p - 0.15F) / 0.85F);
        for (int strand = 0; strand < 2; strand++) {
            Vec3d prev = null;
            for (int s = 0; s <= 18; s++) {
                double t = s / 18.0;
                double a = t * Math.PI * 3.5 + time * 0.35 + strand * Math.PI;
                Vec3d pt = base.add(Math.cos(a) * e.radius, t * 2.35, Math.sin(a) * e.radius);
                if (prev != null) {
                    if (strand == 0) {
                        drawBeam(matrices, glow, prev, pt, 0.08, 72, 242, 255, fade);
                    } else {
                        drawBeam(matrices, glow, prev, pt, 0.08, 255, 224, 92, fade);
                    }
                }
                prev = pt;
            }
        }
        drawFlatRing(matrices, glow, base.add(0.0, 0.08 + p * 2.1, 0.0), 0.55, 0.95, 24,
                110, 250, 240, fade * 0.8F);
    }

    /** 10. Cleaner Fire Grenade: glowing parabolic arc + expanding fiery plasma blast & scorch ring. */
    private static void renderGrenade(MatrixStack matrices, VertexConsumer glow, Effect e, float p) {
        float fade = 1.0F - p;
        // Parabolic plasma tracer
        if (p < 0.55F) {
            float arcFade = 1.0F - p / 0.55F;
            Vec3d mid = e.start.lerp(e.end, 0.5).add(0.0, 2.8, 0.0);
            Vec3d prev = e.start;
            for (int s = 1; s <= 14; s++) {
                double t = s / 14.0;
                Vec3d pt = e.start.multiply((1 - t) * (1 - t))
                        .add(mid.multiply(2 * t * (1 - t)))
                        .add(e.end.multiply(t * t));
                drawBeam(matrices, glow, prev, pt, 0.09 * arcFade, 255, 178, 52, arcFade);
                prev = pt;
            }
        }
        // Expanding fiery explosion rings & sphere arcs
        double r = 0.5 + e.radius * Math.pow(p, 0.45);
        drawRingRibbon(matrices, glow, e.end.add(0.0, 0.15, 0.0), r, 1.15 * fade, 32, 255, 128, 32, fade);
        drawFlatRing(matrices, glow, e.end.add(0.0, 0.08, 0.0), 0.1, r * 0.95, 28, 255, 212, 76, fade * 0.8F);
        drawOrientedRing(matrices, glow, e.end.add(0.0, 0.5, 0.0), new Vec3d(1, 0, 0), new Vec3d(0, 1, 0),
                r * 0.7, 0.24, 24, 255, 92, 28, fade * 0.75F);
        drawOrientedRing(matrices, glow, e.end.add(0.0, 0.5, 0.0), new Vec3d(0, 0, 1), new Vec3d(0, 1, 0),
                r * 0.7, 0.24, 24, 255, 185, 58, fade * 0.75F);
    }

    /** 11. Cleaner Grapple Hook: taut glowing metallic energy cable + spinning cyan anchor clamp. */
    private static void renderGrapple(WorldRenderContext context, MatrixStack matrices,
                                      VertexConsumer glow, Effect e, float p, float time, float tickDelta) {
        Entity caster = context.world().getEntityById(e.sourceId);
        Vec3d from = caster != null
                ? caster.getLerpedPos(tickDelta).add(0.0, caster.getHeight() * 0.65, 0.0)
                : e.start;
        float fade = p > 0.75F ? (1.0F - p) / 0.25F : 1.0F;
        drawBeam(matrices, glow, from, e.end, 0.065, 172, 242, 255, fade);
        drawBeam(matrices, glow, from, e.end, 0.03, 255, 255, 255, fade);
        Vec3d a1 = new Vec3d(Math.cos(time * 0.4), 0.0, Math.sin(time * 0.4));
        Vec3d a2 = new Vec3d(0.0, 1.0, 0.0);
        drawOrientedRing(matrices, glow, e.end, a1, a2, 0.45, 0.1, 16, 86, 232, 255, fade);
    }

    /** 12. NEW Cleaner Plasma Beam: searing twin-core cyan-white laser + spinning focus rings. */
    private static void renderBeam(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        float fade = 1.0F - p * p;
        Vec3d dir = safeNorm(e.end.subtract(e.start));
        Vec3d right = safeNorm(dir.crossProduct(new Vec3d(0.0, 1.0, 0.0)));
        Vec3d up = safeNorm(right.crossProduct(dir));

        // Outer cyan plasma sheath + blazing white core
        drawBeam(matrices, glow, e.start, e.end, e.radius * (1.0 - p * 0.45), 48, 214, 255, fade * 0.85F);
        drawBeam(matrices, glow, e.start, e.end, e.radius * 0.45 * (1.0 - p * 0.3), 235, 252, 255, fade);

        // 6 glowing focus rings along the beam
        for (int i = 1; i <= 6; i++) {
            double t = i / 7.0;
            Vec3d c = e.start.lerp(e.end, t);
            double rr = 0.55 + 0.35 * Math.sin(time * 0.5 + i);
            drawOrientedRing(matrices, glow, c, right, up, rr, 0.14, 18, 96, 240, 255, fade * 0.85F);
        }
        // Impact flare at beam tip
        drawOrientedRing(matrices, glow, e.end, right, up, 0.8 + p * 1.4, 0.25, 20, 180, 250, 255, fade);
    }

    /** 13. NEW Cleaner Aegis Shield Dome: glowing protective cyan energy sphere following the Cleaner. */
    private static void renderShield(WorldRenderContext context, MatrixStack matrices,
                                     VertexConsumer glow, Effect e, float p, float time, float tickDelta) {
        Entity caster = context.world().getEntityById(e.sourceId);
        Vec3d base = caster != null ? caster.getLerpedPos(tickDelta) : e.start;
        float fade = p < 0.06F ? p / 0.06F : (p > 0.88F ? (1.0F - p) / 0.12F : 1.0F);
        double pulse = 1.0 + 0.03 * Math.sin(time * 0.35);
        double r = e.radius * pulse;

        // 4 horizontal dome latitude bands
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 9.0;
            double rr = r * Math.cos(angle);
            double yy = 0.12 + r * Math.sin(angle) * 0.85;
            drawRingRibbon(matrices, glow, base.add(0.0, yy, 0.0), rr, i == 0 ? 0.42 : 0.22, 36,
                    64, 224, 255, fade * (i == 0 ? 0.72F : 0.42F));
        }
        // 3 rotating vertical energy ribs forming a full sci-fi dome
        for (int i = 0; i < 3; i++) {
            double rot = time * 0.04 + i * Math.PI / 3.0;
            Vec3d axis = new Vec3d(Math.cos(rot), 0.0, Math.sin(rot));
            Vec3d prev = null;
            for (int s = 0; s <= 16; s++) {
                double a = s * Math.PI / 16.0;
                Vec3d pt = base.add(axis.multiply(Math.cos(a) * r)).add(0.0, 0.1 + Math.sin(a) * r * 0.85, 0.0);
                if (prev != null) {
                    drawBeam(matrices, glow, prev, pt, 0.09, 98, 238, 255, fade * 0.55F);
                }
                prev = pt;
            }
        }
    }


    private static void renderBeaconCharge(MatrixStack matrices, VertexConsumer glow, Effect e, float time) {
        float charge = MathHelper.clamp(e.radius, 0.02F, 1.0F);
        Vec3d center = e.start;
        Vec3d core = center.add(0.0, 2.35, 0.0);
        double spin = time * (0.12 + charge * 0.42);
        float intensity = 0.55F + charge * 0.45F;

        drawFlatRing(matrices, glow, center.subtract(0.0, 0.42, 0.0), 2.95, 3.35, 40,
                52, 214, 255, 0.45F + charge * 0.45F);

        double[][] offsets = {{0, -3}, {0, 3}, {3, 0}, {-3, 0}};
        for (int p = 0; p < 4; p++) {
            Vec3d pylonTop = center.add(offsets[p][0], 0.55, offsets[p][1]);
            Vec3d mid = pylonTop.lerp(core, 0.5).add(0.0, 0.95 + Math.sin(time * 0.25 + p) * 0.2, 0.0);
            Vec3d prev = pylonTop;
            for (int s = 1; s <= 10; s++) {
                double t = s / 10.0;
                Vec3d pt = pylonTop.multiply((1 - t) * (1 - t))
                        .add(mid.multiply(2 * t * (1 - t)))
                        .add(core.multiply(t * t));
                double pulse = 0.5 + 0.5 * Math.sin((t * 6.0 - time * 0.45) * Math.PI);
                double width = 0.08 + charge * 0.12 + pulse * 0.07;
                drawBeam(matrices, glow, prev, pt, width,
                        (int) (75 + 165 * pulse * charge), (int) (215 + 35 * pulse), 255, intensity);
                prev = pt;
            }
            drawFlatRing(matrices, glow, pylonTop.add(0.0, 0.05, 0.0), 0.18, 0.58 + charge * 0.2, 16,
                    92, 238, 255, intensity);
        }

        double coreR = 0.35 + charge * 1.15 + Math.sin(time * 0.4) * 0.06;
        Vec3d axX = new Vec3d(Math.cos(spin), 0.0, Math.sin(spin));
        Vec3d axZ = new Vec3d(-Math.sin(spin), 0.0, Math.cos(spin));
        Vec3d axY = new Vec3d(0.0, 1.0, 0.0);
        drawOrientedRing(matrices, glow, core, axX, axY, coreR * 0.65, 0.28 + charge * 0.2, 24,
                215, 250, 255, intensity);
        drawOrientedRing(matrices, glow, core, axZ, axY, coreR * 0.65, 0.28 + charge * 0.2, 24,
                110, 238, 255, intensity);
        drawOrientedRing(matrices, glow, core, axX, axZ, coreR * 0.68, 0.24 + charge * 0.18, 24,
                255, 224, 118, intensity * 0.9F);

        double gyroR = 1.15 + charge * 1.1;
        Vec3d tiltA = new Vec3d(Math.cos(spin * 1.3), Math.sin(spin * 0.7) * 0.55, Math.sin(spin * 1.3)).normalize();
        Vec3d tiltB = safeNorm(tiltA.crossProduct(new Vec3d(0.0, 1.0, 0.0)));
        drawOrientedRing(matrices, glow, core, tiltA, tiltB, gyroR, 0.14 + charge * 0.12, 28,
                255, 206, 68, 0.55F + charge * 0.45F);

        Vec3d tiltC = new Vec3d(Math.cos(-spin * 1.1), 0.65, Math.sin(-spin * 1.1)).normalize();
        Vec3d tiltD = safeNorm(tiltC.crossProduct(new Vec3d(1.0, 0.0, 0.0)));
        drawOrientedRing(matrices, glow, core, tiltC, tiltD, gyroR * 1.22, 0.12 + charge * 0.1, 28,
                64, 224, 255, 0.5F + charge * 0.45F);

        Vec3d skyTop = center.add(0.0, 150.0, 0.0);
        double beamWidth = 0.14 + charge * 0.72;
        drawBeam(matrices, glow, core, skyTop, beamWidth, 56, 214, 255, 0.45F + charge * 0.5F);
        drawBeam(matrices, glow, core, skyTop, beamWidth * 0.42, 232, 252, 255, 0.6F + charge * 0.4F);

        Vec3d prevH = null;
        for (int s = 0; s <= 28; s++) {
            double h = s * 1.6;
            double a = s * 0.65 - time * (0.35 + charge * 0.45);
            double hr = 0.65 + charge * 0.75;
            Vec3d pt = core.add(Math.cos(a) * hr, h, Math.sin(a) * hr);
            if (prevH != null) {
                float hFade = (1.0F - s / 29.0F) * (0.45F + charge * 0.55F);
                drawBeam(matrices, glow, prevH, pt, 0.09 + charge * 0.06, 255, 220, 96, hFade);
            }
            prevH = pt;
        }
    }

    private static void renderBeaconFire(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        float env = p < 0.08F ? p / 0.08F
                : p < 0.65F ? 1.0F
                : (1.0F - p) / 0.35F;
        Vec3d base = e.start;
        Vec3d tip = base.lerp(e.end, Math.min(1.0, p * 7.0));
        double width = e.radius * (0.65 + 0.45 * env);

        drawBeam(matrices, glow, base, tip, width * 1.25, 255, 214, 96, env * 0.48F);
        drawBeam(matrices, glow, base, tip, width * 0.85, 58, 224, 255, env * 0.88F);
        drawBeam(matrices, glow, base, tip, width * 0.42, 245, 254, 255, env);

        for (int strand = 0; strand < 2; strand++) {
            Vec3d prev = null;
            for (int s = 0; s <= 32; s++) {
                double t = s / 32.0;
                double y = t * 110.0;
                double a = t * Math.PI * 10.0 - time * 0.55 + strand * Math.PI;
                double r = width * 1.35 + Math.sin(t * Math.PI) * 1.2;
                Vec3d pt = base.add(Math.cos(a) * r, y, Math.sin(a) * r);
                if (prev != null) {
                    if (strand == 0) {
                        drawBeam(matrices, glow, prev, pt, 0.28 * env, 255, 222, 86, env * 0.9F);
                    } else {
                        drawBeam(matrices, glow, prev, pt, 0.28 * env, 118, 244, 255, env * 0.9F);
                    }
                }
                prev = pt;
            }
        }

        for (int i = 0; i < 6; i++) {
            double cycle = ((time * 0.045) + i / 6.0) % 1.0;
            double ry = cycle * 120.0;
            double rr = width * (1.2 + (1.0 - cycle) * 1.4);
            float rFade = env * (float) Math.sin(cycle * Math.PI);
            drawRingRibbon(matrices, glow, base.add(0.0, ry, 0.0), rr, 1.4, 28,
                    164, 246, 255, rFade * 0.85F);
        }

        for (int i = 0; i < 3; i++) {
            float local = MathHelper.clamp((p - i * 0.12F) / 0.65F, 0.0F, 1.0F);
            if (local <= 0.0F || local >= 1.0F) {
                continue;
            }
            double gr = 1.5 + 26.0 * Math.pow(local, 0.55);
            float gFade = (1.0F - local) * (1.0F - local * 0.3F);
            drawRingRibbon(matrices, glow, base.add(0.0, 0.15, 0.0), gr, 2.2 * gFade, 36,
                    92, 232, 255, gFade * 0.85F);
            drawFlatRing(matrices, glow, base.add(0.0, 0.08, 0.0), Math.max(0.2, gr - 2.2), gr, 36,
                    255, 224, 108, gFade * 0.7F);
        }
    }

    private static void renderSkyClear(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        Vec3d apex = e.start;
        float wp = MathHelper.clamp((p - 0.05F) / 0.95F, 0.0F, 1.0F);
        if (wp <= 0.0F) {
            return;
        }
        float fade = wp < 0.12F ? wp / 0.12F : (float) Math.pow(1.0F - (wp - 0.12F) / 0.88F, 1.25);

        double waveR = 5.0 + e.radius * Math.pow(wp, 0.62);
        double trailR = Math.max(1.0, waveR - 22.0);
        drawFlatRing(matrices, glow, apex, trailR, waveR, 64, 108, 240, 255, fade * 0.92F);
        drawFlatRing(matrices, glow, apex.add(0.0, 1.5, 0.0), Math.max(1.0, waveR * 0.72 - 14.0), waveR * 0.72, 56,
                255, 228, 120, fade * 0.75F);
        drawRingRibbon(matrices, glow, apex.subtract(0.0, 6.0, 0.0), waveR, 12.0 * fade, 56,
                168, 248, 255, fade * 0.7F);

        for (int i = 1; i <= 3; i++) {
            double frac = i / 4.0;
            double rr = waveR * Math.cos(frac * 0.9);
            double dy = -Math.sin(frac * 0.9) * 28.0 * wp;
            drawRingRibbon(matrices, glow, apex.add(0.0, dy, 0.0), rr, 5.5 * fade, 48,
                    84, 226, 255, fade * 0.45F);
        }

        int rays = 12;
        double rayLen = 14.0 + waveR * 0.78;
        for (int i = 0; i < rays; i++) {
            double a = i * (Math.PI * 2.0 / rays) + time * 0.008;
            Vec3d outer = apex.add(Math.cos(a) * rayLen, -14.0 * wp, Math.sin(a) * rayLen);
            drawBeam(matrices, glow, apex, outer, 1.8 * fade,
                    i % 2 == 0 ? 255 : 152, i % 2 == 0 ? 236 : 246, i % 2 == 0 ? 156 : 255, fade * 0.65F);
        }

        if (e.end.squaredDistanceTo(apex.x, e.end.y, apex.z) > 100.0 && wp < 0.7F) {
            float coreFade = 1.0F - wp / 0.7F;
            drawBeam(matrices, glow, e.end.add(0.0, 140.0, 0.0), e.end, 2.4 * coreFade, 68, 228, 255, coreFade * 0.9F);
            drawBeam(matrices, glow, e.end.add(0.0, 140.0, 0.0), e.end, 1.1 * coreFade, 245, 255, 255, coreFade);
        }
    }

    /** 17. Barrier Pylon 3D Dome Boundary Flash: golden-amber spherical dome showing exact protection radius. */
    private static void renderBarrierDome(MatrixStack matrices, VertexConsumer glow, Effect e, float p, float time) {
        float fade = p < 0.15F ? p / 0.15F : (1.0F - (p - 0.15F) / 0.85F);
        fade = MathHelper.clamp(fade, 0.0F, 1.0F);
        double expand = Math.min(1.0, p / 0.22);
        double r = e.radius * (0.25 + 0.75 * Math.pow(expand, 0.45));
        Vec3d c = e.start;
        drawRingRibbon(matrices, glow, c.add(0.0, 0.15, 0.0), r, 0.95 * fade, 48, 255, 198, 52, fade * 0.92F);
        drawFlatRing(matrices, glow, c.add(0.0, 0.08, 0.0), Math.max(0.2, r - 0.8), r, 48, 255, 224, 108, fade * 0.7F);
        for (int i = 1; i <= 4; i++) {
            double lat = i * (Math.PI * 0.46 / 4.0);
            double rr = r * Math.cos(lat);
            double yy = r * Math.sin(lat);
            drawRingRibbon(matrices, glow, c.add(0.0, yy, 0.0), rr, 0.35 * fade, 40,
                    i % 2 == 0 ? 110 : 255, i % 2 == 0 ? 236 : 204, i % 2 == 0 ? 255 : 64, fade * 0.58F);
        }
        double spin = time * 0.04;
        Vec3d ax1 = new Vec3d(Math.cos(spin), 0.0, Math.sin(spin));
        Vec3d ax2 = new Vec3d(-Math.sin(spin), 0.0, Math.cos(spin));
        Vec3d up = new Vec3d(0.0, 1.0, 0.0);
        drawOrientedRing(matrices, glow, c, ax1, up, r, 0.28 * fade, 44, 255, 210, 74, fade * 0.42F);
        drawOrientedRing(matrices, glow, c, ax2, up, r, 0.28 * fade, 44, 96, 232, 255, fade * 0.32F);
    }

    // =========================================================================
    // Low-level 3D Geometry Primitives (safe, double-sided, fullbright)
    // =========================================================================

    private static Vec3d safeNorm(Vec3d v) {
        if (v.lengthSquared() < 1e-6) {
            return new Vec3d(1.0, 0.0, 0.0);
        }
        return v.normalize();
    }

    private static void drawRingRibbon(MatrixStack matrices, VertexConsumer vc, Vec3d center,
                                       double radius, double height, int segs, int r, int g, int b, float fade) {
        if (radius < 0.05 || height < 0.02 || fade <= 0.01F) {
            return;
        }
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2.0 / segs;
            double a1 = (i + 1) * Math.PI * 2.0 / segs;
            Vec3d p0 = center.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius);
            Vec3d p1 = center.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius);
            drawGlowQuad(matrices, vc, p0, p1, p1.add(0.0, height, 0.0), p0.add(0.0, height, 0.0), r, g, b, fade);
        }
    }

    private static void drawFlatRing(MatrixStack matrices, VertexConsumer vc, Vec3d center,
                                     double innerR, double outerR, int segs, int r, int g, int b, float fade) {
        if (outerR <= innerR || fade <= 0.01F) {
            return;
        }
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2.0 / segs;
            double a1 = (i + 1) * Math.PI * 2.0 / segs;
            Vec3d i0 = center.add(Math.cos(a0) * innerR, 0.0, Math.sin(a0) * innerR);
            Vec3d o0 = center.add(Math.cos(a0) * outerR, 0.0, Math.sin(a0) * outerR);
            Vec3d o1 = center.add(Math.cos(a1) * outerR, 0.0, Math.sin(a1) * outerR);
            Vec3d i1 = center.add(Math.cos(a1) * innerR, 0.0, Math.sin(a1) * innerR);
            drawGlowQuad(matrices, vc, i0, o0, o1, i1, r, g, b, fade);
        }
    }

    private static void drawOrientedRing(MatrixStack matrices, VertexConsumer vc, Vec3d center,
                                         Vec3d axisA, Vec3d axisB, double radius, double width, int segs,
                                         int r, int g, int b, float fade) {
        if (radius < 0.05 || fade <= 0.01F) {
            return;
        }
        double r0 = Math.max(0.02, radius - width * 0.5);
        double r1 = radius + width * 0.5;
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2.0 / segs;
            double a1 = (i + 1) * Math.PI * 2.0 / segs;
            Vec3d d0 = axisA.multiply(Math.cos(a0)).add(axisB.multiply(Math.sin(a0)));
            Vec3d d1 = axisA.multiply(Math.cos(a1)).add(axisB.multiply(Math.sin(a1)));
            drawGlowQuad(matrices, vc, center.add(d0.multiply(r0)), center.add(d0.multiply(r1)),
                    center.add(d1.multiply(r1)), center.add(d1.multiply(r0)), r, g, b, fade);
        }
    }

    /** Crossed twin-ribbon glowing beam visible cleanly from every angle. */
    private static void drawBeam(MatrixStack matrices, VertexConsumer vc, Vec3d from, Vec3d to,
                                 double halfWidth, int r, int g, int b, float fade) {
        Vec3d diff = to.subtract(from);
        if (diff.lengthSquared() < 1e-6 || halfWidth <= 0.002 || fade <= 0.01F) {
            return;
        }
        Vec3d dir = diff.normalize();
        Vec3d ref = Math.abs(dir.y) > 0.9 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d side = safeNorm(dir.crossProduct(ref)).multiply(halfWidth);
        Vec3d up = safeNorm(side.crossProduct(dir)).multiply(halfWidth);
        drawGlowQuad(matrices, vc, from.subtract(side), from.add(side), to.add(side), to.subtract(side), r, g, b, fade);
        drawGlowQuad(matrices, vc, from.subtract(up), from.add(up), to.add(up), to.subtract(up), r, g, b, fade);
    }

    /** Solid 3D 4-sided tapered chitin spike rising from base to tip. */
    private static void drawSpike(WorldRenderContext context, MatrixStack matrices, VertexConsumer vc,
                                  Vec3d base, Vec3d tip, double halfBase) {
        Vec3d diff = tip.subtract(base);
        if (diff.lengthSquared() < 1e-5 || halfBase <= 0.02) {
            return;
        }
        Vec3d dir = diff.normalize();
        Vec3d ref = Math.abs(dir.y) > 0.9 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d s = safeNorm(dir.crossProduct(ref)).multiply(halfBase);
        Vec3d u = safeNorm(s.crossProduct(dir)).multiply(halfBase);
        Vec3d[] ring = {base.add(s), base.add(u), base.subtract(s), base.subtract(u)};
        int light = WorldRenderer.getLightmapCoordinates(context.world(), BlockPos.ofFloored(base.add(0.0, 0.5, 0.0)));
        Matrix4f posMat = matrices.peek().getPositionMatrix();
        Matrix3f normMat = matrices.peek().getNormalMatrix();
        for (int i = 0; i < 4; i++) {
            Vec3d a = ring[i];
            Vec3d b = ring[(i + 1) % 4];
            Vec3d n = safeNorm(b.subtract(a).crossProduct(tip.subtract(a)));
            emit(vc, posMat, normMat, a, 0.0F, 1.0F, 255, 255, 255, 255, light, n);
            emit(vc, posMat, normMat, b, 1.0F, 1.0F, 255, 255, 255, 255, light, n);
            emit(vc, posMat, normMat, tip, 0.5F, 0.0F, 255, 255, 255, 255, light, n);
            emit(vc, posMat, normMat, tip, 0.5F, 0.0F, 255, 255, 255, 255, light, n);
        }
    }

    /** Double-sided additive-emissive quad with color attenuated by fade for smooth fade-out. */
    private static void drawGlowQuad(MatrixStack matrices, VertexConsumer vc, Vec3d a, Vec3d b, Vec3d c, Vec3d d,
                                     int r, int g, int bCol, float fade) {
        float f = MathHelper.clamp(fade, 0.0F, 1.0F);
        int cr = (int) (r * f);
        int cg = (int) (g * f);
        int cb = (int) (bCol * f);
        int ca = (int) (255 * f);
        if (cr == 0 && cg == 0 && cb == 0) {
            return;
        }
        Matrix4f posMat = matrices.peek().getPositionMatrix();
        Matrix3f normMat = matrices.peek().getNormalMatrix();
        Vec3d n = new Vec3d(0.0, 1.0, 0.0);
        // Front face
        emit(vc, posMat, normMat, a, 0.0F, 0.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, b, 1.0F, 0.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, c, 1.0F, 1.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, d, 0.0F, 1.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        // Back face (so RenderLayer.getEyes is visible from both sides)
        emit(vc, posMat, normMat, d, 0.0F, 1.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, c, 1.0F, 1.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, b, 1.0F, 0.0F, cr, cg, cb, ca, FULLBRIGHT, n);
        emit(vc, posMat, normMat, a, 0.0F, 0.0F, cr, cg, cb, ca, FULLBRIGHT, n);
    }

    private static void emit(VertexConsumer vc, Matrix4f posMat, Matrix3f normMat, Vec3d pt,
                             float u, float v, int r, int g, int b, int a, int light, Vec3d normal) {
        vc.vertex(posMat, (float) pt.x, (float) pt.y, (float) pt.z)
                .color(r, g, b, a)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(normMat, (float) normal.x, (float) normal.y, (float) normal.z)
                .next();
    }
}
