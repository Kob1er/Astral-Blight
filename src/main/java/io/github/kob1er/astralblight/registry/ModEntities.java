package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.AstralLeviathanEntity;
import io.github.kob1er.astralblight.entity.GrazerEntity;
import io.github.kob1er.astralblight.entity.InfectedCowEntity;
import io.github.kob1er.astralblight.entity.InfectedPigEntity;
import io.github.kob1er.astralblight.entity.InfectedSheepEntity;
import io.github.kob1er.astralblight.entity.InfectedChickenEntity;
import io.github.kob1er.astralblight.entity.InfectedWolfEntity;
import io.github.kob1er.astralblight.entity.InfectedCatEntity;
import io.github.kob1er.astralblight.entity.InfectedVillagerEntity;
import io.github.kob1er.astralblight.entity.ReaperEntity;
import io.github.kob1er.astralblight.entity.SpitterEntity;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.entity.StriderEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.passive.ChickenEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
    public static final EntityType<SporeScoutEntity> SPORE_SCOUT =
            monster("spore_scout", SporeScoutEntity::new, 0.9F, 0.7F);
    public static final EntityType<ReaperEntity> REAPER = monster("reaper", ReaperEntity::new, 1.2F, 2.3F);
    public static final EntityType<SpitterEntity> SPITTER = monster("spitter", SpitterEntity::new, 1.1F, 1.2F);
    public static final EntityType<StriderEntity> STRIDER = monster("strider", StriderEntity::new, 0.9F, 1.6F);
    public static final EntityType<AstralLeviathanEntity> ASTRAL_LEVIATHAN = Registry.register(
            Registries.ENTITY_TYPE, AstralBlight.id("leviathan"),
            FabricEntityTypeBuilder.<AstralLeviathanEntity>create(SpawnGroup.MONSTER, AstralLeviathanEntity::new)
                    .dimensions(EntityDimensions.fixed(3.2F, 3.4F))
                    .trackRangeChunks(12)
                    .fireImmune()
                    .build());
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

    public static final EntityType<InfectedCowEntity> INFECTED_COW =
            animal("infected_cow", InfectedCowEntity::new, 0.9F, 1.4F);
    public static final EntityType<InfectedPigEntity> INFECTED_PIG =
            animal("infected_pig", InfectedPigEntity::new, 0.9F, 0.9F);
    public static final EntityType<InfectedSheepEntity> INFECTED_SHEEP =
            animal("infected_sheep", InfectedSheepEntity::new, 0.9F, 1.3F);
    public static final EntityType<InfectedChickenEntity> INFECTED_CHICKEN =
            animal("infected_chicken", InfectedChickenEntity::new, 0.4F, 0.7F);
    public static final EntityType<InfectedWolfEntity> INFECTED_WOLF =
            animal("infected_wolf", InfectedWolfEntity::new, 0.6F, 0.85F);
    public static final EntityType<InfectedCatEntity> INFECTED_CAT =
            animal("infected_cat", InfectedCatEntity::new, 0.6F, 0.7F);
    public static final EntityType<InfectedVillagerEntity> INFECTED_VILLAGER =
            monster("infected_villager", InfectedVillagerEntity::new, 0.6F, 1.95F);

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

    private static <T extends Entity> EntityType<T> animal(String name, EntityType.EntityFactory<T> factory,
                                                           float width, float height) {
        return Registry.register(Registries.ENTITY_TYPE, AstralBlight.id(name),
                FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, factory)
                        .dimensions(EntityDimensions.fixed(width, height))
                        .trackRangeChunks(8)
                        .build());
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(SPORE_SCOUT, SporeScoutEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(REAPER, ReaperEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SPITTER, SpitterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(STRIDER, StriderEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ASTRAL_LEVIATHAN, AstralLeviathanEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GRAZER, GrazerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(INFECTED_COW, CowEntity.createCowAttributes()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.0));
        FabricDefaultAttributeRegistry.register(INFECTED_PIG, PigEntity.createPigAttributes()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0));
        FabricDefaultAttributeRegistry.register(INFECTED_SHEEP, SheepEntity.createSheepAttributes()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.0));
        FabricDefaultAttributeRegistry.register(INFECTED_CHICKEN, ChickenEntity.createChickenAttributes()
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 1.0));
        FabricDefaultAttributeRegistry.register(INFECTED_WOLF, WolfEntity.createWolfAttributes());
        FabricDefaultAttributeRegistry.register(INFECTED_CAT, CatEntity.createCatAttributes());
        FabricDefaultAttributeRegistry.register(INFECTED_VILLAGER, InfectedVillagerEntity.createAttributes());
    }
}
