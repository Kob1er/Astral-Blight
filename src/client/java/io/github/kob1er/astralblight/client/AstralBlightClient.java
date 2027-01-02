package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.registry.BlightVariants;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModFluids;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.block.Block;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class AstralBlightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        CarrierKeys.register();
        TendrilRenderer.register();
        TendrilLocomotion.register();
        AbilityVfxRenderer.register();
        InfectedRenderers.register();
        for (Block cutout : new Block[]{BlightVariants.GLASS, BlightVariants.PANE,
                BlightVariants.DOOR, BlightVariants.TRAPDOOR}) {
            BlockRenderLayerMap.INSTANCE.putBlock(cutout, RenderLayer.getCutout());
        }
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.CARRIERS, (client, handler, buf, responseSender) -> {
            Set<UUID> carriers = new HashSet<>();
            int count = buf.readVarInt();
            for (int i = 0; i < count; i++) {
                carriers.add(buf.readUuid());
            }
            Set<UUID> cleaners = new HashSet<>();
            int sworn = buf.readVarInt();
            for (int i = 0; i < sworn; i++) {
                cleaners.add(buf.readUuid());
            }
            Set<UUID> alphas = new HashSet<>();
            int alphaCount = buf.readVarInt();
            for (int i = 0; i < alphaCount; i++) {
                alphas.add(buf.readUuid());
            }
            Set<UUID> disguised = new HashSet<>();
            int disgCount = buf.readVarInt();
            for (int i = 0; i < disgCount; i++) {
                disguised.add(buf.readUuid());
            }
            Map<UUID, Integer> infections = new HashMap<>();
            int infCount = buf.readVarInt();
            for (int i = 0; i < infCount; i++) {
                infections.put(buf.readUuid(), buf.readVarInt());
            }
            client.execute(() -> ClientCarriers.set(carriers, cleaners, alphas, disguised, infections));
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                helper.register(new InfectionStageRenderer(playerRenderer));
                helper.register(new CarrierFeatureRenderer(playerRenderer));
                helper.register(new CleanerFeatureRenderer(playerRenderer));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.IMPACT, (client, handler, buf, responseSender) -> {
            float strength = buf.readFloat();
            client.execute(() -> ImpactEffects.start(strength));
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.INFECTION, (client, handler, buf, responseSender) -> {
            int value = buf.readVarInt();
            client.execute(() -> InfectionHud.set(value));
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.ATMOSPHERE, (client, handler, buf, responseSender) -> {
            float intensity = buf.readFloat();
            client.execute(() -> ClientAtmosphere.setTarget(intensity));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            InfectionHud.set(0);
            ClientCarriers.clear();
            ClientAtmosphere.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientAtmosphere.tick());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BLIGHTED_LEAVES, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BLIGHTED_GRASS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ASTRAL_CRYSTAL_CLUSTER, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SPORE_GROWTH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BIO_GRID, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ANALYZER, RenderLayer.getTranslucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PYLON, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BARRIER_PYLON, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ORBITAL_BEACON, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ACID_TURRET, RenderLayer.getCutout());
        FluidRenderHandlerRegistry.INSTANCE.register(ModFluids.STILL_ICHOR, ModFluids.FLOWING_ICHOR,
                new SimpleFluidRenderHandler(
                        AstralBlight.id("block/ichor_still"),
                        AstralBlight.id("block/ichor_flow")
                ));
        BlockRenderLayerMap.INSTANCE.putFluids(RenderLayer.getTranslucent(),
                ModFluids.STILL_ICHOR, ModFluids.FLOWING_ICHOR);
        EntityRendererRegistry.register(ModEntities.SPORE_SCOUT, SporeScoutRenderer::new);
        EntityRendererRegistry.register(ModEntities.REAPER,
                context -> new BlightMobRenderer<>(context, "reaper", 0.8F));
        EntityRendererRegistry.register(ModEntities.SPITTER,
                context -> new BlightMobRenderer<>(context, "spitter", 0.7F));
        EntityRendererRegistry.register(ModEntities.STRIDER,
                context -> new BlightMobRenderer<>(context, "strider", 0.5F));
        EntityRendererRegistry.register(ModEntities.GRAZER,
                context -> new BlightMobRenderer<>(context, "grazer", 0.5F));
        EntityRendererRegistry.register(ModEntities.ASTRAL_LEVIATHAN,
                context -> new BlightMobRenderer<>(context, "leviathan", 2.0F));
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FRUIT_SAC, RenderLayer.getCutout());
        EntityRendererRegistry.register(ModEntities.ACID_BLOB, FlyingItemEntityRenderer::new);
        HudRenderCallback.EVENT.register(HorrorOverlay::render);
        HudRenderCallback.EVENT.register(InfectionHud::render);
        HudRenderCallback.EVENT.register(CarrierKeys::render);
        ClientTickEvents.END_CLIENT_TICK.register(client -> ImpactEffects.tick());
        HudRenderCallback.EVENT.register(ImpactEffects::render);
    }
}
