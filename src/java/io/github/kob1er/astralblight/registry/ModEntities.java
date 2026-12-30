package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.GrazerEntity;
import io.github.kob1er.astralblight.entity.ReaperEntity;
import io.github.kob1er.astralblight.entity.SpitterEntity;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.entity.StriderEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
    public static final EntityType<SporeScoutEntity> SPORE_SCOUT =
            monster("spore_scout", SporeScoutEntity::new, 0.9F, 0.7F);
    public static final EntityType<ReaperEntity> REAPER = monster("reaper", ReaperEntity::new, 1.2F, 2.3F);
    public static final EntityType<SpitterEntity> SPITTER = monster("spitter", SpitterEntity::new, 1.1F, 1.2F);
    public static final EntityType<StriderEntity> STRIDER = monster("strider", StriderEntity::new, 0.9F, 1.6F);
    public static final EntityType<GrazerEntity> GRAZER = Registry.register(Registries.ENTITY_TYPE,
            AstralBlight.id("grazer"),
            FabricEntityTypeBuilder.<GrazerEntity>create(SpawnGroup.CREATURE, GrazerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.9F, 0.9F))
                    .trackRangeChunks(8)
                    .build());
    public static final EntityType<AcidBlobEntity> ACID_BLOB = Registry.register(Registries.ENTITY_TYPE,
            AstralBlight.id("acid_blob"),
            FabricEntityTypeBuilder.<AcidBlobEntity>create(SpawnGroup.MISC, AcidBlobEntity::new)
                    .dimensions(EntityDimensions.fixed(0.35F, 0.35F))
                    .trackRangeChunks(4)
                    .trackedUpdateRate(10)
                    .build());

    private ModEntities() {
    }

    private static <T extends Entity> EntityType<T> monster(String name, EntityType.EntityFactory<T> factory,
                                                            float width, float height) {
        return Registry.register(Registries.ENTITY_TYPE, AstralBlight.id(name),
                FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, factory)
                        .dimensions(EntityDimensions.fixed(width, height))
                        .trackRangeChunks(8)
                        .build());
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(SPORE_SCOUT, SporeScoutEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(REAPER, ReaperEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SPITTER, SpitterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(STRIDER, StriderEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GRAZER, GrazerEntity.createAttributes());
    }
}
