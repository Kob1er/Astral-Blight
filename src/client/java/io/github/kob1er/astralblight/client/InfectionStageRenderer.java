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
 * Shows progressive infection stages (25%, 50%, 75%) directly on the player's body:
 * - 25%: creeping violet veins on arms + faint purple eye glow
 * - 50%: torso/face veins + shoulder spore pustules & spine ridges
 * - 75%: heavy biomass crust + back chitin spikes & writhing budding mini-tendrils
 */
public class InfectionStageRenderer
        extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier TEX_25 = AstralBlight.id("textures/entity/infection_25.png");
    private static final Identifier GLOW_25 = AstralBlight.id("textures/entity/infection_25_glow.png");
    private static final Identifier TEX_50 = AstralBlight.id("textures/entity/infection_50.png");
    private static final Identifier GLOW_50 = AstralBlight.id("textures/entity/infection_50_glow.png");
    private static final Identifier TEX_75 = AstralBlight.id("textures/entity/infection_75.png");
    private static final Identifier GLOW_75 = AstralBlight.id("textures/entity/infection_75_glow.png");
    private static final Identifier GROWTH_TEX = AstralBlight.id("textures/entity/carrier.png");

    private final ModelPart shoulderPustules;
    private final ModelPart backSpikes;
    private final ModelPart budLeft;
    private final ModelPart budRight;

    public InfectionStageRenderer(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
        ModelPart root = buildModel().createModel();
        this.shoulderPustules = root.getChild("pustules");
        this.backSpikes = root.getChild("spikes");
        this.budLeft = root.getChild("bud_left");
        this.budRight = root.getChild("bud_right");
    }

    private static TexturedModelData buildModel() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("pustules", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-6.0F, -1.0F, -2.5F, 3.0F, 3.0F, 5.0F)
                .uv(0, 0).cuboid(3.0F, -1.0F, -2.5F, 3.0F, 3.0F, 5.0F)
                .uv(16, 0).cuboid(-1.5F, 1.5F, 1.80F, 3.0F, 3.0F, 2.2F),
                ModelTransform.NONE);
        root.addChild("spikes", ModelPartBuilder.create()
                .uv(0, 10).cuboid(-1.0F, 1.0F, 1.86F, 2.0F, 2.0F, 4.2F)
                .uv(0, 10).cuboid(-1.0F, 4.5F, 1.86F, 2.0F, 2.0F, 4.7F)
                .uv(0, 10).cuboid(-1.0F, 8.0F, 1.86F, 2.0F, 2.0F, 3.7F),
                ModelTransform.NONE);
        root.addChild("bud_left", ModelPartBuilder.create()
                .uv(12, 12).cuboid(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 7.0F),
                ModelTransform.pivot(2.5F, 3.0F, 1.75F));
        root.addChild("bud_right", ModelPartBuilder.create()
                .uv(12, 12).cuboid(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 7.0F),
                ModelTransform.pivot(-2.5F, 3.0F, 1.75F));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible() || ClientCarriers.contains(player.getUuid())) {
            return;
        }
        int infection = ClientCarriers.infectionOf(player.getUuid());
        if (infection < 25) {
            return;
        }
        Identifier tex = infection >= 75 ? TEX_75 : infection >= 50 ? TEX_50 : TEX_25;
        Identifier glow = infection >= 75 ? GLOW_75 : infection >= 50 ? GLOW_50 : GLOW_25;
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();

        // Render translucent infection veins/crust over the player skin
        matrices.push();
        matrices.scale(1.015F, 1.015F, 1.015F);
        VertexConsumer overlay = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(tex));
        model.render(matrices, overlay, light, OverlayTexture.DEFAULT_UV, 1.0F, 1.0F, 1.0F, 1.0F);
        VertexConsumer eyes = vertexConsumers.getBuffer(RenderLayer.getEyes(glow));
        model.render(matrices, eyes, 15728640, OverlayTexture.DEFAULT_UV, 1.0F, 1.0F, 1.0F, 1.0F);
        matrices.pop();

        // 50%+: 3D shoulder spore growths; 75%+: spine spikes & budding mini-tendrils
        if (infection >= 50) {
            matrices.push();
            model.body.rotate(matrices);
            VertexConsumer solid = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(GROWTH_TEX));
            shoulderPustules.render(matrices, solid, light, OverlayTexture.DEFAULT_UV);
            if (infection >= 75) {
                backSpikes.render(matrices, solid, light, OverlayTexture.DEFAULT_UV);
                float sway = MathHelper.sin(animationProgress * 0.16F) * 0.35F;
                budLeft.yaw = 0.55F + sway;
                budLeft.pitch = 0.25F + sway * 0.4F;
                budRight.yaw = -0.55F - sway;
                budRight.pitch = 0.25F - sway * 0.4F;
                budLeft.render(matrices, solid, light, OverlayTexture.DEFAULT_UV);
                budRight.render(matrices, solid, light, OverlayTexture.DEFAULT_UV);
            }
            matrices.pop();
        }
    }
}
