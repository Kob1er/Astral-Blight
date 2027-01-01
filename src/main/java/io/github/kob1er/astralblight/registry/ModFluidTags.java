package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.fluid.Fluid;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;

public final class ModFluidTags {
    public static final TagKey<Fluid> ICHOR = TagKey.of(RegistryKeys.FLUID, AstralBlight.id("ichor"));

    private ModFluidTags() {
    }
}
