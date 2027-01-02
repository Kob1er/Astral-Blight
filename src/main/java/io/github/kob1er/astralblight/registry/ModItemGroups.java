package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

public final class ModItemGroups {
    public static final ItemGroup MAIN = FabricItemGroup.builder()
            .icon(() -> new ItemStack(ModBlocks.BLIGHTED_SOIL))
            .displayName(Text.translatable("itemGroup.astralblight.main"))
            .entries((context, entries) -> {
                entries.add(ModBlocks.BLIGHTED_SOIL);
                entries.add(ModBlocks.BLIGHTED_SLATE);
                entries.add(ModBlocks.STAR_SHARD_ORE);
                entries.add(ModBlocks.BLIGHT_CORE);
                entries.add(ModBlocks.SPORE_GROWTH);
                entries.add(ModItems.STAR_SHARD);
                entries.add(ModBlocks.BLIGHTED_LOG);
                entries.add(ModBlocks.BLIGHTED_LEAVES);
                entries.add(ModBlocks.ASTRAL_CRYSTAL_CLUSTER);
                entries.add(ModItems.ASTRAL_CRYSTAL);
                entries.add(ModBlocks.BLIGHTED_GRASS);
                entries.add(ModItems.SAMPLER);
                entries.add(ModItems.BLIGHT_SAMPLE);
                entries.add(ModBlocks.ANALYZER);
                entries.add(ModItems.CLEANSING_SERUM);
                entries.add(ModItems.PURE_SERUM);
                entries.add(ModBlocks.PYLON);
                entries.add(ModBlocks.BARRIER_PYLON);
                entries.add(ModBlocks.REINFORCED_CHITIN);
                entries.add(ModBlocks.BIO_GRID);
                entries.add(ModBlocks.ORBITAL_BEACON);
                entries.add(ModItems.SWARM_COMMAND);
                entries.add(ModItems.LEVIATHAN_EGG);
                entries.add(ModBlocks.BLIGHT_FLESH);
                entries.add(ModBlocks.BLIGHT_EYE);
                entries.add(ModItems.SPORE_SCOUT_EGG);
                entries.add(ModItems.REAPER_EGG);
                entries.add(ModItems.SPITTER_EGG);
                entries.add(ModItems.STRIDER_EGG);
                entries.add(ModItems.GRAZER_EGG);
                entries.add(ModItems.INFECTED_COW_EGG);
                entries.add(ModItems.INFECTED_PIG_EGG);
                entries.add(ModItems.INFECTED_SHEEP_EGG);
                entries.add(ModItems.INFECTED_CHICKEN_EGG);
                entries.add(ModItems.INFECTED_WOLF_EGG);
                entries.add(ModItems.INFECTED_CAT_EGG);
                entries.add(ModItems.INFECTED_VILLAGER_EGG);
                entries.add(ModItems.VILLAGER_BONE);
                entries.add(ModBlocks.MOTHER_CORE);
                entries.add(ModBlocks.SPIRE_CORE);
                entries.add(ModBlocks.FRUIT_SAC);
                entries.add(ModItems.BLIGHT_FRUIT);
                entries.add(ModItems.RAW_BLIGHT_MEAT);
                entries.add(ModItems.COOKED_BLIGHT_MEAT);
                entries.add(ModItems.RAW_INFECTED_BEEF);
                entries.add(ModItems.COOKED_INFECTED_BEEF);
                entries.add(ModItems.RAW_INFECTED_PORKCHOP);
                entries.add(ModItems.COOKED_INFECTED_PORKCHOP);
                entries.add(ModItems.RAW_INFECTED_MUTTON);
                entries.add(ModItems.COOKED_INFECTED_MUTTON);
                entries.add(ModItems.RAW_INFECTED_CHICKEN);
                entries.add(ModItems.COOKED_INFECTED_CHICKEN);
                entries.add(ModItems.ICHOR_BUCKET);
                entries.add(ModItems.ICHOR_CONCENTRATE);
                entries.add(ModItems.BLUEPRINT);
                entries.add(ModItems.PLASMA_THROWER);
                entries.add(ModBlocks.ACID_TURRET);
                entries.add(ModItems.MEMBRANE_HELMET);
                entries.add(ModItems.CHITIN_HELMET);
                entries.add(ModItems.CHITIN_CHESTPLATE);
                entries.add(ModItems.CHITIN_LEGGINGS);
                entries.add(ModItems.CHITIN_BOOTS);
                BlightVariants.ALL.forEach(entries::add);
            })
            .build();

    private ModItemGroups() {
    }

    public static void register() {
        Registry.register(Registries.ITEM_GROUP, AstralBlight.id("main"), MAIN);
    }
}
