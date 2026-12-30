package io.github.kob1er.astralblight.registry;

import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.sound.SoundEvent;

public enum ModArmorMaterials implements ArmorMaterial {
    MEMBRANE("astralblight_membrane", 8, new int[]{1, 2, 3, 1}, 12, 0.0F, 0.0F),
    CHITIN("astralblight_chitin", 40, new int[]{3, 6, 8, 3}, 14, 2.0F, 0.1F);

    private final String name;
    private final int durability;
    /** Helmet, chestplate, leggings, boots. */
    private final int[] protection;
    private final int enchantability;
    private final float toughness;
    private final float knockbackResistance;

    ModArmorMaterials(String name, int durability, int[] protection, int enchantability,
                      float toughness, float knockbackResistance) {
        this.name = name;
        this.durability = durability;
        this.protection = protection;
        this.enchantability = enchantability;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    @Override
    public int getDurability(ArmorItem.Type type) {
        return durability * switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
    }

    @Override
    public int getProtection(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> protection[0];
            case CHESTPLATE -> protection[1];
            case LEGGINGS -> protection[2];
            case BOOTS -> protection[3];
        };
    }

    @Override
    public int getEnchantability() {
        return enchantability;
    }

    @Override
    public SoundEvent getEquipSound() {
        return ModSounds.SCOUT_STEP;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.ofItems(ModBlocks.BLIGHT_FLESH);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
