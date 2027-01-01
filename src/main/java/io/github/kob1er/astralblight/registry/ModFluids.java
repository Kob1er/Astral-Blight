package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.fluid.IchorFluid;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModFluids {
    public static final FlowableFluid STILL_ICHOR = Registry.register(Registries.FLUID,
            AstralBlight.id("ichor"), new IchorFluid.Still());
    public static final FlowableFluid FLOWING_ICHOR = Registry.register(Registries.FLUID,
            AstralBlight.id("flowing_ichor"), new IchorFluid.Flowing());

    private ModFluids() {
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering fluids");
    }
}
