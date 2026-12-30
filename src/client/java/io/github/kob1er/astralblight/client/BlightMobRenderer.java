package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class BlightMobRenderer<T extends Entity & GeoEntity> extends GeoEntityRenderer<T> {
    public BlightMobRenderer(EntityRendererFactory.Context context, String name, float shadow) {
        super(context, new DefaultedEntityGeoModel<>(AstralBlight.id(name), true));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = shadow;
    }
}
