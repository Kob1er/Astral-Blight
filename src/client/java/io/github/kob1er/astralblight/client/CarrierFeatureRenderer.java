package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * What a Carrier looks like: a horned skull mask with six eyes, an open ribcage
 * around a burning heart, four great tendrils, a stinger tail, bone blades and claws.
 */
public class CarrierFeatureRenderer
        extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier TEXTURE = AstralBlight.id("textures/entity/carrier.png");
    private static final Identifier GLOW = AstralBlight.id("textures/entity/carrier_glow.png");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CarrierFeatureRenderer(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
        ModelPart root = model().createModel();
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.rightArm = root.getChild("rightArm");
        this.leftArm = root.getChild("leftArm");
        this.rightLeg = root.getChild("rightLeg");
        this.leftLeg = root.getChild("leftLeg");
    }

    private static TexturedModelData model() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        ModelPartData head = root.addChild("head", ModelPartBuilder.create(), ModelTransform.NONE);
        head.addChild("mask", ModelPartBuilder.create()
                        .uv(75, 33).cuboid(-4.5F, -8.5F, -4.5F, 9.0F, 3.0F, 0.7F)
                        .uv(96, 33).cuboid(-4.5F, -5.5F, -4.5F, 9.0F, 3.0F, 0.6F)
                        .uv(34, 39).cuboid(-2.5F, -2.5F, -4.5F, 5.0F, 2.0F, 0.6F)
                        .uv(121, 25).cuboid(-0.5F, -5.56F, -4.94F, 1.0F, 3.5F, 0.6F)
                        .uv(47, 39).cuboid(-3.5F, -5.0F, -4.8F, 2.2F, 1.3F, 0.4F)
                        .uv(47, 39).cuboid(1.3F, -5.0F, -4.8F, 2.2F, 1.3F, 0.4F)
                        .uv(68, 39).cuboid(-3.8F, -7.0F, -4.8F, 1.3F, 1.0F, 0.4F)
                        .uv(68, 39).cuboid(2.5F, -7.0F, -4.8F, 1.3F, 1.0F, 0.4F)
                        .uv(75, 39).cuboid(-2.0F, -7.9F, -4.8F, 1.0F, 1.0F, 0.4F)
                        .uv(75, 39).cuboid(1.0F, -7.9F, -4.8F, 1.0F, 1.0F, 0.4F)
                        .uv(56, 39).cuboid(-2.3F, -0.6F, -4.7F, 0.7F, 1.6F, 0.7F)
                        .uv(56, 39).cuboid(-0.9F, -0.6F, -4.7F, 0.7F, 1.6F, 0.7F)
                        .uv(56, 39).cuboid(0.4F, -0.6F, -4.7F, 0.7F, 1.6F, 0.7F)
                        .uv(56, 39).cuboid(1.7F, -0.6F, -4.7F, 0.7F, 1.6F, 0.7F),
                ModelTransform.pivot(0.0F, 0.0F, 0.0F));
        ModelPartData p1 = head.addChild("mandible_right", ModelPartBuilder.create()
                        .uv(33, 25).cuboid(-0.7F, 0.0F, -0.9F, 1.4F, 3.6F, 1.4F),
                ModelTransform.of(-3.6F, -2.0F, -3.8F, 0.15F, -0.35F, 0.25F));
        p1.addChild("fang", ModelPartBuilder.create()
                        .uv(117, 33).cuboid(-0.5F, 0.0F, -0.5F, 1.0F, 2.8F, 1.0F),
                ModelTransform.of(0.0F, 3.3F, -0.2F, 0.0F, 0.0F, -0.9F));
        ModelPartData p3 = head.addChild("horn_right", ModelPartBuilder.create()
                        .uv(19, 15).cuboid(-1.3F, -5.0F, -1.3F, 2.6F, 5.0F, 2.6F),
                ModelTransform.of(-3.6F, -7.3F, -1.0F, -0.15F, 0.0F, -0.95F));
        ModelPartData p4 = p3.addChild("mid", ModelPartBuilder.create()
                        .uv(58, 15).cuboid(-0.9F, -4.5F, -0.9F, 1.8F, 4.5F, 1.8F),
                ModelTransform.of(0.0F, -4.6F, 0.0F, -0.5F, 0.0F, 0.55F));
        p4.addChild("tip", ModelPartBuilder.create()
                        .uv(0, 33).cuboid(-0.5F, -4.0F, -0.5F, 1.0F, 4.0F, 1.0F),
                ModelTransform.of(0.0F, -4.2F, 0.0F, -0.6F, 0.0F, 0.5F));
        head.addChild("antler_right", ModelPartBuilder.create()
                        .uv(67, 15).cuboid(-0.6F, -4.5F, -0.6F, 1.2F, 4.5F, 1.2F),
                ModelTransform.of(-1.8F, -7.7F, 1.5F, -0.7F, 0.0F, -0.35F));
        ModelPartData p7 = head.addChild("mandible_left", ModelPartBuilder.create()
                        .uv(33, 25).cuboid(-0.7F, 0.0F, -0.9F, 1.4F, 3.6F, 1.4F),
                ModelTransform.of(3.6F, -2.0F, -3.8F, 0.15F, 0.35F, -0.25F));
        p7.addChild("fang", ModelPartBuilder.create()
                        .uv(117, 33).cuboid(-0.5F, 0.0F, -0.5F, 1.0F, 2.8F, 1.0F),
                ModelTransform.of(0.0F, 3.3F, -0.2F, 0.0F, 0.0F, 0.9F));
        ModelPartData p9 = head.addChild("horn_left", ModelPartBuilder.create()
                        .uv(19, 15).cuboid(-1.3F, -5.0F, -1.3F, 2.6F, 5.0F, 2.6F),
                ModelTransform.of(3.6F, -7.3F, -1.0F, -0.15F, 0.0F, 0.95F));
        ModelPartData p10 = p9.addChild("mid", ModelPartBuilder.create()
                        .uv(58, 15).cuboid(-0.9F, -4.5F, -0.9F, 1.8F, 4.5F, 1.8F),
                ModelTransform.of(0.0F, -4.6F, 0.0F, -0.5F, 0.0F, -0.55F));
        p10.addChild("tip", ModelPartBuilder.create()
                        .uv(0, 33).cuboid(-0.5F, -4.0F, -0.5F, 1.0F, 4.0F, 1.0F),
                ModelTransform.of(0.0F, -4.2F, 0.0F, -0.6F, 0.0F, -0.5F));
        head.addChild("antler_left", ModelPartBuilder.create()
                        .uv(67, 15).cuboid(-0.6F, -4.5F, -0.6F, 1.2F, 4.5F, 1.2F),
                ModelTransform.of(1.8F, -7.7F, 1.5F, -0.7F, 0.0F, 0.35F));
        head.addChild("crest0", ModelPartBuilder.create()
                        .uv(5, 33).cuboid(-0.45F, -3.6F, -0.45F, 0.9F, 3.6F, 0.9F),
                ModelTransform.of(0.0F, -7.7F, -2.5F, -0.45F, 0.0F, 0.0F));
        head.addChild("crest1", ModelPartBuilder.create()
                        .uv(10, 33).cuboid(-0.45F, -3.2F, -0.45F, 0.9F, 3.2F, 0.9F),
                ModelTransform.of(0.0F, -7.7F, -0.5F, -0.63F, 0.0F, 0.0F));
        head.addChild("crest2", ModelPartBuilder.create()
                        .uv(122, 33).cuboid(-0.45F, -2.8F, -0.45F, 0.9F, 2.8F, 0.9F),
                ModelTransform.of(0.0F, -7.7F, 1.5F, -0.81F, 0.0F, 0.0F));
        head.addChild("crest3", ModelPartBuilder.create()
                        .uv(0, 39).cuboid(-0.45F, -2.4F, -0.45F, 0.9F, 2.4F, 0.9F),
                ModelTransform.of(0.0F, -7.7F, 3.5F, -0.99F, 0.0F, 0.0F));
        ModelPartData body = root.addChild("body", ModelPartBuilder.create(), ModelTransform.NONE);
        body.addChild("heart", ModelPartBuilder.create()
                        .uv(42, 25).cuboid(-1.6F, -1.6F, -0.9F, 3.2F, 3.2F, 1.2F),
                ModelTransform.pivot(0.0F, 4.5F, -2.3F));
        ModelPartData p18 = body.addChild("rib_r0", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(-5.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 1.2F, -2.5F));
        p18.addChild("front", ModelPartBuilder.create()
                        .uv(80, 39).cuboid(0.0F, -0.5F, -0.9F, 3.5F, 1.0F, 1.0F),
                ModelTransform.of(-5.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.22F));
        ModelPartData p20 = body.addChild("rib_l0", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(4.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 1.2F, -2.5F));
        p20.addChild("front", ModelPartBuilder.create()
                        .uv(80, 39).cuboid(-3.5F, -0.5F, -0.9F, 3.5F, 1.0F, 1.0F),
                ModelTransform.of(5.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.22F));
        ModelPartData p22 = body.addChild("rib_r1", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(-5.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 3.5F, -2.5F));
        p22.addChild("front", ModelPartBuilder.create()
                        .uv(91, 39).cuboid(0.0F, -0.5F, -0.9F, 3.35F, 1.0F, 1.0F),
                ModelTransform.of(-5.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.22F));
        ModelPartData p24 = body.addChild("rib_l1", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(4.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 3.5F, -2.5F));
        p24.addChild("front", ModelPartBuilder.create()
                        .uv(91, 39).cuboid(-3.35F, -0.5F, -0.9F, 3.35F, 1.0F, 1.0F),
                ModelTransform.of(5.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.22F));
        ModelPartData p26 = body.addChild("rib_r2", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(-5.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 5.8F, -2.5F));
        p26.addChild("front", ModelPartBuilder.create()
                        .uv(102, 39).cuboid(0.0F, -0.5F, -0.9F, 3.2F, 1.0F, 1.0F),
                ModelTransform.of(-5.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.22F));
        ModelPartData p28 = body.addChild("rib_l2", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(4.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 5.8F, -2.5F));
        p28.addChild("front", ModelPartBuilder.create()
                        .uv(102, 39).cuboid(-3.2F, -0.5F, -0.9F, 3.2F, 1.0F, 1.0F),
                ModelTransform.of(5.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.22F));
        ModelPartData p30 = body.addChild("rib_r3", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(-5.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 8.1F, -2.5F));
        p30.addChild("front", ModelPartBuilder.create()
                        .uv(113, 39).cuboid(0.0F, -0.5F, -0.9F, 3.05F, 1.0F, 1.0F),
                ModelTransform.of(-5.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.22F));
        ModelPartData p32 = body.addChild("rib_l3", ModelPartBuilder.create()
                        .uv(76, 15).cuboid(4.2F, -0.5F, -0.4F, 1.0F, 1.0F, 5.2F),
                ModelTransform.pivot(0.0F, 8.1F, -2.5F));
        p32.addChild("front", ModelPartBuilder.create()
                        .uv(113, 39).cuboid(-3.05F, -0.5F, -0.9F, 3.05F, 1.0F, 1.0F),
                ModelTransform.of(5.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.22F));
        body.addChild("collar", ModelPartBuilder.create()
                        .uv(0, 44).cuboid(-4.5F, -0.8F, -0.6F, 9.0F, 1.0F, 1.0F),
                ModelTransform.pivot(0.0F, 0.0F, -2.3F));
        body.addChild("vertebra0", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(15, 33).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 3.2F),
                ModelTransform.of(0.0F, 0.8F, 2.5F, 0.5F, 0.0F, 0.0F));
        body.addChild("vertebra1", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(26, 33).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 3.9F),
                ModelTransform.of(0.0F, 2.7F, 2.5F, 0.45F, 0.0F, 0.0F));
        body.addChild("vertebra2", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(55, 25).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 4.6F),
                ModelTransform.of(0.0F, 4.6F, 2.5F, 0.4F, 0.0F, 0.0F));
        body.addChild("vertebra3", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(26, 33).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 3.9F),
                ModelTransform.of(0.0F, 6.5F, 2.5F, 0.35F, 0.0F, 0.0F));
        body.addChild("vertebra4", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(15, 33).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 3.2F),
                ModelTransform.of(0.0F, 8.4F, 2.5F, 0.3F, 0.0F, 0.0F));
        body.addChild("vertebra5", ModelPartBuilder.create()
                        .uv(5, 39).cuboid(-1.2F, -0.8F, -0.4F, 2.4F, 1.6F, 1.4F)
                        .uv(16, 39).cuboid(-0.5F, -0.5F, 0.8F, 1.0F, 1.0F, 2.5F),
                ModelTransform.of(0.0F, 10.3F, 2.5F, 0.25F, 0.0F, 0.0F));
        body.addChild("sac", ModelPartBuilder.create()
                        .uv(32, 15).cuboid(-3.8F, -2.8F, -0.8F, 2.6F, 5.0F, 2.8F)
                        .uv(45, 15).cuboid(1.2F, -2.2F, -0.8F, 2.6F, 4.4F, 2.4F),
                ModelTransform.pivot(0.0F, 3.5F, 3.1F));
        ModelPartData p42 = body.addChild("upper_right", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-1.7F, -1.7F, 0.0F, 3.4F, 3.4F, 10.0F)
                        .uv(68, 25).cuboid(-2.0F, -2.0F, 3.5F, 4.0F, 4.0F, 1.2F),
                ModelTransform.of(-3.0F, 2.0F, 2.1F, 0.8F, -1.3F, 0.0F));
        ModelPartData p43 = p42.addChild("second", ModelPartBuilder.create()
                        .uv(29, 0).cuboid(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 9.0F),
                ModelTransform.of(0.0F, 0.0F, 9.4F, 0.55F, 0.3F, 0.0F));
        ModelPartData p44 = p43.addChild("third", ModelPartBuilder.create()
                        .uv(86, 0).cuboid(-0.8F, -0.8F, 0.0F, 1.6F, 1.6F, 7.0F)
                        .uv(25, 39).cuboid(-1.0F, -1.0F, 4.8F, 2.0F, 2.0F, 1.4F),
                ModelTransform.of(0.0F, 0.0F, 8.4F, 0.75F, 0.45F, 0.0F));
        p44.addChild("claw", ModelPartBuilder.create()
                        .uv(81, 25).cuboid(-0.35F, -0.35F, 0.0F, 0.7F, 0.7F, 4.2F),
                ModelTransform.of(0.0F, 0.0F, 6.6F, 0.9F, 0.0F, 0.0F));
        ModelPartData p46 = body.addChild("upper_left", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-1.7F, -1.7F, 0.0F, 3.4F, 3.4F, 10.0F)
                        .uv(68, 25).cuboid(-2.0F, -2.0F, 3.5F, 4.0F, 4.0F, 1.2F),
                ModelTransform.of(3.0F, 2.0F, 2.1F, 0.8F, 1.3F, 0.0F));
        ModelPartData p47 = p46.addChild("second", ModelPartBuilder.create()
                        .uv(29, 0).cuboid(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 9.0F),
                ModelTransform.of(0.0F, 0.0F, 9.4F, 0.55F, -0.3F, 0.0F));
        ModelPartData p48 = p47.addChild("third", ModelPartBuilder.create()
                        .uv(86, 0).cuboid(-0.8F, -0.8F, 0.0F, 1.6F, 1.6F, 7.0F)
                        .uv(25, 39).cuboid(-1.0F, -1.0F, 4.8F, 2.0F, 2.0F, 1.4F),
                ModelTransform.of(0.0F, 0.0F, 8.4F, 0.75F, -0.45F, 0.0F));
        p48.addChild("claw", ModelPartBuilder.create()
                        .uv(81, 25).cuboid(-0.35F, -0.35F, 0.0F, 0.7F, 0.7F, 4.2F),
                ModelTransform.of(0.0F, 0.0F, 6.6F, 0.9F, 0.0F, 0.0F));
        ModelPartData p50 = body.addChild("lower_right", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-1.7F, -1.7F, 0.0F, 3.4F, 3.4F, 10.0F)
                        .uv(68, 25).cuboid(-2.0F, -2.0F, 3.5F, 4.0F, 4.0F, 1.2F),
                ModelTransform.of(-3.0F, 7.0F, 2.1F, -0.25F, -1.45F, 0.0F));
        ModelPartData p51 = p50.addChild("second", ModelPartBuilder.create()
                        .uv(29, 0).cuboid(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 9.0F),
                ModelTransform.of(0.0F, 0.0F, 9.4F, 0.35F, 0.3F, 0.0F));
        ModelPartData p52 = p51.addChild("third", ModelPartBuilder.create()
                        .uv(86, 0).cuboid(-0.8F, -0.8F, 0.0F, 1.6F, 1.6F, 7.0F)
                        .uv(25, 39).cuboid(-1.0F, -1.0F, 4.8F, 2.0F, 2.0F, 1.4F),
                ModelTransform.of(0.0F, 0.0F, 8.4F, 0.55F, 0.45F, 0.0F));
        p52.addChild("claw", ModelPartBuilder.create()
                        .uv(81, 25).cuboid(-0.35F, -0.35F, 0.0F, 0.7F, 0.7F, 4.2F),
                ModelTransform.of(0.0F, 0.0F, 6.6F, 0.9F, 0.0F, 0.0F));
        ModelPartData p54 = body.addChild("lower_left", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-1.7F, -1.7F, 0.0F, 3.4F, 3.4F, 10.0F)
                        .uv(68, 25).cuboid(-2.0F, -2.0F, 3.5F, 4.0F, 4.0F, 1.2F),
                ModelTransform.of(3.0F, 7.0F, 2.1F, -0.25F, 1.45F, 0.0F));
        ModelPartData p55 = p54.addChild("second", ModelPartBuilder.create()
                        .uv(29, 0).cuboid(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 9.0F),
                ModelTransform.of(0.0F, 0.0F, 9.4F, 0.35F, -0.3F, 0.0F));
        ModelPartData p56 = p55.addChild("third", ModelPartBuilder.create()
                        .uv(86, 0).cuboid(-0.8F, -0.8F, 0.0F, 1.6F, 1.6F, 7.0F)
                        .uv(25, 39).cuboid(-1.0F, -1.0F, 4.8F, 2.0F, 2.0F, 1.4F),
                ModelTransform.of(0.0F, 0.0F, 8.4F, 0.55F, -0.45F, 0.0F));
        p56.addChild("claw", ModelPartBuilder.create()
                        .uv(81, 25).cuboid(-0.35F, -0.35F, 0.0F, 0.7F, 0.7F, 4.2F),
                ModelTransform.of(0.0F, 0.0F, 6.6F, 0.9F, 0.0F, 0.0F));
        ModelPartData p58 = body.addChild("tail0", ModelPartBuilder.create()
                        .uv(105, 0).cuboid(-1.4F, -1.4F, 0.0F, 2.8F, 2.8F, 5.5F)
                        .uv(21, 44).cuboid(-0.3F, -2.3F, 1.5F, 0.6F, 1.0F, 0.8F),
                ModelTransform.of(0.0F, 10.5F, 2.0F, -0.75F, 0.0F, 0.0F));
        ModelPartData p59 = p58.addChild("tail1", ModelPartBuilder.create()
                        .uv(0, 15).cuboid(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 5.5F)
                        .uv(21, 44).cuboid(-0.3F, -2.1F, 1.5F, 0.6F, 1.0F, 0.8F),
                ModelTransform.of(0.0F, 0.0F, 5.1F, 0.34F, 0.0F, 0.0F));
        ModelPartData p60 = p59.addChild("tail2", ModelPartBuilder.create()
                        .uv(91, 15).cuboid(-0.95F, -0.95F, 0.0F, 1.9F, 1.9F, 5.0F)
                        .uv(21, 44).cuboid(-0.3F, -1.85F, 1.5F, 0.6F, 1.0F, 0.8F),
                ModelTransform.of(0.0F, 0.0F, 5.1F, 0.34F, 0.0F, 0.0F));
        ModelPartData p61 = p60.addChild("tail3", ModelPartBuilder.create()
                        .uv(106, 15).cuboid(-0.75F, -0.75F, 0.0F, 1.5F, 1.5F, 5.0F)
                        .uv(21, 44).cuboid(-0.3F, -1.65F, 1.5F, 0.6F, 1.0F, 0.8F),
                ModelTransform.of(0.0F, 0.0F, 4.6F, 0.34F, 0.0F, 0.0F));
        ModelPartData p62 = p61.addChild("tail4", ModelPartBuilder.create()
                        .uv(0, 25).cuboid(-0.55F, -0.55F, 0.0F, 1.1F, 1.1F, 4.5F)
                        .uv(21, 44).cuboid(-0.3F, -1.45F, 1.5F, 0.6F, 1.0F, 0.8F),
                ModelTransform.of(0.0F, 0.0F, 4.6F, 0.34F, 0.0F, 0.0F));
        p62.addChild("sting", ModelPartBuilder.create()
                        .uv(37, 33).cuboid(-0.4F, -0.4F, 0.0F, 0.8F, 0.8F, 3.4F),
                ModelTransform.of(0.0F, 0.0F, 4.3F, 0.7F, 0.0F, 0.0F));
        ModelPartData rightArm = root.addChild("rightArm", ModelPartBuilder.create(), ModelTransform.NONE);
        rightArm.addChild("pauldron", ModelPartBuilder.create()
                        .uv(63, 0).cuboid(-4.9F, -4.4F, -3.3F, 3.8F, 3.6F, 6.6F)
                        .uv(61, 39).cuboid(-3.9F, -3.6F, -3.8F, 1.8F, 1.8F, 0.6F),
                ModelTransform.pivot(0.7F, 0.0F, 0.0F));
        rightArm.addChild("spike0", ModelPartBuilder.create()
                        .uv(15, 25).cuboid(-0.6F, -5.0F, -0.6F, 1.2F, 5.0F, 1.2F),
                ModelTransform.of(-3.2F, -2.7F, -2.0F, 0.0F, 0.0F, -0.75F));
        rightArm.addChild("spike1", ModelPartBuilder.create()
                        .uv(24, 25).cuboid(-0.6F, -4.7F, -0.6F, 1.2F, 4.4F, 1.2F),
                ModelTransform.of(-3.2F, -2.7F, 0.4F, 0.0F, 0.0F, -1.0F));
        rightArm.addChild("spike2", ModelPartBuilder.create()
                        .uv(94, 25).cuboid(-0.6F, -4.4F, -0.6F, 1.2F, 3.8F, 1.2F),
                ModelTransform.of(-3.2F, -2.7F, 2.4F, 0.0F, 0.0F, -0.7F));
        rightArm.addChild("blade", ModelPartBuilder.create()
                        .uv(54, 0).cuboid(0.0F, 0.0F, 0.0F, 1.0F, 9.0F, 2.2F)
                        .uv(48, 33).cuboid(0.1F, 8.6F, 0.8F, 0.8F, 3.5F, 1.0F),
                ModelTransform.of(-4.1F, 5.0F, 2.0F, 0.35F, 0.0F, 0.0F));
        rightArm.addChild("finger0", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(-2.5F, 10.0F, -2.2F, -0.35F, 0.0F, 0.12F));
        rightArm.addChild("finger1", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(-1.0F, 10.0F, -2.2F, -0.35F, 0.0F, -0.0F));
        rightArm.addChild("finger2", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(0.5F, 10.0F, -2.2F, -0.35F, 0.0F, -0.12F));
        ModelPartData leftArm = root.addChild("leftArm", ModelPartBuilder.create(), ModelTransform.NONE);
        leftArm.addChild("pauldron", ModelPartBuilder.create()
                        .uv(63, 0).cuboid(1.1F, -4.4F, -3.3F, 3.8F, 3.6F, 6.6F)
                        .uv(61, 39).cuboid(2.1F, -3.6F, -3.8F, 1.8F, 1.8F, 0.6F),
                ModelTransform.pivot(-0.7F, 0.0F, 0.0F));
        leftArm.addChild("spike0", ModelPartBuilder.create()
                        .uv(15, 25).cuboid(-0.6F, -5.0F, -0.6F, 1.2F, 5.0F, 1.2F),
                ModelTransform.of(3.2F, -2.7F, -2.0F, 0.0F, 0.0F, 0.75F));
        leftArm.addChild("spike1", ModelPartBuilder.create()
                        .uv(24, 25).cuboid(-0.6F, -4.7F, -0.6F, 1.2F, 4.4F, 1.2F),
                ModelTransform.of(3.2F, -2.7F, 0.4F, 0.0F, 0.0F, 1.0F));
        leftArm.addChild("spike2", ModelPartBuilder.create()
                        .uv(94, 25).cuboid(-0.6F, -4.4F, -0.6F, 1.2F, 3.8F, 1.2F),
                ModelTransform.of(3.2F, -2.7F, 2.4F, 0.0F, 0.0F, 0.7F));
        leftArm.addChild("blade", ModelPartBuilder.create()
                        .uv(54, 0).cuboid(0.0F, 0.0F, 0.0F, 1.0F, 9.0F, 2.2F)
                        .uv(48, 33).cuboid(0.1F, 8.6F, 0.8F, 0.8F, 3.5F, 1.0F),
                ModelTransform.of(3.1F, 5.0F, 2.0F, 0.35F, 0.0F, 0.0F));
        leftArm.addChild("finger0", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(-0.5F, 10.0F, -2.2F, -0.35F, 0.0F, 0.12F));
        leftArm.addChild("finger1", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(1.0F, 10.0F, -2.2F, -0.35F, 0.0F, -0.0F));
        leftArm.addChild("finger2", ModelPartBuilder.create()
                        .uv(103, 25).cuboid(-0.45F, 0.0F, -0.45F, 0.9F, 4.4F, 0.9F),
                ModelTransform.of(2.5F, 10.0F, -2.2F, -0.35F, 0.0F, -0.12F));
        ModelPartData rightLeg = root.addChild("rightLeg", ModelPartBuilder.create(), ModelTransform.NONE);
        rightLeg.addChild("knee", ModelPartBuilder.create()
                        .uv(53, 33).cuboid(-0.9F, -0.9F, -2.8F, 1.8F, 1.8F, 3.0F),
                ModelTransform.of(0.0F, 5.0F, -2.1F, -0.6F, 0.0F, 0.0F));
        rightLeg.addChild("spur", ModelPartBuilder.create()
                        .uv(108, 25).cuboid(-0.6F, -0.6F, 0.0F, 1.2F, 1.2F, 3.2F),
                ModelTransform.of(0.0F, 8.0F, 2.1F, 0.7F, 0.0F, 0.0F));
        rightLeg.addChild("toe0", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(-1.6F, 11.3F, -1.9F, 0.15F, 0.16F, 0.0F));
        rightLeg.addChild("toe1", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(0.0F, 11.3F, -1.9F, 0.15F, -0.0F, 0.0F));
        rightLeg.addChild("toe2", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(1.6F, 11.3F, -1.9F, 0.15F, -0.16F, 0.0F));
        ModelPartData leftLeg = root.addChild("leftLeg", ModelPartBuilder.create(), ModelTransform.NONE);
        leftLeg.addChild("knee", ModelPartBuilder.create()
                        .uv(53, 33).cuboid(-0.9F, -0.9F, -2.8F, 1.8F, 1.8F, 3.0F),
                ModelTransform.of(0.0F, 5.0F, -2.1F, -0.6F, 0.0F, 0.0F));
        leftLeg.addChild("spur", ModelPartBuilder.create()
                        .uv(108, 25).cuboid(-0.6F, -0.6F, 0.0F, 1.2F, 1.2F, 3.2F),
                ModelTransform.of(0.0F, 8.0F, 2.1F, 0.7F, 0.0F, 0.0F));
        leftLeg.addChild("toe0", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(-1.6F, 11.3F, -1.9F, 0.15F, 0.16F, 0.0F));
        leftLeg.addChild("toe1", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(0.0F, 11.3F, -1.9F, 0.15F, -0.0F, 0.0F));
        leftLeg.addChild("toe2", ModelPartBuilder.create()
                        .uv(64, 33).cuboid(-0.55F, -0.55F, -2.6F, 1.1F, 1.1F, 2.8F),
                ModelTransform.of(1.6F, 11.3F, -1.9F, 0.15F, -0.16F, 0.0F));
        return TexturedModelData.of(data, 128, 128);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible() || !ClientCarriers.showsCarrierForm(player.getUuid())) {
            return;
        }
        animate(animationProgress);
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
        attach(head, model.head, matrices, vertexConsumers, light);
        attach(body, model.body, matrices, vertexConsumers, light);
        attach(rightArm, model.rightArm, matrices, vertexConsumers, light);
        attach(leftArm, model.leftArm, matrices, vertexConsumers, light);
        attach(rightLeg, model.rightLeg, matrices, vertexConsumers, light);
        attach(leftLeg, model.leftLeg, matrices, vertexConsumers, light);
    }

    private void animate(float time) {
        float wave;
        wave = time * 0.11F + 0.0F;
        ModelPart upper_rightRoot = body.getChild("upper_right");
        upper_rightRoot.yaw = -1.3F + MathHelper.sin(wave) * 0.22F;
        upper_rightRoot.pitch = 0.8F + MathHelper.sin(wave * 0.7F) * 0.12F;
        ModelPart upper_rightSecond = upper_rightRoot.getChild("second");
        upper_rightSecond.yaw = 0.3F + MathHelper.sin(wave + 1.0F) * 0.3F;
        upper_rightSecond.getChild("third").pitch = 0.75F + MathHelper.sin(wave + 2.0F) * 0.35F;
        wave = time * 0.11F + 1.7F;
        ModelPart upper_leftRoot = body.getChild("upper_left");
        upper_leftRoot.yaw = 1.3F + MathHelper.sin(wave) * 0.22F;
        upper_leftRoot.pitch = 0.8F + MathHelper.sin(wave * 0.7F) * 0.12F;
        ModelPart upper_leftSecond = upper_leftRoot.getChild("second");
        upper_leftSecond.yaw = -0.3F + MathHelper.sin(wave + 1.0F) * 0.3F;
        upper_leftSecond.getChild("third").pitch = 0.75F + MathHelper.sin(wave + 2.0F) * 0.35F;
        wave = time * 0.11F + 3.4F;
        ModelPart lower_rightRoot = body.getChild("lower_right");
        lower_rightRoot.yaw = -1.45F + MathHelper.sin(wave) * 0.22F;
        lower_rightRoot.pitch = -0.25F + MathHelper.sin(wave * 0.7F) * 0.12F;
        ModelPart lower_rightSecond = lower_rightRoot.getChild("second");
        lower_rightSecond.yaw = 0.3F + MathHelper.sin(wave + 1.0F) * 0.3F;
        lower_rightSecond.getChild("third").pitch = 0.55F + MathHelper.sin(wave + 2.0F) * 0.35F;
        wave = time * 0.11F + 5.1F;
        ModelPart lower_leftRoot = body.getChild("lower_left");
        lower_leftRoot.yaw = 1.45F + MathHelper.sin(wave) * 0.22F;
        lower_leftRoot.pitch = -0.25F + MathHelper.sin(wave * 0.7F) * 0.12F;
        ModelPart lower_leftSecond = lower_leftRoot.getChild("second");
        lower_leftSecond.yaw = -0.3F + MathHelper.sin(wave + 1.0F) * 0.3F;
        lower_leftSecond.getChild("third").pitch = 0.55F + MathHelper.sin(wave + 2.0F) * 0.35F;

        // The tail lashes, the mandibles click and the heart beats.
        ModelPart segment = body.getChild("tail0");
        for (int i = 0; i < 5; i++) {
            segment.yaw = MathHelper.sin(time * 0.09F - i * 0.8F) * 0.28F;
            if (i < 4) {
                segment = segment.getChild("tail" + (i + 1));
            }
        }
        float click = Math.max(0.0F, MathHelper.sin(time * 0.35F)) * 0.25F;
        head.getChild("mandible_right").roll = 0.25F + click;
        head.getChild("mandible_left").roll = -0.25F - click;
        float beat = 1.0F + Math.max(0.0F, MathHelper.sin(time * 0.3F)) * 0.3F;
        ModelPart heart = body.getChild("heart");
        heart.xScale = beat;
        heart.yScale = beat;
    }

    /** Follows one limb of the player, with a normal pass and a full-bright one. */
    private static void attach(ModelPart growth, ModelPart limb, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        limb.rotate(matrices);
        VertexConsumer skin = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        growth.render(matrices, skin, light, OverlayTexture.DEFAULT_UV);
        VertexConsumer glow = vertexConsumers.getBuffer(RenderLayer.getEyes(GLOW));
        growth.render(matrices, glow, 15728640, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }
}
