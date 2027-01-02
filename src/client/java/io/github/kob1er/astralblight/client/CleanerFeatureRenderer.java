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

/** A Cleaner's gear: respirator, goggles, an air tank and a shoulder lamp. */
public class CleanerFeatureRenderer
        extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier TEXTURE = AstralBlight.id("textures/entity/cleaner.png");
    private static final Identifier GLOW = AstralBlight.id("textures/entity/cleaner_glow.png");

    private final ModelPart torso;
    private final ModelPart head;

    public CleanerFeatureRenderer(
            FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
        ModelPart root = model().createModel();
        this.torso = root.getChild("torso");
        this.head = root.getChild("head");
    }

    private static TexturedModelData model() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        // Air tank with two valves, and a lamp on the shoulder.
        root.addChild("torso", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0F, 1.0F, 1.9F, 6.0F, 9.0F, 3.0F)
                .uv(32, 0).cuboid(-2.0F, -0.5F, 2.7F, 1.0F, 2.0F, 1.0F)
                .uv(32, 0).cuboid(1.0F, -0.5F, 2.7F, 1.0F, 2.0F, 1.0F)
                .uv(48, 48).cuboid(3.0F, -1.2F, -2.06F, 2.0F, 2.0F, 2.0F), ModelTransform.NONE);

        // Respirator with two round filters, and goggles.
        root.addChild("head", ModelPartBuilder.create()
                .uv(0, 16).cuboid(-2.5F, -3.5F, -4.95F, 5.0F, 3.0F, 1.05F)
                .uv(20, 16).cuboid(-4.0F, -3.0F, -5.35F, 2.0F, 2.0F, 2.0F)
                .uv(20, 16).cuboid(2.0F, -3.0F, -5.35F, 2.0F, 2.0F, 2.0F)
                .uv(56, 56).cuboid(-3.5F, -5.5F, -4.45F, 2.5F, 1.5F, 0.55F)
                .uv(56, 56).cuboid(1.0F, -5.5F, -4.45F, 2.5F, 1.5F, 0.55F)
                .uv(32, 16).cuboid(-4.4F, -5.0F, -4.35F, 8.8F, 0.6F, 0.45F), ModelTransform.NONE);

        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible() || !ClientCarriers.isCleaner(player.getUuid())) {
            return;
        }
        matrices.push();
        getContextModel().body.rotate(matrices);
        draw(torso, matrices, vertexConsumers, light);
        matrices.pop();

        matrices.push();
        getContextModel().head.rotate(matrices);
        draw(head, matrices, vertexConsumers, light);
        matrices.pop();
    }

    private static void draw(ModelPart part, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
        VertexConsumer solid = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        part.render(matrices, solid, light, OverlayTexture.DEFAULT_UV);
        VertexConsumer glow = vertexConsumers.getBuffer(RenderLayer.getEyes(GLOW));
        part.render(matrices, glow, 15728640, OverlayTexture.DEFAULT_UV);
    }
}
