package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.item.BlightFoodItem;
import io.github.kob1er.astralblight.item.CleansingSerumItem;
import io.github.kob1er.astralblight.item.IchorConcentrateItem;
import io.github.kob1er.astralblight.item.SamplerItem;
import io.github.kob1er.astralblight.item.SwarmCommandItem;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import io.github.kob1er.astralblight.item.PlasmaThrowerItem;
import io.github.kob1er.astralblight.item.PureSerumItem;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModItems {
    public static final Item STAR_SHARD = Registry.register(Registries.ITEM, AstralBlight.id("star_shard"),
            new Item(new Item.Settings()));

    public static final Item ASTRAL_CRYSTAL = Registry.register(Registries.ITEM, AstralBlight.id("astral_crystal"),
            new Item(new Item.Settings()));

    public static final Item SAMPLER = Registry.register(Registries.ITEM, AstralBlight.id("sampler"),
            new SamplerItem(new Item.Settings().maxDamage(64)));
    public static final Item BLIGHT_SAMPLE = Registry.register(Registries.ITEM, AstralBlight.id("blight_sample"),
            new Item(new Item.Settings().maxCount(16)));
    public static final Item CLEANSING_SERUM = Registry.register(Registries.ITEM, AstralBlight.id("cleansing_serum"),
            new CleansingSerumItem(new Item.Settings().maxCount(16)));

    public static final Item SPORE_SCOUT_EGG = Registry.register(Registries.ITEM,
            AstralBlight.id("spore_scout_spawn_egg"),
            new SpawnEggItem(ModEntities.SPORE_SCOUT, 0x1A0B1F, 0xE0203C, new Item.Settings()));

    public static final Item REAPER_EGG = egg("reaper", ModEntities.REAPER, 0x20111C, 0xD8CBB0);
    public static final Item SPITTER_EGG = egg("spitter", ModEntities.SPITTER, 0x2A1230, 0x9CD12E);
    public static final Item STRIDER_EGG = egg("strider", ModEntities.STRIDER, 0x0C0712, 0x7A2BE0);
    public static final Item LEVIATHAN_EGG = egg("leviathan", ModEntities.ASTRAL_LEVIATHAN, 0x160822, 0xFF2878);
    public static final Item SWARM_COMMAND = Registry.register(Registries.ITEM, AstralBlight.id("swarm_command"),
            new SwarmCommandItem(new Item.Settings().maxCount(1)));
    /** Only used to draw the spitter's projectile. */
    public static final Item ACID_BLOB = Registry.register(Registries.ITEM, AstralBlight.id("acid_blob"),
            new Item(new Item.Settings()));

    public static final Item RAW_BLIGHT_MEAT = food("raw_blight_meat", 100,
            new FoodComponent.Builder().hunger(3).saturationModifier(0.3F).meat().build());
    public static final Item COOKED_BLIGHT_MEAT = food("cooked_blight_meat", 60,
            new FoodComponent.Builder().hunger(8).saturationModifier(0.8F).meat().build());
    public static final Item RAW_INFECTED_BEEF = food("raw_infected_beef", 100,
            new FoodComponent.Builder().hunger(3).saturationModifier(0.3F).meat().build());
    public static final Item COOKED_INFECTED_BEEF = food("cooked_infected_beef", 60,
            new FoodComponent.Builder().hunger(8).saturationModifier(0.8F).meat().build());
    public static final Item RAW_INFECTED_PORKCHOP = food("raw_infected_porkchop", 100,
            new FoodComponent.Builder().hunger(3).saturationModifier(0.3F).meat().build());
    public static final Item COOKED_INFECTED_PORKCHOP = food("cooked_infected_porkchop", 60,
            new FoodComponent.Builder().hunger(8).saturationModifier(0.8F).meat().build());
    public static final Item RAW_INFECTED_MUTTON = food("raw_infected_mutton", 100,
            new FoodComponent.Builder().hunger(2).saturationModifier(0.3F).meat().build());
    public static final Item COOKED_INFECTED_MUTTON = food("cooked_infected_mutton", 60,
            new FoodComponent.Builder().hunger(6).saturationModifier(0.8F).meat().build());
    public static final Item RAW_INFECTED_CHICKEN = food("raw_infected_chicken", 100,
            new FoodComponent.Builder().hunger(2).saturationModifier(0.3F).meat().build());
    public static final Item COOKED_INFECTED_CHICKEN = food("cooked_infected_chicken", 60,
            new FoodComponent.Builder().hunger(6).saturationModifier(0.6F).meat().build());
    public static final Item BLIGHT_FRUIT = food("blight_fruit", 60,
            new FoodComponent.Builder().hunger(4).saturationModifier(0.4F).build());
    public static final Item GRAZER_EGG = egg("grazer", ModEntities.GRAZER, 0x4A2050, 0xE8B8E0);

    public static final Item ICHOR_BUCKET = Registry.register(Registries.ITEM,
            AstralBlight.id("ichor_bucket"),
            new BucketItem(ModFluids.STILL_ICHOR, new Item.Settings().recipeRemainder(Items.BUCKET).maxCount(1)));
    public static final Item ICHOR_CONCENTRATE = Registry.register(Registries.ITEM,
            AstralBlight.id("ichor_concentrate"),
            new IchorConcentrateItem(new Item.Settings().maxCount(16)));

    public static final Item BLUEPRINT = Registry.register(Registries.ITEM, AstralBlight.id("blueprint"),
            new Item(new Item.Settings().maxCount(16)));
    public static final Item PLASMA_THROWER = Registry.register(Registries.ITEM, AstralBlight.id("plasma_thrower"),
            new PlasmaThrowerItem(new Item.Settings().maxDamage(400)));
    public static final Item MEMBRANE_HELMET = armor("membrane_helmet", ModArmorMaterials.MEMBRANE,
            ArmorItem.Type.HELMET);
    public static final Item CHITIN_HELMET = armor("chitin_helmet", ModArmorMaterials.CHITIN, ArmorItem.Type.HELMET);
    public static final Item CHITIN_CHESTPLATE = armor("chitin_chestplate", ModArmorMaterials.CHITIN, ArmorItem.Type.CHESTPLATE);
    public static final Item CHITIN_LEGGINGS = armor("chitin_leggings", ModArmorMaterials.CHITIN, ArmorItem.Type.LEGGINGS);
    public static final Item CHITIN_BOOTS = armor("chitin_boots", ModArmorMaterials.CHITIN, ArmorItem.Type.BOOTS);

    public static final Item PURE_SERUM = Registry.register(Registries.ITEM, AstralBlight.id("pure_serum"),
            new PureSerumItem(new Item.Settings().maxCount(16)));

    public static final Item VILLAGER_BONE = Registry.register(Registries.ITEM, AstralBlight.id("villager_bone"),
            new Item(new Item.Settings()));
    public static final Item INFECTED_COW_EGG = egg("infected_cow", ModEntities.INFECTED_COW, 0x3A1430, 0xD8CBB0);
    public static final Item INFECTED_PIG_EGG = egg("infected_pig", ModEntities.INFECTED_PIG, 0x7A1C4A, 0xE06090);
    public static final Item INFECTED_SHEEP_EGG = egg("infected_sheep", ModEntities.INFECTED_SHEEP, 0x5A2C5A, 0xC8B8D0);
    public static final Item INFECTED_CHICKEN_EGG = egg("infected_chicken", ModEntities.INFECTED_CHICKEN, 0x8A6A80, 0xC01830);
    public static final Item INFECTED_WOLF_EGG = egg("infected_wolf", ModEntities.INFECTED_WOLF, 0x22101E, 0xFF3040);
    public static final Item INFECTED_CAT_EGG = egg("infected_cat", ModEntities.INFECTED_CAT, 0x1A0C22, 0xB040FF);
    public static final Item INFECTED_VILLAGER_EGG = egg("infected_villager", ModEntities.INFECTED_VILLAGER, 0x52324A, 0xF2389A);

    private ModItems() {
    }

    private static Item egg(String name, EntityType<? extends MobEntity> type, int primary, int secondary) {
        return Registry.register(Registries.ITEM, AstralBlight.id(name + "_spawn_egg"),
                new SpawnEggItem(type, primary, secondary, new Item.Settings()));
    }

    private static Item food(String name, int infectionTicks, FoodComponent component) {
        return Registry.register(Registries.ITEM, AstralBlight.id(name),
                new BlightFoodItem(infectionTicks, new Item.Settings().food(component)));
    }

    private static Item armor(String name, ModArmorMaterials material, ArmorItem.Type type) {
        return Registry.register(Registries.ITEM, AstralBlight.id(name),
                new ArmorItem(material, type, new Item.Settings()));
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering items");
    }
}
