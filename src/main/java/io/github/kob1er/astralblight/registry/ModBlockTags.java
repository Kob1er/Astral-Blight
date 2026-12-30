package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.block.Block;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;

public final class ModBlockTags {
    public static final TagKey<Block> BECOMES_SOIL = of("becomes_blighted_soil");
    public static final TagKey<Block> BECOMES_SLATE = of("becomes_blighted_slate");

    public static final TagKey<Block> VEGETATION = of("blight_vegetation");
    public static final TagKey<Block> BECOMES_GRASS = of("becomes_blighted_grass");
    public static final TagKey<Block> SAMPLEABLE = of("sampleable");

    public static final TagKey<Block> REAPER_BREAKS = of("reaper_breaks");

    public static final TagKey<Block> UNBLIGHTABLE = of("unblightable");

    private ModBlockTags() {
    }

    private static TagKey<Block> of(String name) {
        return TagKey.of(RegistryKeys.BLOCK, AstralBlight.id(name));
    }
}
