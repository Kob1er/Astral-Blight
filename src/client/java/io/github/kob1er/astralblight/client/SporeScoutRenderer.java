package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class SporeScoutRenderer extends GeoEntityRenderer<SporeScoutEntity> {
    public SporeScoutRenderer(EntityRendererFactory.Context context) {
        super(context, new DefaultedEntityGeoModel<>(AstralBlight.id("spore_scout"), true));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.4F;
    }
}
