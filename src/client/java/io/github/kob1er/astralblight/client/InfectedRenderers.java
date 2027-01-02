package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Mutated GeckoLib models, animations and emissive glowmasks for all infected passive mobs. */
public final class InfectedRenderers {
    private InfectedRenderers() {
    }

    public static void register() {
        EntityRendererRegistry.register(ModEntities.INFECTED_COW,
                context -> new InfectedAnimalRenderer<>(context, "infected_cow", 0.7F));
        EntityRendererRegistry.register(ModEntities.INFECTED_PIG,
                context -> new InfectedAnimalRenderer<>(context, "infected_pig", 0.7F));
        EntityRendererRegistry.register(ModEntities.INFECTED_SHEEP,
                context -> new InfectedAnimalRenderer<>(context, "infected_sheep", 0.7F));
        EntityRendererRegistry.register(ModEntities.INFECTED_CHICKEN,
                context -> new InfectedAnimalRenderer<>(context, "infected_chicken", 0.35F));
        EntityRendererRegistry.register(ModEntities.INFECTED_WOLF,
                context -> new InfectedAnimalRenderer<>(context, "infected_wolf", 0.5F));
        EntityRendererRegistry.register(ModEntities.INFECTED_CAT,
                context -> new InfectedAnimalRenderer<>(context, "infected_cat", 0.4F));
        EntityRendererRegistry.register(ModEntities.INFECTED_VILLAGER,
                context -> new InfectedAnimalRenderer<>(context, "infected_villager", 0.5F));
    }

    private static final class InfectedAnimalRenderer<T extends MobEntity & GeoEntity>
            extends GeoEntityRenderer<T> {
        InfectedAnimalRenderer(EntityRendererFactory.Context context, String name, float shadow) {
            super(context, new DefaultedEntityGeoModel<>(AstralBlight.id(name), true));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = shadow;
        }

        @Override
        public void render(T entity, float entityYaw, float partialTick, MatrixStack poseStack,
                           VertexConsumerProvider bufferSource, int packedLight) {
            if (entity.isBaby()) {
                poseStack.push();
                poseStack.scale(0.55F, 0.55F, 0.55F);
                super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
                poseStack.pop();
                return;
            }
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
    }
}
