package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.CatEntityRenderer;
import net.minecraft.client.render.entity.ChickenEntityRenderer;
import net.minecraft.client.render.entity.CowEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.PigEntityRenderer;
import net.minecraft.client.render.entity.WolfEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.SheepEntityModel;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.ChickenEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.Identifier;

/** Vanilla animal shapes with infected hides. */
public final class InfectedRenderers {
    private InfectedRenderers() {
    }

    private static Identifier hide(String animal) {
        return AstralBlight.id("textures/entity/infected_" + animal + ".png");
    }

    public static void register() {
        EntityRendererRegistry.register(ModEntities.INFECTED_COW, Cow::new);
        EntityRendererRegistry.register(ModEntities.INFECTED_PIG, Pig::new);
        EntityRendererRegistry.register(ModEntities.INFECTED_SHEEP, Sheep::new);
        EntityRendererRegistry.register(ModEntities.INFECTED_CHICKEN, Chicken::new);
        EntityRendererRegistry.register(ModEntities.INFECTED_WOLF, Wolf::new);
        EntityRendererRegistry.register(ModEntities.INFECTED_CAT, Cat::new);
    }

    private static final class Cow extends CowEntityRenderer {
        Cow(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(CowEntity entity) {
            return hide("cow");
        }
    }

    private static final class Pig extends PigEntityRenderer {
        Pig(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(PigEntity entity) {
            return hide("pig");
        }
    }

    /** Without the wool layer: the fleece has rotted away. */
    private static final class Sheep extends MobEntityRenderer<SheepEntity, SheepEntityModel<SheepEntity>> {
        Sheep(EntityRendererFactory.Context context) {
            super(context, new SheepEntityModel<>(context.getPart(EntityModelLayers.SHEEP)), 0.7F);
        }

        @Override
        public Identifier getTexture(SheepEntity entity) {
            return hide("sheep");
        }
    }

    private static final class Chicken extends ChickenEntityRenderer {
        Chicken(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(ChickenEntity entity) {
            return hide("chicken");
        }
    }

    private static final class Wolf extends WolfEntityRenderer {
        Wolf(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(WolfEntity entity) {
            return hide("wolf");
        }
    }

    private static final class Cat extends CatEntityRenderer {
        Cat(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(CatEntity entity) {
            return hide("cat");
        }
    }
}
