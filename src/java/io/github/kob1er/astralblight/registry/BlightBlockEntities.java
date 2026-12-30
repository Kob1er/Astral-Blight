package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.block.BlightedChestBlockEntity;
import io.github.kob1er.astralblight.block.BlightedFurnaceBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class BlightBlockEntities {
    public static final BlockEntityType<BlightedChestBlockEntity> CHEST = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, AstralBlight.id("blighted_chest"),
            FabricBlockEntityTypeBuilder.create(BlightedChestBlockEntity::new, BlightVariants.CHEST).build());
    public static final BlockEntityType<BlightedFurnaceBlockEntity> FURNACE = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, AstralBlight.id("blighted_furnace"),
            FabricBlockEntityTypeBuilder.create(BlightedFurnaceBlockEntity::new, BlightVariants.FURNACE).build());

    private BlightBlockEntities() {
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering block entities");
    }
}
